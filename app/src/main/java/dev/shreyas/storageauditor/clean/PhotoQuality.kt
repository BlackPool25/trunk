package dev.shreyas.storageauditor.clean

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

enum class BlurLevel(val label: String) {
    VERY_BLURRY("Very blurry"),
    SOFT("Soft"),
    SHARP("Sharp"),
}

/**
 * Pure picture-quality metrics computed from a small grayscale copy (long edge 256 px).
 * Focus is designed like a "best shot" tool: it rewards sharpness where the picture is meant
 * to be sharp (the best tiles, so a blurred background doesn't hurt a portrait), plus global
 * Laplacian variance and Tenengrad gradient energy. Exposure looks at average brightness,
 * clipped highlights/shadows and contrast. Everything is scale-normalised by working on a
 * fixed resolution, so scores are comparable between photos.
 */
data class PhotoMetrics(
    val focus: Double,
    val globalFocus: Double,
    val sharpTileRatio: Double,
    val exposure: Double,
    val contrast: Double,
    val meanLuma: Double,
    val clipFraction: Double,
) {
    val blur: BlurLevel get() = PhotoQuality.blurLevel(focus, contrast)
}

object PhotoQuality {
    /** Focus score (0..1) below which a photo is labelled Very blurry. */
    const val VERY_BLURRY_BELOW = 0.27
    /** Focus score (0..1) below which a photo is labelled Soft. */
    const val SOFT_BELOW = 0.40
    /** Pictures with very little contrast (sky, whiteboard, solid colour) aren't called blurry. */
    const val MIN_CONTRAST_FOR_BLUR = 0.055

    private const val TILE_SHARP_VARIANCE = 70.0
    private const val LAP_VARIANCE_HALF = 220.0
    private const val TOP_TILE_HALF = 350.0
    private const val TENENGRAD_HALF = 800.0

    fun blurLevel(focus: Double, contrast: Double): BlurLevel = when {
        contrast < MIN_CONTRAST_FOR_BLUR -> BlurLevel.SHARP
        focus < VERY_BLURRY_BELOW -> BlurLevel.VERY_BLURRY
        focus < SOFT_BELOW -> BlurLevel.SOFT
        else -> BlurLevel.SHARP
    }

