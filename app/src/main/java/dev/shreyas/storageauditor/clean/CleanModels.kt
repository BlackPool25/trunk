package dev.shreyas.storageauditor.clean

import dev.shreyas.storageauditor.data.db.BrowseFileRow

/** Fast suggestions computed straight from the index (no content hashing needed). */
enum class SuggestionKind { LARGE_FILES, OLD_WHATSAPP, LEFTOVER_APKS, THUMBNAIL_CACHES, EMPTY_FOLDERS, ZERO_BYTE }

data class SuggestionSummary(
    val kind: SuggestionKind,
    val count: Int,
    val bytes: Long,
)

data class DuplicateGroup(
    val key: String,
    val size: Long,
    val allocEach: Long,
    val files: List<BrowseFileRow>,
) {
    val reclaimable: Long get() = allocEach * (files.size - 1).coerceAtLeast(0)
}

data class SimilarPhoto(
    val file: BrowseFileRow,
    val sharpness: Double,
    val width: Int,
    val height: Int,
)

data class SimilarGroup(
    val key: String,
    val photos: List<SimilarPhoto>,
    /** Best guess from sharpness (then resolution), first in [photos]. */
    val keepId: Long,
) {
    val reclaimable: Long get() = photos.filter { it.file.id != keepId }.sumOf { it.file.alloc }
}

enum class AnalysisStage { DUPLICATES, PHOTOS }

data class AnalysisProgress(
    val stage: AnalysisStage,
    val done: Int,
    val total: Int,
    val currentName: String,
)

data class AnalysisResult(
    val duplicates: Int = 0,
    val duplicateGroups: Int = 0,
    val duplicateBytes: Long = 0,
    val similarGroups: Int = 0,
    val similarBytes: Long = 0,
    val error: String? = null,
)
