package dev.shreyas.storageauditor.jobs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoPresetsTest {
    @Test fun `fixed presets keep their cap and bitrate`() {
        val (cap, bitrate) = VideoPresets.resolve(VideoPresets.BALANCED, 60_000)
        assertEquals(1080, cap)
        assertEquals(4_000_000, bitrate)
        val (smallCap, smallBitrate) = VideoPresets.resolve(VideoPresets.SAVE_SPACE, 60_000)
        assertEquals(720, smallCap)
        assertEquals(1_500_000, smallBitrate)
    }

    @Test fun `fit under 16 MB lowers resolution for a minute long clip`() {
        val (cap, bitrate) = VideoPresets.resolve(VideoPresets.FIT_16, 60_000)
        assertEquals(720, cap)
        val totalBits = (bitrate + 128_000) * 60.0
        assertTrue("expected output near 16 MB, was ${totalBits / 8} bytes", totalBits / 8 <= 16L * 1024 * 1024)
        assertTrue(totalBits / 8 > 14L * 1024 * 1024)
    }

    @Test fun `fit under 50 MB keeps 1080p for a minute and drops for a long clip`() {
        assertEquals(1080, VideoPresets.resolve(VideoPresets.FIT_50, 60_000).first)
        val (cap, _) = VideoPresets.resolve(VideoPresets.FIT_50, 30 * 60_000L)
        assertTrue(cap <= 480)
    }

    @Test fun `estimated saving never goes negative`() {
        assertEquals(0L, VideoPresets.estimateSaved(1_000L, 60_000, VideoPresets.BALANCED))
        val saved = VideoPresets.estimateSaved(40L * 1024 * 1024, 60_000, VideoPresets.BALANCED)
        assertTrue(saved > 5L * 1024 * 1024)
    }
}
