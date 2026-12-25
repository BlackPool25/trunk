package dev.shreyas.storageauditor.ui.treemap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SquarifyTest {
    @Test fun `empty and zero weights produce no tiles`() {
        assertTrue(Squarify.layout(emptyList()).isEmpty())
        assertTrue(Squarify.layout(listOf(0L, 0L)).isEmpty())
    }

    @Test fun `tiles cover the unit square without leaving gaps`() {
        val weights = listOf(50L, 30L, 12L, 5L, 2L, 1L)
        val tiles = Squarify.layout(weights)
        assertEquals(weights.size, tiles.size)
        val area = tiles.sumOf { (it.right - it.left).toDouble() * (it.bottom - it.top).toDouble() }
        assertEquals(1.0, area, 1e-4)
        tiles.forEach { tile ->
            assertTrue(tile.left >= -1e-4f && tile.top >= -1e-4f)
            assertTrue(tile.right <= 1f + 1e-4f && tile.bottom <= 1f + 1e-4f)
            assertTrue(tile.right > tile.left && tile.bottom > tile.top)
        }
    }

    @Test fun `original indices survive sorting`() {
        val weights = listOf(1L, 9L, 4L)
        val tiles = Squarify.layout(weights).sortedBy { it.index }
        assertEquals(listOf(0, 1, 2), tiles.map { it.index })
        val areas = tiles.map { (it.right - it.left) * (it.bottom - it.top) }
        assertEquals(1f / 14f, areas[0], 1e-3f)
        assertEquals(9f / 14f, areas[1], 1e-3f)
        assertEquals(4f / 14f, areas[2], 1e-3f)
    }

    @Test fun `tiles do not overlap`() {
        val weights = listOf(40L, 25L, 20L, 10L, 5L)
        val tiles = Squarify.layout(weights)
        for (i in tiles.indices) {
            for (j in i + 1 until tiles.size) {
                val a = tiles[i]
                val b = tiles[j]
                val overlapW = minOf(a.right, b.right) - maxOf(a.left, b.left)
                val overlapH = minOf(a.bottom, b.bottom) - maxOf(a.top, b.top)
                val overlap = if (overlapW > 0 && overlapH > 0) overlapW * overlapH else 0f
                assertTrue("overlap $overlap", abs(overlap) < 1e-5f)
            }
        }
    }
}
