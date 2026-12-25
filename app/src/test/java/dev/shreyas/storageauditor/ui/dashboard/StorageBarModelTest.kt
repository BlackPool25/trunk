package dev.shreyas.storageauditor.ui.dashboard

import dev.shreyas.storageauditor.model.Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageBarModelTest {
    @Test fun `pre scan returns used and free only`() {
        val segments = StorageBarModel.build(emptyList(), 0, 1000, 400, hasScan = false)
        assertEquals(2, segments.size)
        assertEquals(BarSegmentKind.EVERYTHING_ELSE, segments[0].kind)
        assertEquals(600L, segments[0].value)
        assertEquals(BarSegmentKind.FREE, segments[1].kind)
        assertEquals(400L, segments[1].value)
    }

    @Test fun `scanned returns categories everything else and free`() {
        val segments = StorageBarModel.build(
            listOf(Category.IMAGE to 100, Category.VIDEO to 50, Category.AUDIO to 50),
            totalAlloc = 200,
            storageTotal = 1000,
            storageFree = 300,
            hasScan = true,
        )
        assertEquals(5, segments.size)
        assertEquals(listOf(Category.IMAGE, Category.VIDEO, Category.AUDIO), segments.filter { it.kind == BarSegmentKind.CATEGORY }.map { it.category })
        assertEquals(BarSegmentKind.EVERYTHING_ELSE, segments[3].kind)
        assertEquals(500L, segments[3].value)
        assertEquals(BarSegmentKind.FREE, segments[4].kind)
        assertEquals(300L, segments[4].value)
        assertEquals(1000L, segments.sumOf { it.value })
    }

    @Test fun `tiny categories fold into other`() {
        val segments = StorageBarModel.build(
            listOf(Category.IMAGE to 1000, Category.APK to 5, Category.AUDIO to 3),
            totalAlloc = 1008,
            storageTotal = 2000,
            storageFree = 500,
            hasScan = true,
        )
        val categories = segments.filter { it.kind == BarSegmentKind.CATEGORY }
        assertEquals(2, categories.size)
        val other = categories.first { it.category == Category.OTHER }
        assertEquals(8L, other.value)
        assertEquals(492L, segments.first { it.kind == BarSegmentKind.EVERYTHING_ELSE }.value)
        assertEquals(2000L, segments.sumOf { it.value })
    }

    @Test fun `zero total returns empty`() {
        assertTrue(StorageBarModel.build(emptyList(), 0, 0, 0, hasScan = false).isEmpty())
    }
}
