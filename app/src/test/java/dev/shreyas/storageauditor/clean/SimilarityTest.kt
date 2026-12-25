package dev.shreyas.storageauditor.clean

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimilarityTest {
    private val day = 24L * 60 * 60 * 1000
    private val dHashA = 0x00FF00FF00FF00FFL
    private val pHashA = 0x0F0F0F0F0F0F0F0FL

    @Test fun `hamming counts differing bits`() {
        assertEquals(0, Similarity.hamming(0b1010L, 0b1010L))
        assertEquals(1, Similarity.hamming(0b1010L, 0b1000L))
        assertEquals(64, Similarity.hamming(0L, -1L))
    }

    @Test fun `dHash sets bits where left is brighter`() {
        val ascending = IntArray(72) { index -> index % 9 }
        assertEquals(0L, Similarity.dHash(ascending))
        val descending = IntArray(72) { index -> 8 - (index % 9) }
        assertEquals(-1L, Similarity.dHash(descending))
    }

    @Test fun `nearby lookalike photos cluster together`() {
        val points = listOf(
            PhotoPoint(1, 1000L, dHashA, pHashA, 4000, 3000),
            PhotoPoint(2, 2000L, dHashA xor 0b111L, pHashA xor 0b111L, 4000, 3000),
            PhotoPoint(3, 3000L, 0L, -1L, 4000, 3000),
            PhotoPoint(4, 10 * day, dHashA, pHashA, 4000, 3000),
        )
        val clusters = Similarity.cluster(points)
        assertEquals(1, clusters.size)
        assertEquals(listOf(0, 1), clusters.first())
    }

    @Test fun `different pHash structure does not cluster even with same dHash`() {
        val a = PhotoPoint(1, 1000L, dHashA, pHashA, 4000, 3000)
        val b = PhotoPoint(2, 2000L, dHashA, pHashA xor 0x00000000000FFFFFL, 4000, 3000)
        assertFalse(Similarity.isLookalike(a, b))
        assertTrue(Similarity.cluster(listOf(a, b)).isEmpty())
    }

    @Test fun `different aspect or distant time does not cluster`() {
        val points = listOf(
            PhotoPoint(1, 1000L, dHashA, pHashA, 4000, 3000),
            PhotoPoint(2, 5000L, dHashA, pHashA, 1000, 3000),
            PhotoPoint(3, 9000L, dHashA xor -1L, pHashA, 4000, 3000),
            PhotoPoint(4, 3 * day, dHashA, pHashA, 4000, 3000),
        )
        assertTrue(Similarity.cluster(points).isEmpty())
    }

    @Test fun `multi photo burst links transitively`() {
        val points = (0 until 5).map { PhotoPoint(it.toLong(), it * 1000L, 1L shl it, 1L shl it, 3000, 4000) }
        val clusters = Similarity.cluster(points)
        assertEquals(1, clusters.size)
        assertEquals(5, clusters.first().size)
    }
}
