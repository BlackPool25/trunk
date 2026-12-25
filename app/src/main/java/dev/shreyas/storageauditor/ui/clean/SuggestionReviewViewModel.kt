package dev.shreyas.storageauditor.ui.clean

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.shreyas.storageauditor.clean.CleanRepository
import dev.shreyas.storageauditor.clean.SuggestionKind
import dev.shreyas.storageauditor.core.SafePaths
import dev.shreyas.storageauditor.core.StorageRoots
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.data.db.BrowseFileRow
import dev.shreyas.storageauditor.data.db.EmptyFolderRow
import dev.shreyas.storageauditor.scan.IndexRefresher
import dev.shreyas.storageauditor.scan.ScanCoordinator
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.sound.Sfx
import dev.shreyas.storageauditor.ui.sound.SoundFx
import dev.shreyas.storageauditor.trash.TrashManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ReviewSnackbar(val id: Long, val message: String, val canUndo: Boolean)

data class ReviewUiState(
    val kind: SuggestionKind,
    val loading: Boolean = true,
    val loadedOnce: Boolean = false,
    val files: List<BrowseFileRow> = emptyList(),
    val folders: List<EmptyFolderRow> = emptyList(),
    val totalCount: Int = 0,
    val totalBytes: Long = 0,
    val selectedFileIds: Set<Long> = emptySet(),
    val selectedFolders: Set<String> = emptySet(),
    val recentCutoff: Long = 0L,
    val recentGuardDays: Int = 0,
    val busy: Boolean = false,
    val confirm: Boolean = false,
    val snackbar: ReviewSnackbar? = null,
) {
    val selectedCount: Int get() = selectedFileIds.size + selectedFolders.size
    val selectedBytes: Long
        get() = files.filter { it.id in selectedFileIds }.sumOf { it.alloc } +
            folders.filter { it.path in selectedFolders }.sumOf { it.alloc }
    val hasItems: Boolean get() = files.isNotEmpty() || folders.isNotEmpty()
}

