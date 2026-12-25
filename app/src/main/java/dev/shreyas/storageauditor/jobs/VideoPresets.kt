package dev.shreyas.storageauditor.jobs

data class VideoPreset(
    val id: String,
    val label: String,
    val blurb: String,
    val capShortEdge: Int,
    /** Fixed video bitrate, or 0 when [targetBytes] drives the bitrate. */
    val bitrateBps: Int,
    val targetBytes: Long?,
)

object VideoPresets {
    private const val AUDIO_BPS = 128_000

    val BALANCED = VideoPreset(
        id = "balanced",
        label = "Balanced",
        blurb = "Up to 1080p · H.264 · about 35% smaller",
        capShortEdge = 1080,
        bitrateBps = 4_000_000,
        targetBytes = null,
    )
    val SAVE_SPACE = VideoPreset(
        id = "save_space",
        label = "Save space",
        blurb = "Up to 720p · smallest files, softer detail",
        capShortEdge = 720,
        bitrateBps = 1_500_000,
        targetBytes = null,
    )
    val FIT_16 = VideoPreset(
        id = "fit_16",
        label = "Fit under 16 MB",
        blurb = "Good for sharing · resolution adapts to length",
        capShortEdge = 1080,
        bitrateBps = 0,
        targetBytes = 16L * 1024 * 1024,
    )
    val FIT_50 = VideoPreset(
        id = "fit_50",
        label = "Fit under 50 MB",
        blurb = "Good for long clips · resolution adapts to length",
        capShortEdge = 1080,
        bitrateBps = 0,
        targetBytes = 50L * 1024 * 1024,
    )
    val ALL = listOf(BALANCED, SAVE_SPACE, FIT_16, FIT_50)

    /** Resolves the resolution cap and video bitrate for a clip of [durationMs]. */
    fun resolve(preset: VideoPreset, durationMs: Long): Pair<Int, Int> {
        if (preset.targetBytes == null) return preset.capShortEdge to preset.bitrateBps
        val seconds = (durationMs / 1000.0).coerceAtLeast(1.0)
        val totalBps = preset.targetBytes * 8.0 * 0.94 / seconds
        val videoBps = (totalBps - AUDIO_BPS).coerceAtLeast(180_000.0).coerceAtMost(12_000_000.0)
        val cap = when {
            videoBps >= 3_000_000 -> 1080
            videoBps >= 1_200_000 -> 720
            videoBps >= 500_000 -> 480
            else -> 360
        }
        return cap to videoBps.toInt()
    }

    /** Rough size of the re-encoded file; the real job reports verified savings. */
    fun estimateSaved(fileBytes: Long, durationMs: Long, preset: VideoPreset): Long {
        val (_, bitrate) = resolve(preset, durationMs)
        val seconds = durationMs / 1000.0
        val estimatedOut = ((bitrate + AUDIO_BPS) * seconds / 8.0).toLong()
        return (fileBytes - estimatedOut).coerceAtLeast(0)
    }
}
