package dev.shreyas.storageauditor.clean

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SimilarityTest {
    private val day = 24L * 60 * 60 * 1000

    @Test fun `hamming counts differing bits`() {
        assertEquals(0, Similarity.hamming(0b1010L, 0b1010L))
        assertEquals(1, Similarity.hamming(0b1010L, 0b1000L))
        assertEquals(64, Similarity.hamming(0L, -1L))
    }

    @Test fun `dHash sets bits where left is brighter`() {
        val grid = IntArray(72) { index ->
            val x = index % 9
            x
        }
        // Every left value is smaller than its right neighbour → no bits set.
        assertEquals(0L, Similarity.dHash(grid))
        val reversed = IntArray(72) { index -> 8 - (index % 9) }
        assertEquals(-1L, Similarity.dHash(reversed))
    }

    @Test fun `nearby lookalike photos cluster together`() {
        val points = listOf(
            PhotoPoint(1, 1000L, 0x0F0F0F0F0F0F0F0FL, 4000, 3000),
            PhotoPoint(2, 2000L, 0x0F0F0F0F0F0F0F0EL, 4000, 3000),
            PhotoPoint(3, 3000L, 0x0000000000000000L, 4000, 3000),
            PhotoPoint(4, 10 * day, 0x0F0F0F0F0F0F0F0FL, 4000, 3000),
        )
        val clusters = Similarity.cluster(points)
        assertEquals(1, clusters.size)
        assertEquals(listOf(0, 1), clusters.first())
    }

    @Test fun `different aspect or distant time does not cluster`() {
        val points = listOf(
            PhotoPoint(1, 1000L, 0L, 4000, 3000),
            PhotoPoint(2, 5000L, 0L, 1000, 3000),
            PhotoPoint(3, 9000L, -1L, 4000, 3000),
            PhotoPoint(4, 3 * day, 0L, 4000, 3000),
        )
        assertTrue(Similarity.cluster(points).isEmpty())
    }

    @Test fun `multi photo burst links transitively`() {
        val points = (0 until 5).map { PhotoPoint(it.toLong(), it * 1000L, (1L shl it), 3000, 4000) }
        val clusters = Similarity.cluster(points, maxHamming = 3)
        assertEquals(1, clusters.size)
        assertEquals(5, clusters.first().size)
    }
}