    /** Analyzes grayscale luma values (0..255, row-major) of a [w] x [h] image. */
    fun analyze(gray: IntArray, w: Int, h: Int): PhotoMetrics {
        require(gray.size == w * h) { "gray must hold w*h values" }
        if (w < 8 || h < 8) return PhotoMetrics(0.0, 0.0, 0.0, 0.5, 0.0, 0.5, 0.0)

        var sum = 0.0
        var sumSq = 0.0
        var clipped = 0
        for (value in gray) {
            sum += value
            sumSq += value.toDouble() * value
            if (value <= 8 || value >= 247) clipped++
        }
        val n = gray.size.toDouble()
        val mean = sum / n
        val variance = (sumSq / n - mean * mean).coerceAtLeast(0.0)
        val contrast = sqrt(variance) / 255.0
        val clipFraction = clipped / n

        var lapSum = 0.0
        var lapSq = 0.0
        var lapCount = 0
        var gradSum = 0.0
        var gradCount = 0
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val i = row + x
                val c = gray[i].toDouble()
                val lap = 4.0 * c - gray[i - 1] - gray[i + 1] - gray[i - w] - gray[i + w]
                lapSum += lap
                lapSq += lap * lap
                lapCount++
                val gx = (gray[i - w + 1] + 2 * gray[i + 1] + gray[i + w + 1]) -
                    (gray[i - w - 1] + 2 * gray[i - 1] + gray[i + w - 1])
                val gy = (gray[i + w - 1] + 2 * gray[i + w] + gray[i + w + 1]) -
                    (gray[i - w - 1] + 2 * gray[i - w] + gray[i - w + 1])
                gradSum += (gx * gx + gy * gy).toDouble()
                gradCount++
            }
        }
        val lapMean = if (lapCount > 0) lapSum / lapCount else 0.0
        val lapVariance = if (lapCount > 0) (lapSq / lapCount - lapMean * lapMean).coerceAtLeast(0.0) else 0.0
        // Sobel energy divided by 16 keeps it on a human-friendly scale.
        val tenengrad = if (gradCount > 0) (gradSum / gradCount) / 16.0 else 0.0

        // 4x4 tiles: judge sharpness by the tiles that contain the subject, not the bokeh background.
        val tiles = 4
        val tileVariances = ArrayList<Double>(tiles * tiles)
        for (ty in 0 until tiles) {
            val y0 = 1 + (h - 2) * ty / tiles
            val y1 = 1 + (h - 2) * (ty + 1) / tiles
            for (tx in 0 until tiles) {
                val x0 = 1 + (w - 2) * tx / tiles
                val x1 = 1 + (w - 2) * (tx + 1) / tiles
                var s = 0.0
                var s2 = 0.0
                var c = 0
                for (y in y0 until y1) {
                    for (x in x0 until x1) {
                        val i = y * w + x
                        val lap = 4.0 * gray[i] - gray[i - 1] - gray[i + 1] - gray[i - w] - gray[i + w]
                        s += lap
                        s2 += lap * lap
                        c++
                    }
                }
                if (c > 12) tileVariances.add((s2 / c - (s / c) * (s / c)).coerceAtLeast(0.0))
            }
        }
        tileVariances.sortDescending()
        val topCount = max(1, tileVariances.size / 4)
        val topMean = if (tileVariances.isEmpty()) 0.0 else tileVariances.take(topCount).average()
        val sharpTileRatio = if (tileVariances.isEmpty()) 0.0 else {
            tileVariances.count { it >= TILE_SHARP_VARIANCE } / tileVariances.size.toDouble()
        }

        val globalFocus = norm(lapVariance, LAP_VARIANCE_HALF)
        val regionFocus = norm(topMean, TOP_TILE_HALF)
        val gradientFocus = norm(tenengrad, TENENGRAD_HALF)
        val focus = (0.55 * regionFocus + 0.25 * globalFocus + 0.20 * gradientFocus).coerceIn(0.0, 1.0)
        val exposure = exposureScore(mean / 255.0, clipFraction, contrast)
        return PhotoMetrics(
            focus = focus,
            globalFocus = globalFocus,
            sharpTileRatio = sharpTileRatio,
            exposure = exposure,
            contrast = contrast,
            meanLuma = mean / 255.0,
            clipFraction = clipFraction,
        )
    }

    /** 0..1 exposure score from average brightness, clipped pixels and contrast. */
    fun exposureScore(mean: Double, clipFraction: Double, contrast: Double): Double {
        val meanScore = (1.0 - abs(mean - 0.46) / 0.34).coerceIn(0.0, 1.0)
        val clipScore = (1.0 - clipFraction / 0.12).coerceIn(0.0, 1.0)
        val contrastScore = (contrast / 0.20).coerceIn(0.0, 1.0)
        return 0.40 * meanScore + 0.35 * clipScore + 0.25 * contrastScore
    }

    /** 0..1 resolution score: 12 MP and above scores 1. */
    fun resolutionScore(width: Int, height: Int): Double =
        sqrt((width.toLong() * height.toLong()).toDouble() / 12_000_000.0).coerceIn(0.0, 1.0)

    /** 0..1 detail score from bits per pixel (1.8 bpp or more scores 1). */
    fun detailScore(fileBytes: Long, width: Int, height: Int): Double {
        val pixels = width.toLong() * height.toLong()
        if (pixels <= 0 || fileBytes <= 0) return 0.0
        return ((fileBytes.toDouble() * 8.0 / pixels) / 1.8).coerceIn(0.0, 1.0)
    }

    /** Composite 0..100 quality used to rank photos inside a similar group. */
    fun qualityScore(focus: Double, exposure: Double, resolution: Double, detail: Double): Double =
        100.0 * (0.55 * focus + 0.22 * exposure + 0.15 * resolution + 0.08 * detail)

    fun lightingLabel(exposure: Double): String = when {
        exposure >= 0.72 -> "Well lit"
        exposure >= 0.52 -> "Okay lighting"
        exposure >= 0.34 -> "Dim or harsh light"
        else -> "Poor light"
    }

    fun blurLabelText(level: BlurLevel): String = when (level) {
        BlurLevel.VERY_BLURRY -> "very blurry"
        BlurLevel.SOFT -> "soft"
        BlurLevel.SHARP -> "sharp"
    }

    fun qualityLabel(quality: Double): String = when {
        quality >= 68.0 -> "Excellent"
        quality >= 52.0 -> "Good"
        quality >= 36.0 -> "Fair"
        else -> "Low"
    }

    private fun norm(value: Double, half: Double): Double = if (value <= 0.0) 0.0 else value / (value + half)
}
