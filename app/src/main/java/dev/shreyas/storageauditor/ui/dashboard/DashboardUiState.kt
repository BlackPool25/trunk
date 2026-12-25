package dev.shreyas.storageauditor.ui.dashboard

import androidx.compose.runtime.Immutable
import dev.shreyas.storageauditor.model.Category
import dev.shreyas.storageauditor.scan.ScanProgress

@Immutable
data class CategorySlice(val category: Category, val alloc: Long, val count: Int)

@Immutable
data class FolderItem(
    val path: String,
    val name: String,
    val relativePath: String,
    val alloc: Long,
    val fileCount: Int,
)

@Immutable
data class ScanSummary(
    val files: Int,
    val dirs: Int,
    val bytes: Long,
    val durationMs: Long,
    val complete: Boolean,
    val finishedAt: Long,
    val filesPerSec: Int,
)

@Immutable
data class DashboardUiState(
    val scanning: Boolean = false,
    val progress: ScanProgress? = null,
    val totalAlloc: Long = 0,
    val fileCount: Int = 0,
    val categories: List<CategorySlice> = emptyList(),
    val topFolders: List<FolderItem> = emptyList(),
    val latestScan: ScanSummary? = null,
    val freedSinceFirst: Long = 0,
    val storageTotal: Long = 0,
    val storageFree: Long = 0,
    val dbSizeBytes: Long = 0,
    val cleanupCount: Int = 0,
    val cleanupBytes: Long = 0,
    val cleanupLoaded: Boolean = false,
    val error: String? = null,
)
