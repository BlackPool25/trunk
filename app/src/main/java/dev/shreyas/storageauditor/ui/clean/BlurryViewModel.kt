package dev.shreyas.storageauditor.ui.clean

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.shreyas.storageauditor.clean.BlurLevel
import dev.shreyas.storageauditor.clean.BlurryPhoto
import dev.shreyas.storageauditor.clean.CleanAnalyzer
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.scan.IndexRefresher
import dev.shreyas.storageauditor.scan.ScanCoordinator
import dev.shreyas.storageauditor.ui.sound.Sfx
import dev.shreyas.storageauditor.ui.sound.SoundFx
import dev.shreyas.storageauditor.trash.TrashManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class BlurryUiState(
    val loading: Boolean = true,
    val loadedOnce: Boolean = false,
    val photos: List<BlurryPhoto> = emptyList(),
    val selectedIds: Set<Long> = emptySet(),
    val recentCutoff: Long = 0L,
    val recentGuardDays: Int = 0,
    val busy: Boolean = false,
    val confirm: Boolean = false,
    val snackbar: ReviewSnackbar? = null,
) {
    val selectedPhotos: List<BlurryPhoto> get() = photos.filter { it.file.id in selectedIds }
    val selectedCount: Int get() = selectedPhotos.size
    val selectedBytes: Long get() = selectedPhotos.sumOf { it.file.alloc }
    val veryBlurry: List<BlurryPhoto> get() = photos.filter { it.blur == BlurLevel.VERY_BLURRY }
    val softCount: Int get() = photos.count { it.blur == BlurLevel.SOFT }
    val veryBlurryBytes: Long get() = veryBlurry.sumOf { it.file.alloc }
}

class BlurryViewModel(private val app: Application) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)
    private val prefs = AppPreferences(app)
    private val analyzer = CleanAnalyzer(db)
    private val trash = TrashManager(app, db)

    private val _state = MutableStateFlow(BlurryUiState())
    val state: StateFlow<BlurryUiState> = _state.asStateFlow()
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
            val photos = withContext(Dispatchers.IO) {
                runCatching { analyzer.loadBlurryPhotos() }.getOrDefault(emptyList())
            }
            val guardDays = prefs.recentGuardDays
            val cutoff = if (guardDays > 0) System.currentTimeMillis() - guardDays * DAY_MS else 0L
            _state.update { s ->
                val ids = photos.map { it.file.id }.toSet()
                val selected = if (!s.loadedOnce) {
                    photos.filter { it.blur == BlurLevel.VERY_BLURRY && (cutoff == 0L || it.file.mtime <= 0 || it.file.mtime < cutoff) }
                        .map { it.file.id }.toSet()
                } else {
                    s.selectedIds.intersect(ids)
                }
                s.copy(
                    loading = false,
                    loadedOnce = true,
                    photos = photos,
                    selectedIds = selected,
                    recentCutoff = cutoff,
                    recentGuardDays = guardDays,
                )
            }
        }
    }

    fun toggle(id: Long) {
        if (_state.value.busy) return
        _state.update { s -> s.copy(selectedIds = if (id in s.selectedIds) s.selectedIds - id else s.selectedIds + id) }
    }

    fun selectAllShown() {
        _state.update { s -> s.copy(selectedIds = s.photos.map { it.file.id }.toSet()) }
    }

    fun clearSelection() = _state.update { it.copy(selectedIds = emptySet()) }

    fun askTrash() {
        if (_state.value.selectedCount > 0 && !_state.value.busy) _state.update { it.copy(confirm = true) }
    }

    fun dismissConfirm() = _state.update { it.copy(confirm = false) }

    fun confirmTrash() {
        val current = _state.value
        if (current.busy) return
        val photos = current.selectedPhotos
        if (photos.isEmpty()) {
            _state.update { it.copy(confirm = false) }
            return
        }
        _state.update { it.copy(confirm = false, busy = true, snackbar = null) }
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) { runCatching { trash.moveToTrash(photos.map { it.file.path }) }.getOrNull() }
            if (outcome == null) {
                _state.update { it.copy(busy = false, snackbar = nextSnackbar("Couldn’t move photos to Trash. Try again.", false)) }
                return@launch
            }
            lastMovedIds = outcome.movedIds
            if (outcome.movedIds.isNotEmpty()) {
                SoundFx.play(app, Sfx.TRASH)
                val movedIds = photos.filter { it.file.path in outcome.movedPaths }.map { it.file.id }.toSet()
                _state.update { s ->
                    s.copy(
                        busy = false,
                        photos = s.photos.filter { it.file.id !in movedIds },
                        selectedIds = s.selectedIds - movedIds,
                        snackbar = nextSnackbar(moveMessage(outcome.movedCount, outcome.movedBytes, outcome.errors.size), true),
                    )
                }
                IndexRefresher.refresh(app)
            } else {
                val reason = outcome.errors.firstOrNull()
                _state.update {
                    it.copy(busy = false, snackbar = nextSnackbar(reason?.let { e -> "Couldn’t move: $e" } ?: "Nothing was moved", false))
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
            val message = if (restored > 0) "Restored $restored ${if (restored == 1) "photo" else "photos"}" else "Couldn’t restore"
            _state.update { it.copy(busy = false, snackbar = nextSnackbar(message, false)) }
            load()
        }
    }

    fun dismissSnackbar(id: Long) {
        _state.update { if (it.snackbar?.id == id) it.copy(snackbar = null) else it }
    }

    private fun nextSnackbar(message: String, canUndo: Boolean): ReviewSnackbar = ReviewSnackbar(++snackbarSeq, message, canUndo)

    companion object {
        private const val DAY_MS = 24L * 60 * 60 * 1000
    }
}
