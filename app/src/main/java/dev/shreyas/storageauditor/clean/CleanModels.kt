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
    /** 0..1 focus score: sharpness where the picture is meant to be sharp. */
    val focus: Double,
    /** 0..1 exposure quality. */
    val exposure: Double,
    /** 0..100 composite quality used to rank the group. */
    val quality: Double,
    val width: Int,
    val height: Int,
    val blur: BlurLevel,
) {
    val megapixels: Double get() = width.toLong() * height / 1_000_000.0
}

data class SimilarGroup(
    val key: String,
    /** Sorted best first; the first photo is the suggested keeper ([keepId]). */
    val photos: List<SimilarPhoto>,
    val keepId: Long,
    /** Short plain-language reason the suggested keeper won, e.g. "Sharpest of the group". */
    val keeperReason: String,
) {
    val reclaimable: Long get() = photos.filter { it.file.id != keepId }.sumOf { it.file.alloc }
}

/** A photo flagged as soft or blurry by the focus score. */
data class BlurryPhoto(
    val file: BrowseFileRow,
    val focus: Double,
    val exposure: Double,
    val quality: Double,
    val blur: BlurLevel,
    val width: Int,
    val height: Int,
)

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
    val blurryPhotos: Int = 0,
    val veryBlurryPhotos: Int = 0,
    val error: String? = null,
)
