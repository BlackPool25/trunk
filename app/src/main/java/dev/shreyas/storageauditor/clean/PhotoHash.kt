package dev.shreyas.storageauditor.clean

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

/**
 * Perceptual fingerprints computed from a small grayscale copy of a photo:
 * - dHash: gradient direction between neighbouring cells (fast, robust to brightness shifts)
 * - pHash: low-frequency DCT coefficients compared to their median (robust to recompression/resize)
 * Pure Kotlin so both hashes can be unit tested on the JVM.
 */
object PhotoHash {
    const val LUMA_SIZE = 32
    private const val DCT_SIZE = 8

    // cos((2n + 1) * k * pi / (2 * N)) for N = 32
    private val COS: Array<DoubleArray> = Array(LUMA_SIZE) { n ->
        DoubleArray(LUMA_SIZE) { k -> cos(PI * (2 * n + 1) * k / (2.0 * LUMA_SIZE)) }
    }

    /** Difference hash from a 9x8 grayscale grid (row-major); bit set when left >= right. */
    fun dHash(grid9x8: IntArray): Long {
        require(grid9x8.size >= 72) { "dHash needs 72 luminance values" }
        var hash = 0L
        var bit = 0
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                val left = grid9x8[y * 9 + x]
                val right = grid9x8[y * 9 + x + 1]
                if (left >= right) hash = hash or (1L shl bit)
                bit++
            }
        }
        return hash
    }

    fun dHashFromGray(gray: IntArray, w: Int, h: Int): Long {
        val grid = IntArray(9 * 8)
        for (gy in 0 until 8) {
            val y0 = gy * h / 8
            val y1 = max(y0 + 1, (gy + 1) * h / 8)
            for (gx in 0 until 9) {
                val x0 = gx * w / 9
                val x1 = max(x0 + 1, (gx + 1) * w / 9)
                var sum = 0L
                var count = 0
                for (y in y0 until min(y1, h)) {
                    val row = y * w
                    for (x in x0 until min(x1, w)) {
                        sum += gray[row + x]
                        count++
                    }
                }
                grid[gy * 9 + gx] = if (count > 0) (sum / count).toInt() else 0
            }
        }
        return dHash(grid)
    }

    /** Area-averaged 32x32 luminance grid (0..255) from a grayscale image. */
    fun luma32(gray: IntArray, w: Int, h: Int): DoubleArray {
        val out = DoubleArray(LUMA_SIZE * LUMA_SIZE)
        for (gy in 0 until LUMA_SIZE) {
            val y0 = gy * h / LUMA_SIZE
            val y1 = max(y0 + 1, (gy + 1) * h / LUMA_SIZE)
            for (gx in 0 until LUMA_SIZE) {
                val x0 = gx * w / LUMA_SIZE
                val x1 = max(x0 + 1, (gx + 1) * w / LUMA_SIZE)
                var sum = 0.0
                var count = 0
                for (y in y0 until min(y1, h)) {
                    val row = y * w
                    for (x in x0 until min(x1, w)) {
                        sum += gray[row + x]
                        count++
                    }
                }
                out[gy * LUMA_SIZE + gx] = if (count > 0) sum / count else 0.0
            }
        }
        return out
    }

    /**
     * Perceptual hash: 2D DCT-II of the 32x32 luma grid, top-left 8x8 low-frequency block,
     * median of the 63 non-DC coefficients. Bit i is set when coefficient i is above the median.
     */
    fun pHashFromLuma(luma: DoubleArray): Long {
        require(luma.size >= LUMA_SIZE * LUMA_SIZE) { "pHash needs a 32x32 luma grid" }
        val dct = DoubleArray(DCT_SIZE * DCT_SIZE)
        for (v in 0 until DCT_SIZE) {
            for (u in 0 until DCT_SIZE) {
                var sum = 0.0
                for (y in 0 until LUMA_SIZE) {
                    val cy = COS[y][v]
                    val row = y * LUMA_SIZE
                    var inner = 0.0
                    for (x in 0 until LUMA_SIZE) inner += luma[row + x] * COS[x][u]
                    sum += inner * cy
                }
                dct[v * DCT_SIZE + u] = sum
            }
        }
        val maxAbs = dct.maxOf { abs(it) }
        // Coefficients that are zero up to floating-point noise (common for symmetric patterns)
        // must not flip bits, so comparisons use a tiny tolerance relative to the strongest term.
        val epsilon = maxAbs * 1e-6
        val sorted = dct.copyOfRange(1, dct.size).sorted()
        val median = sorted[sorted.size / 2]
        var hash = 0L
        for (i in 1 until dct.size) {
            if (dct[i] > median + epsilon) hash = hash or (1L shl i)
        }
        return hash
    }

    /** Hamming distance between two hashes (0..64); bit 0 of pHash is always 0. */
    fun distance(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)
}
