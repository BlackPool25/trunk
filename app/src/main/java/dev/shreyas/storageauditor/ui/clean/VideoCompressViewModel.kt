package dev.shreyas.storageauditor.ui.clean

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.shreyas.storageauditor.archive.OutputFolders
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.data.db.BrowseFileRow
import dev.shreyas.storageauditor.jobs.JobRunner
import dev.shreyas.storageauditor.jobs.VideoCompressor
import dev.shreyas.storageauditor.jobs.VideoPreset
import dev.shreyas.storageauditor.jobs.VideoPresets
import dev.shreyas.storageauditor.scan.ScanCoordinator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class VideoRow(
    val file: BrowseFileRow,
    val durationMs: Long,
    val hdr: Boolean,
    val readable: Boolean,
) {
    val selectable: Boolean get() = readable && !hdr && durationMs > 0
}

data class VideoCompressUiState(
    val loading: Boolean = true,
    val loadedOnce: Boolean = false,
    val videos: List<VideoRow> = emptyList(),
    val totalCount: Int = 0,
    val totalBytes: Long = 0,
    val preset: VideoPreset = VideoPresets.BALANCED,
    val selectedIds: Set<Long> = emptySet(),
    val confirm: Boolean = false,
    val busy: Boolean = false,
    val snackbar: ReviewSnackbar? = null,
    val navigateToJob: Boolean = false,
) {
    val selectedRows: List<VideoRow> get() = videos.filter { it.file.id in selectedIds }
    val selectedCount: Int get() = selectedRows.size
    val selectedBytes: Long get() = selectedRows.sumOf { it.file.alloc }
    val estimatedSaving: Long get() = selectedRows.sumOf { VideoPresets.estimateSaved(it.file.size, it.durationMs, preset) }
}

class VideoCompressViewModel(private val app: Application) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)
    private val dao = db.cleanDao()
    private val root = OutputFolders.root()
    private val compressor = VideoCompressor(app, root)

    private val _state = MutableStateFlow(VideoCompressUiState())
    val state: StateFlow<VideoCompressUiState> = _state.asStateFlow()
    private var snackbarSeq = 0L

    init {
        load()
        viewModelScope.launch { ScanCoordinator.dataVersion.drop(1).collect { load() } }
    }

    fun load() {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val aggregate = dao.videosAggregate(MIN_BYTES)
                    val rows = dao.videos(MIN_BYTES, LIMIT).map { file ->
                        val probe = compressor.probe(java.io.File(file.path))
                        VideoRow(
                            file = file,
                            durationMs = probe?.durationMs ?: 0L,
                            hdr = probe?.hdr ?: false,
                            readable = probe != null,
                        )
                    }
                    Loaded(rows, aggregate.count, aggregate.totalAlloc)
                }.getOrNull()
            }
            if (loaded == null) {
                _state.update { it.copy(loading = false) }
                return@launch
            }
            _state.update { s ->
                val selectableIds = loaded.videos.filter { it.selectable }.map { it.file.id }.toSet()
                val selected = if (!s.loadedOnce) selectableIds else s.selectedIds.intersect(selectableIds)
                s.copy(
                    loading = false,
                    loadedOnce = true,
                    videos = loaded.videos,
                    totalCount = loaded.totalCount,
                    totalBytes = loaded.totalBytes,
                    selectedIds = selected,
                )
            }
        }
    }

    fun setPreset(preset: VideoPreset) {
        if (_state.value.busy || _state.value.preset.id == preset.id) return
        _state.update { it.copy(preset = preset) }
    }

    fun toggle(id: Long) {
        if (_state.value.busy) return
        val row = _state.value.videos.firstOrNull { it.file.id == id } ?: return
        if (!row.selectable) return
        _state.update { s -> s.copy(selectedIds = if (id in s.selectedIds) s.selectedIds - id else s.selectedIds + id) }
    }

    fun selectAll() {
        _state.update { s -> s.copy(selectedIds = s.videos.filter { it.selectable }.map { it.file.id }.toSet()) }
    }

    fun clearSelection() = _state.update { it.copy(selectedIds = emptySet()) }

    fun askCompress() {
        if (_state.value.selectedCount > 0 && !_state.value.busy) _state.update { it.copy(confirm = true) }
    }

    fun dismissConfirm() = _state.update { it.copy(confirm = false) }

    fun confirmCompress() {
        if (_state.value.busy) return
        val rows = _state.value.selectedRows.map { it.file }
        if (rows.isEmpty()) {
            _state.update { it.copy(confirm = false) }
            return
        }
        _state.update { it.copy(confirm = false, busy = true) }
        val jobId = JobRunner.get(app).startVideoCompression(rows, _state.value.preset)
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

    private data class Loaded(val videos: List<VideoRow>, val totalCount: Int, val totalBytes: Long)

    companion object {
        const val LIMIT = 60
        const val MIN_BYTES = 5L * 1024 * 1024
    }
}
