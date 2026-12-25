package dev.shreyas.storageauditor.scan

enum class ScanPhase { ENUMERATING, WRITING, ROLLUP, DONE, FAILED, CANCELLED }

data class ScanProgress(
    val phase: ScanPhase,
    val dirsDone: Int = 0,
    val filesSeen: Int = 0,
    val bytesSeen: Long = 0,
    val currentDir: String? = null,
    val errorDirs: Int = 0,
    val message: String? = null,
)

data class ScanStats(
    val files: Int,
    val dirs: Int,
    val bytes: Long,
    val filesInserted: Int,
    val filesUpdated: Int,
    val filesDeleted: Int,
    val foldersInserted: Int,
    val foldersDeleted: Int,
)

data class ScanResult(
    val scanId: Long,
    val complete: Boolean,
    val stats: ScanStats,
    val durationMs: Long,
    val error: String? = null,
)

data class BatchLimits(
    val maxDirsPerBatch: Int = 64,
    val maxFilesPerBatch: Int = 2000,
)
