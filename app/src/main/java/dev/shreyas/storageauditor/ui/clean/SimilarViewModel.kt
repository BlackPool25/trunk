package dev.shreyas.storageauditor.ui.clean

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.shreyas.storageauditor.clean.CleanAnalyzer
import dev.shreyas.storageauditor.clean.PhotoPicks
import dev.shreyas.storageauditor.clean.SimilarGroup
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.data.db.BrowseFileRow
import dev.shreyas.storageauditor.scan.IndexRefresher
import dev.shreyas.storageauditor.scan.ScanCoordinator
import dev.shreyas.storageauditor.ui.sound.Sfx
import dev.shreyas.storageauditor.ui.sound.SoundFx
import dev.shreyas.storageauditor.trash.TrashManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One similar-photo group: [keepId] stays, every other ticked photo moves to Trash. */
data class SimGroupState(
    val group: SimilarGroup,
    val keepId: Long,
    val extraKeepIds: Set<Long> = emptySet(),
) {
    val selectedIds: Set<Long>
        get() = group.photos.filter { it.file.id != keepId && it.file.id !in extraKeepIds }.map { it.file.id }.toSet()
    val reclaimable: Long get() = group.photos.filter { it.file.id in selectedIds }.sumOf { it.file.alloc }
    val keepingAll: Boolean get() = selectedIds.isEmpty()
}

data class SimilarUiState(
    val loading: Boolean = true,
    val groups: List<SimGroupState> = emptyList(),
    val recentCutoff: Long = 0L,
    val recentGuardDays: Int = 0,
    val busy: Boolean = false,
    val confirm: Boolean = false,
    val snackbar: ReviewSnackbar? = null,
) {
    val selectedFiles: List<BrowseFileRow>
        get() = groups.flatMap { g -> g.group.photos.map { it.file }.filter { it.id in g.selectedIds } }
    val selectedCount: Int get() = selectedFiles.size
    val selectedBytes: Long get() = selectedFiles.sumOf { it.alloc }
    val freeableBytes: Long get() = groups.sumOf { it.reclaimable }
}

class SimilarViewModel(private val app: Application) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)
    private val analyzer = CleanAnalyzer(db)
    private val trash = TrashManager(app, db)
    private val prefs = AppPreferences(app)

    private val _state = MutableStateFlow(SimilarUiState())
    val state: StateFlow<SimilarUiState> = _state.asStateFlow()
    private var snackbarSeq = 0L
    private var lastMovedIds: List<Long> = emptyList()

    init {
        load()
        viewModelScope.launch { ScanCoordinator.dataVersion.drop(1).collect { load() } }
    }

    fun load() {
        viewModelScope.launch {
            val groups = withContext(Dispatchers.IO) {
                runCatching { analyzer.loadSimilarGroups() }.getOrDefault(emptyList())
            }
            val guardDays = prefs.recentGuardDays
            val cutoff = if (guardDays > 0) System.currentTimeMillis() - guardDays * DAY_MS else 0L
            _state.update { s ->
                val previous = s.groups.associateBy { it.group.key }
                val next = groups.map { group ->
                    val old = previous[group.key]
                    val validIds = group.photos.map { it.file.id }.toSet()
                    val defaultKeep = group.keepId.takeIf { it in validIds } ?: group.photos.first().file.id
                    val keepId = old?.keepId?.takeIf { it in validIds } ?: defaultKeep
                    val extras = if (old == null) {
                        PhotoPicks.defaultKeepExtras(group.photos.map { it.file.id to it.file.mtime }, keepId, cutoff)
                    } else {
                        old.extraKeepIds.filter { it != keepId && it in validIds }.toSet()
                    }
                    SimGroupState(group = group, keepId = keepId, extraKeepIds = extras)
                }
                s.copy(loading = false, groups = next, recentCutoff = cutoff, recentGuardDays = guardDays)
            }
        }
    }

    fun setKeeper(groupKey: String, fileId: Long) {
        _state.update { s ->
            s.copy(groups = s.groups.map { g ->
                if (g.group.key != groupKey || g.keepId == fileId || g.group.photos.none { it.file.id == fileId }) g
                else g.copy(keepId = fileId, extraKeepIds = g.extraKeepIds - fileId)
            })
        }
    }

    fun toggleExtraKeep(groupKey: String, fileId: Long) {
        _state.update { s ->
            s.copy(groups = s.groups.map { g ->
                if (g.group.key != groupKey || g.keepId == fileId) g
                else g.copy(extraKeepIds = if (fileId in g.extraKeepIds) g.extraKeepIds - fileId else g.extraKeepIds + fileId)
            })
        }
    }

    fun keepAll(groupKey: String) {
        _state.update { s ->
            s.copy(groups = s.groups.map { g ->
                if (g.group.key != groupKey) g
                else g.copy(extraKeepIds = g.group.photos.map { it.file.id }.toSet() - g.keepId)
            })
        }
    }

    fun askTrash() {
        if (_state.value.selectedCount > 0 && !_state.value.busy) _state.update { it.copy(confirm = true) }
    }

    fun dismissConfirm() = _state.update { it.copy(confirm = false) }

    fun confirmTrash() {
        val current = _state.value
        if (current.busy) return
        val files = current.selectedFiles
        if (files.isEmpty()) {
            _state.update { it.copy(confirm = false) }
            return
        }
        _state.update { it.copy(confirm = false, busy = true, snackbar = null) }
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) { runCatching { trash.moveToTrash(files.map { it.path }) }.getOrNull() }
            if (outcome == null) {
                _state.update { it.copy(busy = false, snackbar = nextSnackbar("Couldn’t move photos to Trash. Try again.", false)) }
                return@launch
            }
            lastMovedIds = outcome.movedIds
            if (outcome.movedIds.isNotEmpty()) {
                SoundFx.play(app, Sfx.TRASH)
                val removedIds = files.filter { it.path in outcome.movedPaths }.map { it.id }.toSet()
                _state.update { s ->
                    val updated = s.groups.mapNotNull { g ->
                        val remaining = g.group.photos.filter { it.file.id !in removedIds }
                        if (remaining.size < 2) return@mapNotNull null
                        val keepId = if (g.keepId in remaining.map { it.file.id }) g.keepId else remaining.first().file.id
                        g.copy(
                            group = g.group.copy(photos = remaining),
                            keepId = keepId,
                            extraKeepIds = g.extraKeepIds - removedIds,
                        )
                    }
                    val skipped = outcome.errors.size
                    val message = buildString {
                        append("Moved ${outcome.movedCount} ${if (outcome.movedCount == 1) "photo" else "photos"} to Trash")
                        if (outcome.movedBytes > 0) append(" · ${dev.shreyas.storageauditor.ui.format.ByteFormat.format(outcome.movedBytes)}")
                        if (skipped > 0) append(" · $skipped skipped")
                    }
                    s.copy(busy = false, groups = updated, snackbar = nextSnackbar(message, true))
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

    private fun nextSnackbar(message: String, canUndo: Boolean): ReviewSnackbar =
        ReviewSnackbar(++snackbarSeq, message, canUndo)


    private companion object {
        const val DAY_MS = 24L * 60 * 60 * 1000
    }
}
