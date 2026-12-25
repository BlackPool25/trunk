package dev.shreyas.storageauditor.ui.savings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SavingsEstimatorTest {
    @Test fun `text files estimate zip saving`() {
        val estimate = SavingsEstimator.estimate("notes.txt", 10_000)!!
        assertEquals(SavingMethod.ZIP, estimate.method)
        assertEquals(6_000L, estimate.estimatedSavedBytes)
    }

    @Test fun `pdf estimates small zip saving`() {
        val estimate = SavingsEstimator.estimate("report.pdf", 10_000)!!
        assertEquals(SavingMethod.ZIP, estimate.method)
        assertEquals(1_000L, estimate.estimatedSavedBytes)
    }

    @Test fun `wav estimates flac saving`() {
        val estimate = SavingsEstimator.estimate("voice.wav", 10_000)!!
        assertEquals(SavingMethod.WAV_FLAC, estimate.method)
        assertEquals(4_500L, estimate.estimatedSavedBytes)
    }

    @Test fun `photos estimate webp saving above minimum size`() {
        val estimate = SavingsEstimator.estimate("IMG_0001.JPG", 1_000_000)!!
        assertEquals(SavingMethod.WEBP, estimate.method)
        assertEquals(250_000L, estimate.estimatedSavedBytes)
        assertNull(SavingsEstimator.estimate("tiny.png", 2_000))
    }

    @Test fun `videos estimate reencode saving above minimum size`() {
        val estimate = SavingsEstimator.estimate("clip.mp4", 10L * 1024 * 1024)!!
        assertEquals(SavingMethod.VIDEO_RENCODE, estimate.method)
        assertEquals((10L * 1024 * 1024 * 0.35).toLong(), estimate.estimatedSavedBytes)
    }

    @Test fun `compressed and unknown formats have no estimate`() {
        assertNull(SavingsEstimator.estimate("photo.webp", 1_000_000))
        assertNull(SavingsEstimator.estimate("archive.zip", 1_000_000))
        assertNull(SavingsEstimator.estimate("song.mp3", 1_000_000))
        assertNull(SavingsEstimator.estimate("README", 1_000))
        assertNull(SavingsEstimator.estimate("empty.txt", 0))
        assertNotNull(SavingsEstimator.estimate("SVG.svg", 5_000))
    }
}
