package dev.shreyas.storageauditor.clean

import kotlin.math.abs
import kotlin.math.max

/**
 * A picture fingerprint used to group burst and lookalike photos. [dhash] captures gradient
 * direction, [phash] captures low-frequency structure (DCT). Combining both reduces false
 * matches that a single hash would make.
 */
data class PhotoPoint(
    val id: Long,
    val mtime: Long,
    val dhash: Long,
    val phash: Long = 0L,
    val width: Int,
    val height: Int,
)

/**
 * Pure clustering helpers (kept free of Android classes so they can be unit tested).
 * Photos are compared with frames taken shortly before them: a similar aspect ratio, a close
 * dHash AND a close pHash. Bursts and retakes within [WINDOW_MS] group together.
 */
object Similarity {
    const val WINDOW_MS = 24L * 60 * 60 * 1000
    private const val MAX_NEIGHBORS = 40
    const val MAX_DHASH = 10
    const val MAX_PHASH = 12
    private const val MAX_DHASH_LOOSE = 5
    private const val MAX_PHASH_LOOSE = 18

    fun hamming(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)

    /** Difference hash from a 9x8 grayscale grid (row-major); bit set when left >= right. */
    fun dHash(gray9x8: IntArray): Long {
        require(gray9x8.size >= 72) { "dHash needs 72 luminance values" }
        var hash = 0L
        var bit = 0
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                val left = gray9x8[y * 9 + x]
                val right = gray9x8[y * 9 + x + 1]
                if (left >= right) hash = hash or (1L shl bit)
                bit++
            }
        }
        return hash
    }

    /** True when two photos look like frames of the same moment. */
    fun isLookalike(a: PhotoPoint, b: PhotoPoint): Boolean {
        val dh = hamming(a.dhash, b.dhash)
        val ph = hamming(a.phash, b.phash)
        return (dh <= MAX_DHASH && ph <= MAX_PHASH) || (dh <= MAX_DHASH_LOOSE && ph <= MAX_PHASH_LOOSE)
    }

    private fun aspectClose(a: PhotoPoint, b: PhotoPoint): Boolean {
        if (a.width <= 0 || a.height <= 0 || b.width <= 0 || b.height <= 0) return true
        val ratioA = a.width.toDouble() / a.height
        val ratioB = b.width.toDouble() / b.height
        return abs(ratioA - ratioB) <= 0.12 * max(ratioA, ratioB)
    }

    /**
     * Returns clusters (lists of indices into [points]) of two or more lookalike photos.
     * Each cluster is sorted oldest first.
     */
    fun cluster(
        points: List<PhotoPoint>,
        windowMs: Long = WINDOW_MS,
        maxNeighbors: Int = MAX_NEIGHBORS,
    ): List<List<Int>> {
        if (points.size < 2) return emptyList()
        val order = points.indices.sortedWith(compareBy({ points[it].mtime }, { points[it].id }))
        val parent = IntArray(points.size) { it }

        fun find(x: Int): Int {
            var current = x
            while (parent[current] != current) {
                parent[current] = parent[parent[current]]
                current = parent[current]
            }
            return current
        }

        fun union(a: Int, b: Int) {
            val ra = find(a)
            val rb = find(b)
            if (ra != rb) parent[rb] = ra
        }

        for (pos in order.indices) {
            val i = order[pos]
            val pi = points[i]
            var back = pos - 1
            var checked = 0
            while (back >= 0 && checked < maxNeighbors) {
                val j = order[back]
                val pj = points[j]
                if (pi.mtime - pj.mtime > windowMs) break
                if (aspectClose(pi, pj) && isLookalike(pi, pj)) union(i, j)
                back--
                checked++
            }
        }

        val groups = HashMap<Int, MutableList<Int>>()
        for (index in points.indices) {
            groups.getOrPut(find(index)) { ArrayList() }.add(index)
        }
        return groups.values
            .filter { it.size >= 2 }
            .map { group -> group.sortedWith(compareBy({ points[it].mtime }, { points[it].id })) }
    }
}
