package dev.shreyas.storageauditor.ui.treemap

import kotlin.math.min

/** One laid-out tile in relative 0..1 coordinates. */
data class TreemapTile(val index: Int, val left: Float, val top: Float, val right: Float, val bottom: Float)

/**
 * Squarified treemap layout (Bruls, Huizing & van Wijk). Weights keep their original indices;
 * zero-weight entries get no tile. Coordinates are normalized to the unit square so the UI only
 * has to multiply by its pixel size.
 */
object Squarify {
    fun layout(weights: List<Long>): List<TreemapTile> {
        val ids = weights.indices.filter { weights[it] > 0 }
        if (ids.isEmpty()) return emptyList()
        val total = ids.sumOf { weights[it] }.toDouble()
        val items = ids.sortedByDescending { weights[it] }.map { it to weights[it] / total }

        val tiles = ArrayList<TreemapTile>(items.size)
        var x = 0.0
        var y = 0.0
        var w = 1.0
        var h = 1.0
        var cursor = 0

        while (cursor < items.size) {
            val side = min(w, h)
            val row = ArrayList<Pair<Int, Double>>()
            var rowSum = 0.0
            var worst = Double.MAX_VALUE
            while (cursor < items.size) {
                val candidate = items[cursor]
                val nextSum = rowSum + candidate.second
                val nextWorst = if (row.isEmpty()) {
                    worstOf(listOf(candidate.second), side)
                } else {
                    worstOf(row.map { it.second } + candidate.second, side)
                }
                if (row.isEmpty() || nextWorst <= worst) {
                    row.add(candidate)
                    rowSum = nextSum
                    worst = nextWorst
                    cursor++
                } else {
                    break
                }
            }
            if (w >= h) {
                val columnWidth = if (h > 0) rowSum / h else 0.0
                var cy = y
                for ((index, area) in row) {
                    val itemHeight = if (rowSum > 0) area / rowSum * h else 0.0
                    tiles.add(TreemapTile(index, x.toFloat(), cy.toFloat(), (x + columnWidth).toFloat(), (cy + itemHeight).toFloat()))
                    cy += itemHeight
                }
                x += columnWidth
                w = (w - columnWidth).coerceAtLeast(0.0)
            } else {
                val rowHeight = if (w > 0) rowSum / w else 0.0
                var cx = x
                for ((index, area) in row) {
                    val itemWidth = if (rowSum > 0) area / rowSum * w else 0.0
                    tiles.add(TreemapTile(index, cx.toFloat(), y.toFloat(), (cx + itemWidth).toFloat(), (y + rowHeight).toFloat()))
                    cx += itemWidth
                }
                y += rowHeight
                h = (h - rowHeight).coerceAtLeast(0.0)
            }
        }
        return tiles
    }

    private fun worstOf(areas: List<Double>, side: Double): Double {
        val sum = areas.sum()
        if (sum <= 0.0 || side <= 0.0) return Double.MAX_VALUE
        val max = areas.max()
        val min = areas.min()
        val sideSq = side * side
        val sumSq = sum * sum
        return maxOf(sideSq * max / sumSq, sumSq / (sideSq * min))
    }
}
