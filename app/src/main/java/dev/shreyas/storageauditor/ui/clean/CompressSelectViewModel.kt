package dev.shreyas.storageauditor.ui.clean

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.data.db.BrowseFileRow
import dev.shreyas.storageauditor.jobs.JobRunner
import dev.shreyas.storageauditor.scan.ScanCoordinator
import dev.shreyas.storageauditor.ui.savings.SavingsEstimator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class CompressKind { PHOTOS, AUDIO }

data class CompressSelectUiState(
    val kind: CompressKind,
    val loading: Boolean = true,
    val loadedOnce: Boolean = false,
    val files: List<BrowseFileRow> = emptyList(),
    val totalCount: Int = 0,
    val totalBytes: Long = 0,
    val selectedIds: Set<Long> = emptySet(),
    val confirm: Boolean = false,
    val busy: Boolean = false,
    val snackbar: ReviewSnackbar? = null,
    val navigateToJob: Boolean = false,
) {
    val selectedFiles: List<BrowseFileRow> get() = files.filter { it.id in selectedIds }
    val selectedCount: Int get() = selectedFiles.size
    val selectedBytes: Long get() = selectedFiles.sumOf { it.alloc }
    val estimatedSaving: Long get() = selectedFiles.sumOf { estimateFor(kind, it) }
}

fun estimateFor(kind: CompressKind, file: BrowseFileRow): Long =
    SavingsEstimator.estimate(file.name, file.size)?.estimatedSavedBytes
        ?: if (kind == CompressKind.PHOTOS) (file.size * 0.25).toLong() else (file.size * 0.45).toLong()

class CompressSelectViewModel(private val app: Application, val kind: CompressKind) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)
    private val dao = db.cleanDao()

    private val _state = MutableStateFlow(CompressSelectUiState(kind = kind))
    val state: StateFlow<CompressSelectUiState> = _state.asStateFlow()
    private var snackbarSeq = 0L

    init {
        load()
        viewModelScope.launch { ScanCoordinator.dataVersion.drop(1).collect { load() } }
    }

    fun load() {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    if (kind == CompressKind.PHOTOS) {
                        val aggregate = dao.compressiblePhotosAggregate(MIN_PHOTO_BYTES)
                        Loaded(dao.compressiblePhotos(MIN_PHOTO_BYTES, LIMIT), aggregate.count, aggregate.totalAlloc)
                    } else {
                        val aggregate = dao.wavFilesAggregate(MIN_AUDIO_BYTES)
                        Loaded(dao.wavFiles(MIN_AUDIO_BYTES, LIMIT), aggregate.count, aggregate.totalAlloc)
                    }
                }.getOrNull()
            }
            if (loaded == null) {
                _state.update { it.copy(loading = false) }
                return@launch
            }
            _state.update { s ->
                val ids = loaded.files.map { it.id }.toSet()
                val selected = if (!s.loadedOnce) ids else s.selectedIds.intersect(ids)
                s.copy(
                    loading = false,
                    loadedOnce = true,
                    files = loaded.files,
                    totalCount = loaded.totalCount,
                    totalBytes = loaded.totalBytes,
                    selectedIds = selected,
                )
            }
        }
    }

    fun toggle(id: Long) {
        if (_state.value.busy) return
        _state.update { s -> s.copy(selectedIds = if (id in s.selectedIds) s.selectedIds - id else s.selectedIds + id) }
    }

    fun selectAll() {
        _state.update { it.copy(selectedIds = it.files.map { f -> f.id }.toSet()) }
    }

    fun clearSelection() {
        _state.update { it.copy(selectedIds = emptySet()) }
    }

    fun askCompress() {
        if (_state.value.selectedCount > 0 && !_state.value.busy) _state.update { it.copy(confirm = true) }
    }

    fun dismissConfirm() = _state.update { it.copy(confirm = false) }

    fun confirmCompress() {
        if (_state.value.busy) return
        val rows = _state.value.selectedFiles
        if (rows.isEmpty()) {
            _state.update { it.copy(confirm = false) }
            return
        }
        _state.update { it.copy(confirm = false, busy = true) }
        val runner = JobRunner.get(app)
        val jobId = if (kind == CompressKind.PHOTOS) runner.startPhotoCompression(rows) else runner.startAudioCompression(rows)
        if (jobId < 0) {
            _state.update { it.copy(busy = false, snackbar = nextSnackbar("Another job is still running. Open it from the Clean tab.", false)) }
        } else {
            _state.update { it.copy(busy = false, navigateToJob = true) }
        }
    }

    fun consumeNavigateToJob() = _state.update { it.copy(navigateToJob = false) }

    fun dismissSnackbar(id: Long) {
        _state.update { if (it.snackbar?.id == id) it.copy(snackbar = null) else it }
    }

    private fun nextSnackbar(message: String, canUndo: Boolean): ReviewSnackbar = ReviewSnackbar(++snackbarSeq, message, canUndo)

    private data class Loaded(val files: List<BrowseFileRow>, val totalCount: Int, val totalBytes: Long)

    companion object {
        const val LIMIT = 300
        const val MIN_PHOTO_BYTES = 100L * 1024
        const val MIN_AUDIO_BYTES = 32L * 1024
    }
}
