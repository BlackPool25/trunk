package dev.shreyas.storageauditor.ui.format

import java.util.Locale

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
        return String.format(Locale.US, "%.1f %s", value, UNITS[unit])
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
        String.format(Locale.US, "%.1f s", durationMs / 1000.0)
}
