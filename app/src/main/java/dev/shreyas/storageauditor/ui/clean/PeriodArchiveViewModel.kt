package dev.shreyas.storageauditor.ui.clean

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.shreyas.storageauditor.archive.PeriodGroup
import dev.shreyas.storageauditor.archive.PeriodGrouping
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.jobs.JobRunner
import dev.shreyas.storageauditor.jobs.PeriodPlan
import dev.shreyas.storageauditor.model.PeriodGranularity
import dev.shreyas.storageauditor.scan.ScanCoordinator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PeriodArchiveUiState(
    val loading: Boolean = true,
    val granularity: PeriodGranularity = PeriodGranularity.YEAR,
    val compressibleOnly: Boolean = true,
    val groups: List<PeriodGroup> = emptyList(),
    val selectedKeys: Set<String> = emptySet(),
    val confirm: Boolean = false,
    val busy: Boolean = false,
    val snackbar: ReviewSnackbar? = null,
    val navigateToJob: Boolean = false,
) {
    val selectedGroups: List<PeriodGroup> get() = groups.filter { it.bucket.key in selectedKeys }
    val selectedFiles: Int get() = selectedGroups.sumOf { it.fileCount }
    val selectedBytes: Long get() = selectedGroups.sumOf { it.bytes }
}

class PeriodArchiveViewModel(private val app: Application) : AndroidViewModel(app) {
    private val dao = AppDatabase.get(app).cleanDao()
    private val _state = MutableStateFlow(PeriodArchiveUiState())
    val state: StateFlow<PeriodArchiveUiState> = _state.asStateFlow()
    private var snackbarSeq = 0L
    private var loadJob: Job? = null

    init {
        load()
        viewModelScope.launch { ScanCoordinator.dataVersion.drop(1).collect { load(resetSelection = false) } }
    }

    fun load(resetSelection: Boolean = true) {
        val current = _state.value
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val groups = withContext(Dispatchers.IO) {
                runCatching { PeriodGrouping.group(dao.periodBuckets(current.compressibleOnly), current.granularity) }
                    .getOrDefault(emptyList())
            }
            _state.update { s ->
                val keys = groups.map { it.bucket.key }.toSet()
                val selected = if (resetSelection || s.selectedKeys.isEmpty() && s.groups.isEmpty()) keys else s.selectedKeys.intersect(keys)
                s.copy(loading = false, groups = groups, selectedKeys = selected)
            }
        }
    }

    fun setGranularity(granularity: PeriodGranularity) {
        if (_state.value.granularity == granularity || _state.value.busy) return
        _state.update { it.copy(granularity = granularity, selectedKeys = emptySet(), loading = true) }
        load(resetSelection = true)
    }

    fun setCompressibleOnly(compressibleOnly: Boolean) {
        if (_state.value.compressibleOnly == compressibleOnly || _state.value.busy) return
        _state.update { it.copy(compressibleOnly = compressibleOnly, selectedKeys = emptySet(), loading = true) }
        load(resetSelection = true)
    }

    fun toggleGroup(key: String) {
        if (_state.value.busy) return
        _state.update { s -> s.copy(selectedKeys = if (key in s.selectedKeys) s.selectedKeys - key else s.selectedKeys + key) }
    }

    fun selectAll() = _state.update { s -> s.copy(selectedKeys = s.groups.map { it.bucket.key }.toSet()) }

    fun clearSelection() = _state.update { it.copy(selectedKeys = emptySet()) }

    fun askArchive() {
        if (_state.value.selectedKeys.isNotEmpty() && !_state.value.busy) _state.update { it.copy(confirm = true) }
    }

    fun dismissConfirm() = _state.update { it.copy(confirm = false) }

    fun confirmArchive() {
        val current = _state.value
        if (current.busy) return
        if (current.selectedGroups.isEmpty()) {
            _state.update { it.copy(confirm = false) }
            return
        }
        _state.update { it.copy(confirm = false, busy = true) }
        val plans = current.selectedGroups.map { PeriodPlan(it.bucket, it.fileCount, it.bytes) }
        val jobId = JobRunner.get(app).startPeriodArchive(plans, current.granularity, current.compressibleOnly)
        if (jobId < 0) {
            _state.update { it.copy(busy = false, snackbar = nextSnackbar("Another job is still running. Open it from the Clean tab.")) }
        } else {
            _state.update { it.copy(busy = false, navigateToJob = true) }
        }
    }

    fun consumeNavigateToJob() = _state.update { it.copy(navigateToJob = false) }

    fun dismissSnackbar(id: Long) {
        _state.update { if (it.snackbar?.id == id) it.copy(snackbar = null) else it }
    }

    private fun nextSnackbar(message: String): ReviewSnackbar = ReviewSnackbar(++snackbarSeq, message, false)
}
