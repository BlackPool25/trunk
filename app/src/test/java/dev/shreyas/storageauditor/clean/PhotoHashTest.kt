package dev.shreyas.storageauditor.clean

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoHashTest {
    private fun verticalSplit(w: Int, h: Int): IntArray =
        IntArray(w * h) { i -> if ((i % w) < w / 2) 20 else 235 }

    private fun horizontalStripes(w: Int, h: Int): IntArray =
        IntArray(w * h) { i -> if (((i / w) / 4) % 2 == 0) 30 else 220 }

    @Test fun `pHash ignores a uniform brightness and contrast change`() {
        val w = 32
        val h = 32
        val base = PhotoHash.luma32(verticalSplit(w, h), w, h)
        val hash = PhotoHash.pHashFromLuma(base)
        val scaled = DoubleArray(base.size) { base[it] * 0.6 + 25.0 }
        assertEquals(hash, PhotoHash.pHashFromLuma(scaled))
    }

    @Test fun `pHashes of different structures differ`() {
        val a = PhotoHash.pHashFromLuma(PhotoHash.luma32(verticalSplit(64, 64), 64, 64))
        val stripes = PhotoHash.pHashFromLuma(PhotoHash.luma32(horizontalStripes(64, 64), 64, 64))
        assertTrue(PhotoHash.distance(a, stripes) > 0)
        val blocksPixels = IntArray(64 * 64) { i ->
            val x = i % 64
            val y = i / 64
            if (((x / 12) + (y / 12)) % 2 == 0) 30 else 220
        }
        val blocks = PhotoHash.pHashFromLuma(PhotoHash.luma32(blocksPixels, 64, 64))
        assertTrue("blocks should differ strongly", PhotoHash.distance(a, blocks) > 10)
        val flipped = IntArray(64 * 64) { i -> verticalSplit(64, 64)[i / 64 * 64 + (63 - i % 64)] }
        val c = PhotoHash.pHashFromLuma(PhotoHash.luma32(flipped, 64, 64))
        assertTrue(PhotoHash.distance(a, c) > 0)
    }

    @Test fun `dHash from gray follows the gradient of a ramp`() {
        val w = 90
        val h = 80
        val ramp = IntArray(w * h) { i -> (i % w) * 2 }
        val reverse = IntArray(w * h) { i -> 180 - (i % w) * 2 }
        val a = PhotoHash.dHashFromGray(ramp, w, h)
        val b = PhotoHash.dHashFromGray(reverse, w, h)
        assertEquals(0L, a)
        assertEquals(-1L, b)
        assertTrue(PhotoHash.distance(a, b) == 64)
    }

    @Test fun `luma grid averages cells`() {
        val w = 64
        val h = 64
        val half = IntArray(w * h) { i -> if ((i % w) < 33) 0 else 200 }
        val grid = PhotoHash.luma32(half, w, h)
        assertEquals(0.0, grid[0], 0.001)
        assertEquals(200.0, grid[31], 0.001)
        assertEquals(100.0, grid[16], 0.001)
    }
}
