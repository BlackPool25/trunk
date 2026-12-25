package dev.shreyas.storageauditor.ui.history

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.shreyas.storageauditor.core.SafePaths
import dev.shreyas.storageauditor.core.StorageRoots
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.data.db.ArchiveEntity
import dev.shreyas.storageauditor.data.db.JobEntity
import dev.shreyas.storageauditor.data.db.TrashEntity
import dev.shreyas.storageauditor.model.TrashKind
import dev.shreyas.storageauditor.scan.AndroidStatProvider
import dev.shreyas.storageauditor.scan.ScanCoordinator
import dev.shreyas.storageauditor.trash.TrashManager
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.sound.Sfx
import dev.shreyas.storageauditor.ui.sound.SoundFx
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class TrashUiItem(
    val id: Long,
    val name: String,
    val kind: TrashKind,
    val size: Long,
    val deletedAt: Long,
    val expiresAt: Long,
    val location: String,
)

data class ScanHistoryItem(
    val id: Long,
    val files: Int,
    val dirs: Int,
    val durationMs: Long,
    val finishedAt: Long,
)

data class HistoryConfirm(
    val title: String,
    val body: String,
    val confirmLabel: String,
    val purgeIds: List<Long>?,
    val emptyTrash: Boolean,
)

data class HistorySnackbar(val id: Long, val message: String)

data class HistoryUiState(
    val trash: List<TrashUiItem> = emptyList(),
    val trashBytes: Long = 0,
    val freed: Long = 0,
    val scans: List<ScanHistoryItem> = emptyList(),
    val archives: List<ArchiveEntity> = emptyList(),
    val jobs: List<JobEntity> = emptyList(),
    val retentionDays: Int = 30,
    val busy: Boolean = false,
    val confirm: HistoryConfirm? = null,
    val snackbar: HistorySnackbar? = null,
)

class HistoryViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.get(application)
    private val trash = TrashManager(application, db)
    private val prefs = AppPreferences(application)
    private val coordinator = ScanCoordinator(
        db = db,
        statProvider = AndroidStatProvider(),
        root = StorageRoots.primaryRoot(),
        appPackage = application.packageName,
    )
    private val root = SafePaths.normalize(StorageRoots.primaryRoot())

    private val _state = MutableStateFlow(HistoryUiState())
    val state: StateFlow<HistoryUiState> = _state.asStateFlow()
    private var snackbarSeq = 0L

    init {
        viewModelScope.launch {
            combine(
                db.trashDao().observeActive(),
                db.trashDao().observeTotalBytes(),
                db.reclaimDao().observeTotalFreed(),
                db.scanDao().observeRecentComplete(),
            ) { active, trashBytes, freed, scans ->
                HistoryUiState(
                    trash = active.map { it.toUiItem() },
                    trashBytes = trashBytes,
                    freed = freed,
                    scans = scans.take(4).map { ScanHistoryItem(it.id, it.files, it.dirs, it.durationMs, it.finishedAt ?: it.startedAt) },
                )
            }.collect { base ->
                _state.update { current ->
                    base.copy(busy = current.busy, confirm = current.confirm, snackbar = current.snackbar)
                }
            }
        }
        viewModelScope.launch {
            db.archiveDao().observeAll().collect { list ->
                _state.update { it.copy(archives = list) }
            }
        }
        viewModelScope.launch {
            db.jobDao().observeRecent(8).collect { list ->
                _state.update { it.copy(jobs = list) }
            }
        }
    }

    private fun TrashEntity.toUiItem(): TrashUiItem {
        val parent = SafePaths.normalize(originalPath).substringBeforeLast('/', "")
        val location = when {
            parent.isEmpty() -> "Internal storage"
            else -> runCatching { SafePaths.relativeTo(parent, root) }.getOrDefault(parent).ifEmpty { "Internal storage" }
        }
        return TrashUiItem(id, name, kind, size, deletedAt, expiresAt, location)
    }

    fun restore(item: TrashUiItem) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val restored = withContext(Dispatchers.IO) { runCatching { trash.restore(item.id) }.getOrDefault(false) }
            if (restored) {
                withContext(Dispatchers.IO) { runCatching { coordinator.scan() } }
            }
            _state.update {
                it.copy(
                    busy = false,
                    snackbar = nextSnackbar(if (restored) "Restored ${item.name}" else "Couldn’t restore ${item.name}"),
                )
            }
        }
    }

    fun askPurge(item: TrashUiItem) {
        _state.update {
            it.copy(
                confirm = HistoryConfirm(
                    title = "Purge “${item.name}”?",
                    body = "This permanently deletes it and frees ${ByteFormat.format(item.size)}. It can’t be restored.",
                    confirmLabel = "Purge",
                    purgeIds = listOf(item.id),
                    emptyTrash = false,
                ),
            )
        }
    }

    fun askEmptyTrash() {
        val current = _state.value
        if (current.trash.isEmpty()) return
        _state.update {
            it.copy(
                confirm = HistoryConfirm(
                    title = "Empty Trash?",
                    body = "Permanently deletes ${current.trash.size} ${if (current.trash.size == 1) "item" else "items"} and frees ${ByteFormat.format(current.trashBytes)}. This can’t be undone.",
                    confirmLabel = "Empty Trash",
                    purgeIds = null,
                    emptyTrash = true,
                ),
            )
        }
    }

    fun dismissConfirm() = _state.update { it.copy(confirm = null) }

    fun confirmAction() {
        val prompt = _state.value.confirm ?: return
        _state.update { it.copy(confirm = null, busy = true) }
        viewModelScope.launch {
            val freed = withContext(Dispatchers.IO) {
                runCatching {
                    if (prompt.emptyTrash) trash.emptyTrash() else trash.purgeIds(prompt.purgeIds.orEmpty())
                }.getOrDefault(0L)
            }
            if (freed > 0) SoundFx.play(getApplication(), Sfx.CONFIRM)
            val message = if (freed > 0) "Freed ${ByteFormat.format(freed)}" else "Nothing was freed"
            _state.update { it.copy(busy = false, snackbar = nextSnackbar(message)) }
        }
    }

    fun dismissSnackbar(id: Long) {
        _state.update { if (it.snackbar?.id == id) it.copy(snackbar = null) else it }
    }

    private fun nextSnackbar(message: String): HistorySnackbar = HistorySnackbar(++snackbarSeq, message)
}
