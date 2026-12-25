package dev.shreyas.storageauditor.ui.dashboard

import android.app.Application
import android.os.StatFs
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.shreyas.storageauditor.core.SafePaths
import dev.shreyas.storageauditor.core.StorageRoots
import dev.shreyas.storageauditor.data.StatsRepository
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.permissions.AllFilesAccess
import dev.shreyas.storageauditor.scan.AndroidStatProvider
import dev.shreyas.storageauditor.scan.ScanCoordinator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DashboardViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.get(application)
    private val repository = StatsRepository(db)
    private val root = StorageRoots.primaryRoot()
    private val normalizedRoot = SafePaths.normalize(root)
    private val coordinator = ScanCoordinator(
        db = db,
        statProvider = AndroidStatProvider(),
        root = root,
        appPackage = application.packageName,
    )

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()
    private var scanJob: Job? = null

    init {
        viewModelScope.launch {
            combine(
                repository.observeTotalAlloc(),
                repository.observeByCategory(),
                repository.observeTopFolders(6),
                repository.observeLatestScan(),
                repository.observeTotalFreed(),
            ) { total, categories, folders, scan, freed ->
                DashboardUiState(
                    totalAlloc = total,
                    categories = categories
                        .map { CategorySlice(it.category, it.alloc, it.count) }
                        .sortedByDescending { it.alloc },
                    topFolders = folders
                        .filter { SafePaths.normalize(it.path) != normalizedRoot }
                        .map { folder ->
                            FolderItem(
                                path = folder.path,
                                name = folder.name,
                                relativePath = SafePaths.relativeTo(folder.path, normalizedRoot),
                                alloc = folder.alloc,
                                fileCount = folder.fileCount,
                            )
                        },
                    latestScan = scan?.let { entity ->
                        ScanSummary(
                            files = entity.files,
                            dirs = entity.dirs,
                            bytes = entity.bytes,
                            durationMs = entity.durationMs,
                            complete = entity.complete,
                            finishedAt = entity.finishedAt ?: entity.startedAt,
                            filesPerSec = if (entity.durationMs > 0) (entity.files * 1000L / entity.durationMs).toInt() else 0,
                        )
                    },
                    freedSinceFirst = freed,
                )
            }.collect { base ->
                _uiState.update { current ->
                    current.copy(
                        totalAlloc = base.totalAlloc,
                        categories = base.categories,
                        topFolders = base.topFolders,
                        latestScan = base.latestScan,
                        freedSinceFirst = base.freedSinceFirst,
                        fileCount = base.latestScan?.files ?: current.fileCount,
                    )
                }
            }
        }
        viewModelScope.launch {
            coordinator.progress.collect { progress -> _uiState.update { it.copy(progress = progress) } }
        }
        viewModelScope.launch { refreshFromDisk() }
    }

    fun scan() {
        if (_uiState.value.scanning) return
        if (!AllFilesAccess.isGranted(getApplication())) {
            _uiState.update { it.copy(error = "All Files Access is off. Grant access to scan.") }
            return
        }
        _uiState.update { it.copy(scanning = true, error = null) }
        scanJob = viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) { coordinator.scan() }
                refreshFromDisk()
                _uiState.update {
                    it.copy(
                        scanning = false,
                        error = result.error ?: if (!result.complete) "The scan didn't finish" else null,
                    )
                }
                Log.i(
                    "AuditorBench",
                    "dashboard files=${_uiState.value.fileCount} totalAlloc=${_uiState.value.totalAlloc} " +
                        "dbSize=${_uiState.value.dbSizeBytes}",
                )
            } catch (cancelled: CancellationException) {
                _uiState.update { it.copy(scanning = false) }
                throw cancelled
            } catch (error: Exception) {
                _uiState.update { it.copy(scanning = false, error = error.message ?: "Unknown error") }
            }
        }
    }

    fun cancelScan() {
        scanJob?.cancel()
    }

    fun refreshStorage() {
        viewModelScope.launch { refreshFromDisk() }
    }

    private suspend fun refreshFromDisk() {
        val (free, total) = withContext(Dispatchers.IO) {
            val stat = StatFs(root)
            stat.availableBytes to stat.totalBytes
        }
        val dbBytes = withContext(Dispatchers.IO) { runCatching { repository.dbSizeBytes() }.getOrDefault(0L) }
        val count = withContext(Dispatchers.IO) { runCatching { repository.fileCount() }.getOrDefault(0) }
        _uiState.update {
            it.copy(
                storageFree = free,
                storageTotal = total,
                dbSizeBytes = dbBytes,
                fileCount = maxOf(it.fileCount, count),
            )
        }
    }
}
