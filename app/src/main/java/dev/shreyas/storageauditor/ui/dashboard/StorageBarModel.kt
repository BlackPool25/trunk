package dev.shreyas.storageauditor.ui.dashboard

import dev.shreyas.storageauditor.model.Category

enum class BarSegmentKind { CATEGORY, EVERYTHING_ELSE, FREE }

data class BarSegment(val kind: BarSegmentKind, val category: Category?, val value: Long)

/**
 * Builds the storage bar segments. Categories below [minShare] of the scanned files are folded into
 * OTHER so the bar never shows unreadable slivers. Pre-scan shows Used / Free only.
 */
object StorageBarModel {
    fun build(
        categories: List<Pair<Category, Long>>,
        totalAlloc: Long,
        storageTotal: Long,
        storageFree: Long,
        hasScan: Boolean,
        minShare: Float = 0.015f,
    ): List<BarSegment> {
        if (storageTotal <= 0L) return emptyList()
        val free = storageFree.coerceIn(0L, storageTotal)
        val used = storageTotal - free
        if (!hasScan) {
            return buildList {
                if (used > 0) add(BarSegment(BarSegmentKind.EVERYTHING_ELSE, null, used))
                if (free > 0) add(BarSegment(BarSegmentKind.FREE, null, free))
            }
        }
        val positive = categories.filter { it.second > 0 }
        val categorySum = positive.sumOf { it.second }
        val threshold = (categorySum * minShare).toLong().coerceAtLeast(1L)
        val merged = LinkedHashMap<Category, Long>()
        var tiny = 0L
        for ((category, alloc) in positive.sortedByDescending { it.second }) {
            if (alloc < threshold && category != Category.OTHER) {
                tiny += alloc
            } else {
                merged[category] = (merged[category] ?: 0L) + alloc
            }
        }
        if (tiny > 0L) merged[Category.OTHER] = (merged[Category.OTHER] ?: 0L) + tiny
        val everythingElse = (used - totalAlloc).coerceAtLeast(0L)
        return buildList {
            merged.entries.sortedByDescending { it.value }.forEach { (category, alloc) ->
                add(BarSegment(BarSegmentKind.CATEGORY, category, alloc))
            }
            if (everythingElse > 0L) add(BarSegment(BarSegmentKind.EVERYTHING_ELSE, null, everythingElse))
            if (free > 0L) add(BarSegment(BarSegmentKind.FREE, null, free))
        }
    }
}
