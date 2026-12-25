package dev.shreyas.storageauditor.ui.archives

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.shreyas.storageauditor.archive.ArchiveManager
import dev.shreyas.storageauditor.core.SafePaths
import dev.shreyas.storageauditor.core.StorageRoots
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.data.db.ArchiveEntity
import dev.shreyas.storageauditor.scan.IndexRefresher
import dev.shreyas.storageauditor.scan.ScanCoordinator
import dev.shreyas.storageauditor.trash.TrashManager
import dev.shreyas.storageauditor.ui.clean.ReviewSnackbar
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.sound.Sfx
import dev.shreyas.storageauditor.ui.sound.SoundFx
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ArchivesViewModel(private val app: Application) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)
    private val trash = TrashManager(app, db)

    val archives: StateFlow<List<ArchiveEntity>> = db.archiveDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()
    private val _confirm = MutableStateFlow<ArchiveEntity?>(null)
    val confirm: StateFlow<ArchiveEntity?> = _confirm.asStateFlow()
    private val _snackbar = MutableStateFlow<ReviewSnackbar?>(null)
    val snackbar: StateFlow<ReviewSnackbar?> = _snackbar.asStateFlow()
    private var snackbarSeq = 0L

    fun askDelete(archive: ArchiveEntity) {
        if (!_busy.value) _confirm.value = archive
    }

    fun dismissConfirm() {
        _confirm.value = null
    }

    fun confirmDelete() {
        val archive = _confirm.value ?: return
        _confirm.value = null
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val moved = trash.moveToTrash(listOf(archive.zipPath))
                    if (moved.movedIds.isNotEmpty()) runCatching { db.archiveDao().deleteById(archive.id) }
                    moved
                }.getOrNull()
            }
            _busy.value = false
            if (outcome != null && outcome.movedIds.isNotEmpty()) {
                SoundFx.play(app, Sfx.TRASH)
                IndexRefresher.refresh(app)
                _snackbar.value = ReviewSnackbar(++snackbarSeq, "Moved ${archive.zipPath.substringAfterLast('/')} to Trash · Undo from History", false)
            } else {
                val reason = outcome?.errors?.firstOrNull()
                _snackbar.value = ReviewSnackbar(++snackbarSeq, reason?.let { "Couldn’t move: $it" } ?: "Couldn’t move the archive to Trash", false)
            }
        }
    }

    fun dismissSnackbar(id: Long) {
        _snackbar.update { if (it?.id == id) null else it }
    }
}

data class ArchiveDetailUiState(
    val loading: Boolean = true,
    val archive: ArchiveEntity? = null,
    val entries: List<ArchiveManager.ZipEntryInfo> = emptyList(),
    val selectedNames: Set<String> = emptySet(),
    val busy: Boolean = false,
    val confirmDelete: Boolean = false,
    val snackbar: ReviewSnackbar? = null,
    val navigateBack: Boolean = false,
) {
    val selectedEntries: List<ArchiveManager.ZipEntryInfo> get() = entries.filter { it.name in selectedNames }
    val selectedBytes: Long get() = selectedEntries.sumOf { it.size }
    val totalBytes: Long get() = entries.sumOf { it.size }
}

