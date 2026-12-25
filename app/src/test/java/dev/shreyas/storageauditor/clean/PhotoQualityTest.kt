package dev.shreyas.storageauditor.clean

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoQualityTest {
    private val w = 128
    private val h = 96

    /** A smooth scene with a sharp 4 px texture on top; blurring removes the texture but keeps the scene. */
    private fun scene(withTexture: Boolean = true): IntArray = IntArray(w * h) { i ->
        val x = i % w
        val y = i / w
        val base = 70 + x * 110 / w + y * 50 / h
        val texture = if (withTexture) if (((x / 4) + (y / 4)) % 2 == 0) 24 else -24 else 0
        (base + texture).coerceIn(0, 255)
    }

    private fun boxBlur(src: IntArray, radius: Int, passes: Int = 2): IntArray {
        var current = src
        repeat(passes) {
            val out = IntArray(src.size)
            for (y in 0 until h) for (x in 0 until w) {
                var sum = 0
                var count = 0
                for (dy in -radius..radius) for (dx in -radius..radius) {
                    val nx = x + dx
                    val ny = y + dy
                    if (nx in 0 until w && ny in 0 until h) {
                        sum += current[ny * w + nx]
                        count++
                    }
                }
                out[y * w + x] = sum / count
            }
            current = out
        }
        return current
    }

    @Test fun `sharp texture scores far higher than a blurred copy`() {
        val sharpPixels = scene(withTexture = true)
        val sharp = PhotoQuality.analyze(sharpPixels, w, h)
        val blurred = PhotoQuality.analyze(boxBlur(sharpPixels, radius = 4), w, h)
        assertTrue("sharp focus ${sharp.focus}", sharp.focus > 0.45)
        assertTrue("blurred focus ${blurred.focus} vs sharp ${sharp.focus}", blurred.focus < sharp.focus - 0.2)
        assertTrue("sharp blur ${sharp.blur}", sharp.blur == BlurLevel.SHARP)
        assertTrue("blurred blur ${blurred.blur} contrast ${blurred.contrast} focus ${blurred.focus}", blurred.blur != BlurLevel.SHARP)
        val sharpQuality = PhotoQuality.qualityScore(sharp.focus, sharp.exposure, 0.8, 0.5)
        val blurredQuality = PhotoQuality.qualityScore(blurred.focus, blurred.exposure, 0.8, 0.5)
        assertTrue("quality sharp $sharpQuality blurred $blurredQuality", sharpQuality > blurredQuality)
    }

    @Test fun `flat and low contrast images are not labelled blurry`() {
        val flat = PhotoQuality.analyze(IntArray(w * h) { 128 }, w, h)
        assertTrue(flat.contrast < 0.01)
        assertEquals(BlurLevel.SHARP, flat.blur)
        val fog = IntArray(w * h) { i -> 120 + (i % w) / 40 }
        val fogMetrics = PhotoQuality.analyze(fog, w, h)
        assertEquals(BlurLevel.SHARP, fogMetrics.blur)
    }

    @Test fun `exposure score prefers balanced light over dark and clipped images`() {
        val balanced = IntArray(w * h) { i -> 20 + (i % w) * 200 / w }
        val dark = IntArray(w * h) { i -> 5 + (i % w) * 20 / w }
        val clipped = IntArray(w * h) { i -> 250 + (i % 5) }
        val balancedExposure = PhotoQuality.analyze(balanced, w, h).exposure
        val darkExposure = PhotoQuality.analyze(dark, w, h).exposure
        val clippedExposure = PhotoQuality.analyze(clipped, w, h).exposure
        assertTrue("balanced $balancedExposure", balancedExposure > 0.7)
        assertTrue("dark $darkExposure", darkExposure < balancedExposure - 0.2)
        assertTrue("clipped $clippedExposure", clippedExposure < balancedExposure - 0.2)
    }

    @Test fun `blur level thresholds and labels`() {
        assertEquals(BlurLevel.VERY_BLURRY, PhotoQuality.blurLevel(0.10, 0.2))
        assertEquals(BlurLevel.SOFT, PhotoQuality.blurLevel(0.33, 0.2))
        assertEquals(BlurLevel.SHARP, PhotoQuality.blurLevel(0.55, 0.2))
        assertEquals(BlurLevel.SHARP, PhotoQuality.blurLevel(0.05, 0.02))
        assertEquals("Very blurry", BlurLevel.VERY_BLURRY.label)
    }

    @Test fun `resolution and detail scores stay in range`() {
        assertEquals(1.0, PhotoQuality.resolutionScore(4000, 3000), 0.0001)
        assertTrue(PhotoQuality.resolutionScore(1280, 720) in 0.25..0.30)
        assertTrue(PhotoQuality.detailScore(2_000_000, 4000, 3000) <= 1.0)
        assertTrue(PhotoQuality.detailScore(10_000, 4000, 3000) in 0.0..0.1)
        assertTrue(PhotoQuality.qualityScore(0.6, 0.8, 0.9, 0.5) in 0.0..100.0)
        assertEquals("Well lit", PhotoQuality.lightingLabel(0.8))
        assertEquals("Poor light", PhotoQuality.lightingLabel(0.1))
    }
}