class SuggestionReviewViewModel(private val app: Application, private val kind: SuggestionKind) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)
    private val prefs = AppPreferences(app)
    private val repository = CleanRepository(db)
    private val trash = TrashManager(app, db)
    private val root = SafePaths.normalize(StorageRoots.primaryRoot())

    private val _state = MutableStateFlow(ReviewUiState(kind = kind))
    val state: StateFlow<ReviewUiState> = _state.asStateFlow()
    private var snackbarSeq = 0L
    private var lastMovedIds: List<Long> = emptyList()
    private var loadJob: Job? = null

    init {
        load()
        viewModelScope.launch {
            ScanCoordinator.dataVersion.drop(1).collect { load() }
        }
    }

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val now = System.currentTimeMillis()
                    val files = if (kind == SuggestionKind.EMPTY_FOLDERS) emptyList() else repository.suggestionFiles(kind, now, LOAD_LIMIT)
                    val folders = if (kind == SuggestionKind.EMPTY_FOLDERS) repository.emptyFolders(root, LOAD_LIMIT) else emptyList()
                    val summary = repository.suggestions(now, root).firstOrNull { it.kind == kind }
                    LoadedReview(
                        files = files,
                        folders = folders,
                        totalCount = summary?.count ?: (files.size + folders.size),
                        totalBytes = summary?.bytes ?: files.sumOf { it.alloc },
                    )
                }.getOrNull()
            }
            if (loaded == null) {
                _state.update { it.copy(loading = false) }
                return@launch
            }
            val guardDays = prefs.recentGuardDays
            val cutoff = if (guardDays > 0) System.currentTimeMillis() - guardDays * DAY_MS else 0L
            _state.update { s ->
                val fileIds = loaded.files.map { it.id }.toSet()
                val folderPaths = loaded.folders.map { it.path }.toSet()
                var selectedFiles = s.selectedFileIds.intersect(fileIds)
                var selectedFolders = s.selectedFolders.intersect(folderPaths)
                if (!s.loadedOnce) {
                    selectedFiles = if (kind == SuggestionKind.LARGE_FILES) {
                        emptySet()
                    } else {
                        loaded.files.filter { cutoff == 0L || it.mtime <= 0 || it.mtime < cutoff }.map { it.id }.toSet()
                    }
                    selectedFolders = loaded.folders.map { it.path }.toSet()
                }
                s.copy(
                    loading = false,
                    loadedOnce = true,
                    files = loaded.files,
                    folders = loaded.folders,
                    totalCount = loaded.totalCount,
                    totalBytes = loaded.totalBytes,
                    selectedFileIds = selectedFiles,
                    selectedFolders = selectedFolders,
                    recentCutoff = cutoff,
                    recentGuardDays = guardDays,
                )
            }
        }
    }

    fun toggleFile(id: Long) {
        _state.update { s ->
            s.copy(selectedFileIds = if (id in s.selectedFileIds) s.selectedFileIds - id else s.selectedFileIds + id)
        }
    }

    fun toggleFolder(path: String) {
        _state.update { s ->
            s.copy(selectedFolders = if (path in s.selectedFolders) s.selectedFolders - path else s.selectedFolders + path)
        }
    }

    fun selectAllShown() {
        _state.update { s ->
            s.copy(
                selectedFileIds = s.files.map { it.id }.toSet(),
                selectedFolders = s.folders.map { it.path }.toSet(),
            )
        }
    }

    fun clearSelection() {
        _state.update { it.copy(selectedFileIds = emptySet(), selectedFolders = emptySet()) }
    }

    fun askTrash() {
        if (_state.value.selectedCount > 0 && !_state.value.busy) {
            _state.update { it.copy(confirm = true) }
        }
    }

    fun dismissConfirm() = _state.update { it.copy(confirm = false) }

    fun confirmTrash() {
        val current = _state.value
        if (current.busy) return
        val fileItems = current.files.filter { it.id in current.selectedFileIds }
        val folderItems = current.folders.filter { it.path in current.selectedFolders }
        val paths = fileItems.map { it.path } + folderItems.map { it.path }
        if (paths.isEmpty()) {
            _state.update { it.copy(confirm = false) }
            return
        }
        _state.update { it.copy(confirm = false, busy = true, snackbar = null) }
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) { runCatching { trash.moveToTrash(paths) }.getOrNull() }
            if (outcome == null) {
                _state.update { it.copy(busy = false, snackbar = nextSnackbar("Couldn’t move items to Trash. Try again.", false)) }
                return@launch
            }
            lastMovedIds = outcome.movedIds
            if (outcome.movedIds.isNotEmpty()) {
                SoundFx.play(app, Sfx.TRASH)
                val movedFileIds = fileItems.map { it.id }.toSet()
                val movedFolderPaths = folderItems.map { it.path }.toSet()
                _state.update { s ->
                    s.copy(
                        busy = false,
                        files = s.files.filter { it.id !in movedFileIds },
                        folders = s.folders.filter { it.path !in movedFolderPaths },
                        selectedFileIds = s.selectedFileIds - movedFileIds,
                        selectedFolders = s.selectedFolders - movedFolderPaths,
                        totalCount = (s.totalCount - outcome.movedCount).coerceAtLeast(0),
                        totalBytes = (s.totalBytes - outcome.movedBytes).coerceAtLeast(0),
                        snackbar = nextSnackbar(moveMessage(outcome.movedCount, outcome.movedBytes, outcome.errors.size), true),
                    )
                }
                // Re-index in the background; the screen already removed the moved rows.
                IndexRefresher.refresh(app)
            } else {
                val reason = outcome.errors.firstOrNull()
                _state.update {
                    it.copy(
                        busy = false,
                        snackbar = nextSnackbar(reason?.let { error -> "Couldn’t move: $error" } ?: "Nothing was moved", false),
                    )
                }
            }
        }
    }

    fun undo() {
        val ids = lastMovedIds
        if (ids.isEmpty()) return
        lastMovedIds = emptyList()
        _state.update { it.copy(busy = true, snackbar = null) }
        viewModelScope.launch {
            val restored = withContext(Dispatchers.IO) {
                ids.count { id -> runCatching { trash.restore(id) }.getOrDefault(false) }
            }
            IndexRefresher.refresh(app)
            val message = if (restored > 0) "Restored $restored ${if (restored == 1) "item" else "items"}" else "Couldn’t restore"
            _state.update { it.copy(busy = false, snackbar = nextSnackbar(message, false)) }
            load()
        }
    }

    fun dismissSnackbar(id: Long) {
        _state.update { if (it.snackbar?.id == id) it.copy(snackbar = null) else it }
    }

    private fun nextSnackbar(message: String, canUndo: Boolean): ReviewSnackbar =
        ReviewSnackbar(++snackbarSeq, message, canUndo)

    private data class LoadedReview(
        val files: List<BrowseFileRow>,
        val folders: List<EmptyFolderRow>,
        val totalCount: Int,
        val totalBytes: Long,
    )

    companion object {
        const val LOAD_LIMIT = 1000
        private const val DAY_MS = 24L * 60 * 60 * 1000
    }
}

fun moveMessage(moved: Int, bytes: Long, skipped: Int): String = buildString {
    append("Moved $moved ${if (moved == 1) "item" else "items"} to Trash")
    if (bytes > 0) append(" · ${ByteFormat.format(bytes)}")
    if (skipped > 0) append(" · $skipped skipped")
}

class SuggestionReviewViewModelFactory(private val app: Application, private val kind: SuggestionKind) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = SuggestionReviewViewModel(app, kind) as T
}