class ArchiveDetailViewModel(private val app: Application, private val zipPath: String) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)
    private val trash = TrashManager(app, db)
    private val prefs = AppPreferences(app)
    private val root = SafePaths.normalize(StorageRoots.primaryRoot())
    private val manager = ArchiveManager(app, db, trash, prefs)

    private val _state = MutableStateFlow(ArchiveDetailUiState())
    val state: StateFlow<ArchiveDetailUiState> = _state.asStateFlow()
    private var snackbarSeq = 0L

    init {
        load()
        viewModelScope.launch { ScanCoordinator.dataVersion.drop(1).collect { loadEntries(keepSelection = true) } }
    }

    fun load() {
        loadEntries(keepSelection = false)
    }

    private fun loadEntries(keepSelection: Boolean) {
        viewModelScope.launch {
            val archive = withContext(Dispatchers.IO) { runCatching { db.archiveDao().findByPath(zipPath) }.getOrNull() }
            val entries = withContext(Dispatchers.IO) { manager.listEntries(zipPath) }
            _state.update { s ->
                val names = entries.map { it.name }.toSet()
                val selected = if (!keepSelection || s.entries.isEmpty()) names else s.selectedNames.intersect(names)
                s.copy(loading = false, archive = archive, entries = entries, selectedNames = selected)
            }
        }
    }

    fun toggle(name: String) {
        _state.update { s -> s.copy(selectedNames = if (name in s.selectedNames) s.selectedNames - name else s.selectedNames + name) }
    }

    fun selectAll() = _state.update { s -> s.copy(selectedNames = s.entries.map { it.name }.toSet()) }

    fun clearSelection() = _state.update { it.copy(selectedNames = emptySet()) }

    fun askDelete() = _state.update { it.copy(confirmDelete = true) }

    fun dismissDelete() = _state.update { it.copy(confirmDelete = false) }

    fun confirmDeleteArchive() {
        if (_state.value.busy) return
        _state.update { it.copy(confirmDelete = false, busy = true) }
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) { runCatching { trash.moveToTrash(listOf(zipPath)) }.getOrNull() }
            if (outcome != null && outcome.movedIds.isNotEmpty()) {
                SoundFx.play(app, Sfx.TRASH)
                withContext(Dispatchers.IO) {
                    _state.value.archive?.let { runCatching { db.archiveDao().deleteById(it.id) } }
                }
                IndexRefresher.refresh(app)
                _state.update { it.copy(busy = false, navigateBack = true) }
            } else {
                val reason = outcome?.errors?.firstOrNull()
                _state.update {
                    it.copy(
                        busy = false,
                        snackbar = nextSnackbar(reason?.let { e -> "Couldn’t move: $e" } ?: "Couldn’t move the archive to Trash"),
                    )
                }
            }
        }
    }

    /** Extracts the given entries, or the whole archive when [all] is true. */
    fun extract(all: Boolean) {
        val current = _state.value
        if (current.busy || current.entries.isEmpty()) return
        val names = if (all) null else current.selectedNames.takeIf { it.isNotEmpty() } ?: return
        _state.update { it.copy(busy = true, snackbar = null) }
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) { manager.extract(zipPath, names) }
            if (outcome.files > 0) {
                SoundFx.play(app, Sfx.DONE)
                IndexRefresher.refresh(app)
            }
            val destLabel = outcome.destDir?.let { dir ->
                val relative = runCatching { SafePaths.relativeTo(dir, root) }.getOrDefault(dir)
                "Internal storage / $relative/"
            } ?: "the output folder"
            val message = when {
                outcome.files > 0 && outcome.errors.isEmpty() -> "Extracted ${outcome.files} ${if (outcome.files == 1) "file" else "files"} (${ByteFormat.format(outcome.bytes)}) to $destLabel"
                outcome.files > 0 -> "Extracted ${outcome.files} ${if (outcome.files == 1) "file" else "files"} · ${outcome.errors.size} skipped"
                else -> outcome.errors.firstOrNull() ?: "Nothing was extracted"
            }
            _state.update { it.copy(busy = false, snackbar = nextSnackbar(message)) }
        }
    }

    fun consumeNavigateBack() = _state.update { it.copy(navigateBack = false) }

    fun dismissSnackbar(id: Long) {
        _state.update { if (it.snackbar?.id == id) it.copy(snackbar = null) else it }
    }

    private fun nextSnackbar(message: String): ReviewSnackbar = ReviewSnackbar(++snackbarSeq, message, false)
}

class ArchiveDetailViewModelFactory(private val app: Application, private val zipPath: String) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = ArchiveDetailViewModel(app, zipPath) as T
}
