package dev.shreyas.storageauditor.scan

import android.os.StatFs
import android.util.Log
import dev.shreyas.storageauditor.core.SafePaths
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.data.db.ScanEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

class ScanCoordinator(
    private val db: AppDatabase,
    private val statProvider: StatProvider,
    private val root: String,
    private val workers: Int = ScanWalker.defaultWorkers(),
    private val freeSpaceProvider: (String) -> Pair<Long, Long> = { path ->
        val stat = StatFs(path)
        stat.availableBytes to stat.totalBytes
    },
    private val limits: BatchLimits = BatchLimits(),
    private val now: () -> Long = System::currentTimeMillis,
    private val appPackage: String? = null,
) {
    /** Shared across every ScanCoordinator instance so all screens see the same live scan. */
    val progress: StateFlow<ScanProgress?> get() = sharedProgress
    private val rootNormalized = SafePaths.normalize(root)
    private val excluded: (String) -> Boolean = { relativePath ->
        SafePaths.isExcludedRelative(relativePath) ||
            (appPackage != null && SafePaths.isOwnAppDir(relativePath, appPackage))
    }

    /**
     * Runs a scan, waiting for any other scan in this process to finish first. Progress, the
     * scanning flag and the data-version counter are shared app-wide.
     */
    suspend fun scan(): ScanResult = scanMutex.withLock {
        scanning.value = true
        try {
            runScan()
        } finally {
            scanning.value = false
            dataVersion.value = dataVersion.value + 1
        }
    }

    private suspend fun runScan(): ScanResult {
        val startedAt = now()
        sharedProgress.value = ScanProgress(ScanPhase.ENUMERATING)
        val scanId = db.scanDao().insert(ScanEntity(startedAt = startedAt, workers = workers))
        val writer = ScanDatabaseWriter(db)
        val folderIds = HashMap<String, Long>()
        var counters = ScanDatabaseWriter.WriteCounters()
        var dirsDone = 0
        var filesSeen = 0
        var bytesSeen = 0L
        var errorDirs = 0
        var lastEmit = 0L
        val batch = ArrayList<DirSnapshot>()
        var batchFiles = 0
        val writeContext = Dispatchers.IO.limitedParallelism(1)

        suspend fun flush() {
            if (batch.isEmpty()) return
            val toWrite = ArrayList(batch)
            batch.clear()
            batchFiles = 0
            counters = counters + withContext(writeContext) { writer.writeBatch(toWrite, folderIds) }
        }

        fun emitProgress(
            phase: ScanPhase = ScanPhase.ENUMERATING,
            currentDir: String? = null,
            force: Boolean = false,
            message: String? = null,
        ) {
            val timestamp = now()
            if (!force && timestamp - lastEmit < 100L) return
            lastEmit = timestamp
            sharedProgress.value = ScanProgress(phase, dirsDone, filesSeen, bytesSeen, currentDir, errorDirs, message)
        }

        try {
            folderIds[rootNormalized] = writer.ensureRoot(
                rootNormalized,
                rootNormalized.substringAfterLast('/').ifEmpty { rootNormalized },
            )
            val walker = ScanWalker(statProvider, rootNormalized, workers, excluded)
            withContext(Dispatchers.IO) {
                walker.snapshots().buffer(32).collect { snapshot ->
                    if (snapshot.parentPath == null && snapshot.readError) {
                        throw IOException("Storage is not readable. Check All Files Access.")
                    }
                    batch.add(snapshot)
                    batchFiles += snapshot.files.size
                    dirsDone++
                    filesSeen += snapshot.files.size
                    bytesSeen += snapshot.files.sumOf { it.entry.alloc }
                    if (snapshot.readError) errorDirs++
                    emitProgress(currentDir = snapshot.dirPath)
                    if (batch.size >= limits.maxDirsPerBatch || batchFiles >= limits.maxFilesPerBatch) {
                        flush()
                    }
                }
            }
            flush()
            sharedProgress.value = ScanProgress(ScanPhase.ROLLUP, dirsDone, filesSeen, bytesSeen, message = null)
            withContext(writeContext) {
                writer.rollup()
                runCatching { db.openHelper.writableDatabase.execSQL("PRAGMA optimize") }
            }
            val finishedAt = now()
            val durationMs = (finishedAt - startedAt).coerceAtLeast(0L)
            val totalFiles = withContext(writeContext) { db.fileDao().count() }
            val totalBytes = withContext(writeContext) { db.fileDao().totalAlloc() }
            val (freeBytes, totalStorage) = freeSpaceProvider(rootNormalized)
            val stats = ScanStats(
                files = totalFiles,
                dirs = dirsDone,
                bytes = totalBytes,
                filesInserted = counters.filesInserted,
                filesUpdated = counters.filesUpdated,
                filesDeleted = counters.filesDeleted,
                foldersInserted = counters.foldersInserted,
                foldersDeleted = counters.foldersDeleted,
            )
            db.scanDao().finish(scanId, finishedAt, totalFiles, dirsDone, totalBytes, freeBytes, totalStorage, workers, durationMs, true)
            sharedProgress.value = ScanProgress(ScanPhase.DONE, dirsDone, filesSeen, bytesSeen, currentDir = null, errorDirs = errorDirs)
            val filesPerSec = if (durationMs > 0) totalFiles * 1000L / durationMs else 0L
            Log.i(
                "AuditorBench",
                "scan files=$totalFiles dirs=$dirsDone durationMs=$durationMs filesPerSec=$filesPerSec " +
                    "inserted=${counters.filesInserted} updated=${counters.filesUpdated} deleted=${counters.filesDeleted}",
            )
            return ScanResult(scanId, true, stats, durationMs)
        } catch (cancelled: CancellationException) {
            withContext(NonCancellable) {
                finishIncomplete(scanId, startedAt, dirsDone)
                sharedProgress.value = ScanProgress(ScanPhase.CANCELLED, dirsDone, filesSeen, bytesSeen, null, errorDirs)
            }
            throw cancelled
        } catch (error: Exception) {
            withContext(NonCancellable) {
                finishIncomplete(scanId, startedAt, dirsDone)
                sharedProgress.value = ScanProgress(ScanPhase.FAILED, dirsDone, filesSeen, bytesSeen, null, errorDirs, error.message ?: "Scan failed")
            }
            Log.w("AuditorBench", "scan failed", error)
            val stats = ScanStats(
                files = 0,
                dirs = dirsDone,
                bytes = bytesSeen,
                filesInserted = counters.filesInserted,
                filesUpdated = counters.filesUpdated,
                filesDeleted = counters.filesDeleted,
                foldersInserted = counters.foldersInserted,
                foldersDeleted = counters.foldersDeleted,
            )
            return ScanResult(scanId, false, stats, (now() - startedAt).coerceAtLeast(0L), error.message ?: "Scan failed")
        }
    }

    private suspend fun finishIncomplete(scanId: Long, startedAt: Long, dirsDone: Int) {
        val finishedAt = now()
        val (freeBytes, totalStorage) = runCatching { freeSpaceProvider(rootNormalized) }.getOrDefault(0L to 0L)
        val totalFiles = runCatching { db.fileDao().count() }.getOrDefault(0)
        val totalBytes = runCatching { db.fileDao().totalAlloc() }.getOrDefault(0L)
        runCatching {
            db.scanDao().finish(
                id = scanId,
                finishedAt = finishedAt,
                files = totalFiles,
                dirs = dirsDone,
                bytes = totalBytes,
                freeBytes = freeBytes,
                totalBytes = totalStorage,
                workers = workers,
                durationMs = (finishedAt - startedAt).coerceAtLeast(0L),
                complete = false,
            )
        }
    }

    companion object {
        private val scanMutex = Mutex()
        private val sharedProgress = MutableStateFlow<ScanProgress?>(null)

        /** True while any scan is running anywhere in the app. */
        val scanning = MutableStateFlow(false)

        /** Bumped after every finished scan so open screens can refresh their lists. */
        val dataVersion = MutableStateFlow(0L)

        /** Shared live progress of whichever scan is running. */
        val progressFlow: StateFlow<ScanProgress?> get() = sharedProgress
    }
}
