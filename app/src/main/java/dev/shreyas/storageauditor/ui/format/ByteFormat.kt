package dev.shreyas.storageauditor.ui.format

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

object ByteFormat {
    private val UNITS = arrayOf("B", "KB", "MB", "GB", "TB")

    fun format(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 1024.0 && unit < UNITS.lastIndex) {
            value /= 1024.0
            unit++
        }
        return String.format(Locale.getDefault(), "%.1f %s", value, UNITS[unit])
    }
}

object CountFormat {
    fun format(count: Long): String = NumberFormat.getIntegerInstance().format(count)

    fun files(count: Long): String = if (count == 1L) "1 file" else "${format(count)} files"

    fun folders(count: Long): String = if (count == 1L) "1 folder" else "${format(count)} folders"

    fun percent(fraction: Float): String = when {
        fraction <= 0f -> "0%"
        fraction >= 1f -> "100%"
        fraction * 100f < 1f -> "<1%"
        else -> "${(fraction * 100f).roundToInt().coerceAtMost(99)}%"
    }
}

object TimeFormat {
    fun relative(elapsedMs: Long): String = when {
        elapsedMs < 60_000L -> "just now"
        elapsedMs < 3_600_000L -> "${elapsedMs / 60_000L} min ago"
        elapsedMs < 86_400_000L -> "${elapsedMs / 3_600_000L} h ago"
        else -> "${elapsedMs / 86_400_000L} d ago"
    }

    fun duration(durationMs: Long): String =
        String.format(Locale.getDefault(), "%.1f s", durationMs / 1000.0)
}
