package dev.shreyas.storageauditor.ui.savings

enum class SavingMethod(val label: String) {
    ZIP("Archive (ZIP)"),
    WEBP("Photo → WebP"),
    VIDEO_RENCODE("Video re-encode"),
    WAV_FLAC("WAV → FLAC"),
}

data class SavingEstimate(
    val method: SavingMethod,
    val estimatedSavedBytes: Long,
    val note: String,
)

/**
 * Conservative, clearly-labelled estimates used in the basket and preview so people know what
 * selective compression or archiving could realistically save. These are estimates only.
 */
object SavingsEstimator {
    private val TEXT_EXTS = setOf("txt", "md", "csv", "json", "xml", "log", "html", "htm", "svg", "rtf")
    private val PHOTO_EXTS = setOf("jpg", "jpeg", "png")
    private val VIDEO_EXTS = setOf("mp4", "mkv", "mov", "webm", "3gp", "m4v", "avi")
    private const val PHOTO_MIN_SIZE = 100L * 1024
    private const val VIDEO_MIN_SIZE = 5L * 1024 * 1024

    fun estimate(fileName: String, size: Long): SavingEstimate? {
        if (size <= 0) return null
        val dot = fileName.lastIndexOf('.')
        if (dot <= 0 || dot == fileName.length - 1) return null
        val ext = fileName.substring(dot + 1).lowercase()
        return when {
            ext in TEXT_EXTS -> SavingEstimate(
                method = SavingMethod.ZIP,
                estimatedSavedBytes = (size * 0.60).toLong(),
                note = "Text and documents usually shrink about 60% in a ZIP.",
            )
            ext == "pdf" -> SavingEstimate(
                method = SavingMethod.ZIP,
                estimatedSavedBytes = (size * 0.10).toLong(),
                note = "PDFs usually shrink about 10% in a ZIP.",
            )
            ext == "wav" -> SavingEstimate(
                method = SavingMethod.WAV_FLAC,
                estimatedSavedBytes = (size * 0.45).toLong(),
                note = "Lossless WAV → FLAC saves about 45%.",
            )
            ext in PHOTO_EXTS && size >= PHOTO_MIN_SIZE -> SavingEstimate(
                method = SavingMethod.WEBP,
                estimatedSavedBytes = (size * 0.25).toLong(),
                note = "WebP is usually about 25% smaller than JPEG or PNG at good quality.",
            )
            ext in VIDEO_EXTS && size >= VIDEO_MIN_SIZE -> SavingEstimate(
                method = SavingMethod.VIDEO_RENCODE,
                estimatedSavedBytes = (size * 0.35).toLong(),
                note = "Re-encoding video usually saves about 35%.",
            )
            else -> null
        }
    }

    /** Expected ZIP size for the given file (best-effort estimate, used in archive confirmation). */
    fun estimatedZipBytes(fileName: String, size: Long): Long {
        if (size <= 0) return 0
        val dot = fileName.lastIndexOf('.')
        if (dot <= 0 || dot == fileName.length - 1) return size
        val ext = fileName.substring(dot + 1).lowercase()
        return when {
            ext in TEXT_EXTS -> (size * 0.40).toLong()
            ext == "pdf" -> (size * 0.90).toLong()
            ext == "wav" -> (size * 0.55).toLong()
            else -> size
        }
    }
}
