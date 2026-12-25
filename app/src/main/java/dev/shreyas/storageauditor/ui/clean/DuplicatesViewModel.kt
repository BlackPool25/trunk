package dev.shreyas.storageauditor.ui.clean

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.shreyas.storageauditor.clean.CleanAnalyzer
import dev.shreyas.storageauditor.clean.DuplicateGroup
import dev.shreyas.storageauditor.clean.PhotoPicks
import dev.shreyas.storageauditor.core.SafePaths
import dev.shreyas.storageauditor.core.StorageRoots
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

/** One duplicate group: [keepId] stays, every other ticked copy (not in [extraKeepIds]) moves to Trash. */
data class DupGroupState(
    val group: DuplicateGroup,
    val keepId: Long,
    val extraKeepIds: Set<Long> = emptySet(),
) {
    val selectedIds: Set<Long>
        get() = group.files.filter { it.id != keepId && it.id !in extraKeepIds }.map { it.id }.toSet()
    val reclaimable: Long get() = group.files.filter { it.id in selectedIds }.sumOf { it.alloc }
    val keepingAll: Boolean get() = selectedIds.isEmpty()
}

data class DuplicatesUiState(
    val loading: Boolean = true,
    val groups: List<DupGroupState> = emptyList(),
    val recentCutoff: Long = 0L,
    val recentGuardDays: Int = 0,
    val busy: Boolean = false,
    val confirm: Boolean = false,
    val snackbar: ReviewSnackbar? = null,
) {
    val selectedFiles: List<BrowseFileRow>
        get() = groups.flatMap { g -> g.group.files.filter { it.id in g.selectedIds } }
    val selectedCount: Int get() = selectedFiles.size
    val selectedBytes: Long get() = selectedFiles.sumOf { it.alloc }
    val duplicateBytes: Long get() = groups.sumOf { it.reclaimable }
}

class DuplicatesViewModel(private val app: Application) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)
    private val prefs = AppPreferences(app)
    private val analyzer = CleanAnalyzer(db)
    private val trash = TrashManager(app, db)
    private val root = SafePaths.normalize(StorageRoots.primaryRoot())

    private val _state = MutableStateFlow(DuplicatesUiState())
    val state: StateFlow<DuplicatesUiState> = _state.asStateFlow()
    private var snackbarSeq = 0L
    private var lastMovedIds: List<Long> = emptyList()

    init {
        load()
        viewModelScope.launch { ScanCoordinator.dataVersion.drop(1).collect { load() } }
    }

    fun load() {
        viewModelScope.launch {
            val groups = withContext(Dispatchers.IO) {
                runCatching { analyzer.loadDuplicateGroups() }.getOrDefault(emptyList())
            }
            val guardDays = prefs.recentGuardDays
            val cutoff = if (guardDays > 0) System.currentTimeMillis() - guardDays * DAY_MS else 0L
            _state.update { s ->
                val previous = s.groups.associateBy { it.group.key }
                val next = groups.map { group ->
                    val old = previous[group.key]
                    val validIds = group.files.map { it.id }.toSet()
                    val keepId = old?.keepId?.takeIf { it in validIds } ?: group.files.first().id
                    val extras = if (old == null) {
                        PhotoPicks.defaultKeepExtras(group.files.map { it.id to it.mtime }, keepId, cutoff)
                    } else {
                        old.extraKeepIds.filter { it != keepId && it in validIds }.toSet()
                    }
                    DupGroupState(group = group, keepId = keepId, extraKeepIds = extras)
                }
                s.copy(loading = false, groups = next, recentCutoff = cutoff, recentGuardDays = guardDays)
            }
        }
    }

    fun setKeeper(groupKey: String, fileId: Long) {
        _state.update { s ->
            s.copy(groups = s.groups.map { g ->
                if (g.group.key != groupKey || g.keepId == fileId || g.group.files.none { it.id == fileId }) g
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
                else g.copy(extraKeepIds = g.group.files.map { it.id }.toSet() - g.keepId)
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
                _state.update { it.copy(busy = false, snackbar = nextSnackbar("Couldn’t move copies to Trash. Try again.", false)) }
                return@launch
            }
            lastMovedIds = outcome.movedIds
            if (outcome.movedIds.isNotEmpty()) {
                SoundFx.play(app, Sfx.TRASH)
                val removedIds = files.filter { it.path in outcome.movedPaths }.map { it.id }.toSet()
                _state.update { s ->
                    val updated = s.groups.mapNotNull { g ->
                        val remaining = g.group.files.filter { it.id !in removedIds }
                        if (remaining.size < 2) return@mapNotNull null
                        val keepId = if (g.keepId in remaining.map { it.id }) g.keepId else remaining.first().id
                        g.copy(
                            group = g.group.copy(files = remaining),
                            keepId = keepId,
                            extraKeepIds = g.extraKeepIds - removedIds,
                        )
                    }
                    s.copy(
                        busy = false,
                        groups = updated,
                        snackbar = nextSnackbar(
                            moveMessageForCopies(outcome.movedCount, outcome.movedBytes, outcome.errors.size),
                            true,
                        ),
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
            val message = if (restored > 0) "Restored $restored ${if (restored == 1) "copy" else "copies"}" else "Couldn’t restore"
            _state.update { it.copy(busy = false, snackbar = nextSnackbar(message, false)) }
            load()
        }
    }

    fun dismissSnackbar(id: Long) {
        _state.update { if (it.snackbar?.id == id) it.copy(snackbar = null) else it }
    }

    private fun nextSnackbar(message: String, canUndo: Boolean): ReviewSnackbar =
        ReviewSnackbar(++snackbarSeq, message, canUndo)

    private fun moveMessageForCopies(moved: Int, bytes: Long, skipped: Int): String = buildString {
        append("Moved $moved duplicate ${if (moved == 1) "copy" else "copies"} to Trash")
        if (bytes > 0) append(" · ${dev.shreyas.storageauditor.ui.format.ByteFormat.format(bytes)}")
        if (skipped > 0) append(" · $skipped skipped")
    }


    private companion object {
        const val DAY_MS = 24L * 60 * 60 * 1000
    }
}
