package dev.shreyas.storageauditor.ui.clean

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.data.db.BrowseFileRow
import dev.shreyas.storageauditor.data.db.MonthAggregate
import dev.shreyas.storageauditor.data.db.SourceAggregate
import dev.shreyas.storageauditor.data.db.SubSourceAggregate
import dev.shreyas.storageauditor.model.SubSource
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

data class WhatsAppUiState(
    val loading: Boolean = true,
    val totalBytes: Long = 0,
    val totalCount: Int = 0,
    val bySource: List<SourceAggregate> = emptyList(),
    val bySubSource: List<SubSourceAggregate> = emptyList(),
    val byMonth: List<MonthAggregate> = emptyList(),
    val backups: List<BrowseFileRow> = emptyList(),
    val backupBytes: Long = 0,
    val filter: SubSource? = null,
    val files: List<BrowseFileRow> = emptyList(),
    val filesTotal: Int = 0,
    val loadingFiles: Boolean = false,
    val selectedIds: Set<Long> = emptySet(),
    val busy: Boolean = false,
    val confirm: Boolean = false,
    val snackbar: ReviewSnackbar? = null,
) {
    val selectedFiles: List<BrowseFileRow> get() = files.filter { it.id in selectedIds }
    val selectedBytes: Long get() = selectedFiles.sumOf { it.alloc }
    val selectedCount: Int get() = selectedFiles.size
    val hasMore: Boolean get() = files.size < filesTotal
}

class WhatsAppViewModel(private val app: Application) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)
    private val dao = db.cleanDao()
    private val trash = TrashManager(app, db)

    private val _state = MutableStateFlow(WhatsAppUiState())
    val state: StateFlow<WhatsAppUiState> = _state.asStateFlow()
    private var snackbarSeq = 0L
    private var lastMovedIds: List<Long> = emptyList()
    private var reloadJob: Job? = null

    init {
        viewModelScope.launch {
            ScanCoordinator.dataVersion.drop(1).collect { reload() }
        }
        reload()
    }

    fun reload() {
        reloadJob?.cancel()
        val filter = _state.value.filter
        reloadJob = viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val sources = dao.whatsAppBySource()
                    val subs = dao.whatsAppBySubSource()
                    val months = dao.whatsAppByMonth()
                    val backups = dao.whatsAppBackups(200)
                    val files = dao.whatsAppFiles(filter, PAGE, 0)
                    val filesTotal = dao.whatsAppFilesCount(filter)
                    LoadedWhatsApp(sources, subs, months, backups, files, filesTotal)
                }.getOrNull()
            }
            if (loaded == null) {
                _state.update { it.copy(loading = false, loadingFiles = false) }
                return@launch
            }
            val mediaTotal = loaded.bySource.filter { it.source != dev.shreyas.storageauditor.model.Source.WHATSAPP_BACKUP }
            _state.update { s ->
                val ids = loaded.files.map { it.id }.toSet()
                s.copy(
                    loading = false,
                    totalBytes = mediaTotal.sumOf { it.totalAlloc },
                    totalCount = mediaTotal.sumOf { it.count },
                    bySource = loaded.bySource,
                    bySubSource = loaded.bySubSource,
                    byMonth = loaded.byMonth,
                    backups = loaded.backups,
                    backupBytes = loaded.backups.sumOf { it.alloc },
                    files = loaded.files,
                    filesTotal = loaded.filesTotal,
                    selectedIds = s.selectedIds.intersect(ids),
                    loadingFiles = false,
                )
            }
        }
    }

    fun setFilter(filter: SubSource?) {
        if (_state.value.filter == filter) return
        // Selection is scoped to the visible list, so changing the filter clears it explicitly.
        _state.update { it.copy(filter = filter, files = emptyList(), filesTotal = 0, selectedIds = emptySet(), loadingFiles = true) }
        reload()
    }

    fun loadMore() {
        val current = _state.value
        if (current.loadingFiles || !current.hasMore) return
        _state.update { it.copy(loadingFiles = true) }
        viewModelScope.launch {
            val more = withContext(Dispatchers.IO) {
                runCatching { dao.whatsAppFiles(current.filter, PAGE, current.files.size) }.getOrDefault(emptyList())
            }
            _state.update { s ->
                val existing = s.files.map { it.id }.toSet()
                s.copy(files = s.files + more.filter { it.id !in existing }, loadingFiles = false)
            }
        }
    }

    fun toggle(id: Long) {
        _state.update { s ->
            s.copy(selectedIds = if (id in s.selectedIds) s.selectedIds - id else s.selectedIds + id)
        }
    }

    fun selectAllLoaded() {
        _state.update { it.copy(selectedIds = it.files.map { f -> f.id }.toSet()) }
    }

    fun clearSelection() = _state.update { it.copy(selectedIds = emptySet()) }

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
                _state.update { it.copy(busy = false, snackbar = nextSnackbar("Couldn’t move items to Trash. Try again.", false)) }
                return@launch
            }
            lastMovedIds = outcome.movedIds
            if (outcome.movedIds.isNotEmpty()) {
                SoundFx.play(app, Sfx.TRASH)
                val movedIds = files.filter { it.path in outcome.movedPaths }.map { it.id }.toSet()
                _state.update { it.copy(busy = false, selectedIds = it.selectedIds - movedIds) }
                IndexRefresher.refresh(app)
                _state.update {
                    it.copy(
                        snackbar = nextSnackbar(
                            moveMessage(outcome.movedCount, outcome.movedBytes, outcome.errors.size),
                            true,
                        ),
                    )
                }
                reload()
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
            val message = if (restored > 0) "Restored $restored ${if (restored == 1) "item" else "items"}" else "Couldn’t restore"
            _state.update { it.copy(busy = false, snackbar = nextSnackbar(message, false)) }
            reload()
        }
    }

    fun dismissSnackbar(id: Long) {
        _state.update { if (it.snackbar?.id == id) it.copy(snackbar = null) else it }
    }

    private fun nextSnackbar(message: String, canUndo: Boolean): ReviewSnackbar = ReviewSnackbar(++snackbarSeq, message, canUndo)

    private data class LoadedWhatsApp(
        val bySource: List<SourceAggregate>,
        val bySubSource: List<SubSourceAggregate>,
        val byMonth: List<MonthAggregate>,
        val backups: List<BrowseFileRow>,
        val files: List<BrowseFileRow>,
        val filesTotal: Int,
    )

    companion object {
        const val PAGE = 100
    }
}
