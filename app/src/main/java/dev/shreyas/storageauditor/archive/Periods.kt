package dev.shreyas.storageauditor.archive

import dev.shreyas.storageauditor.model.PeriodGranularity
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

data class PeriodBucket(
    val key: String,
    val label: String,
    val zipBaseName: String,
    val startMs: Long,
    val endMs: Long,
)

/** Turns YYYYMM month buckets (stored on every file) into calendar ranges for period archives. */
object Periods {
    /** Month numbers in a YYYYMM bucket, e.g. 202611 → (2026, 11). */
    fun yearOf(ym: Int): Int = ym / 100
    fun monthOf(ym: Int): Int = ym % 100

    fun bucketFor(ym: Int, granularity: PeriodGranularity, zone: ZoneId = ZoneId.systemDefault()): PeriodBucket {
        val year = yearOf(ym)
        val month = monthOf(ym).coerceIn(1, 12)
        return when (granularity) {
            PeriodGranularity.YEAR, PeriodGranularity.CUSTOM -> {
                val start = at(year, 1, zone)
                val end = at(year + 1, 1, zone)
                PeriodBucket("Y$year", "$year", "Trunk-$year", start, end)
            }
            PeriodGranularity.QUARTER -> {
                val quarter = (month - 1) / 3 + 1
                val startMonth = (quarter - 1) * 3 + 1
                val start = at(year, startMonth, zone)
                val end = at(year, startMonth + 3, zone)
                PeriodBucket("Q$year-$quarter", "Q$quarter $year", "Trunk-$year-Q$quarter", start, end)
            }
            PeriodGranularity.MONTH -> {
                val start = at(year, month, zone)
                val end = at(year, month + 1, zone)
                val label = String.format(Locale.getDefault(), "%s %d", MONTH_NAMES[month - 1], year)
                val key = String.format(Locale.US, "%04d-%02d", year, month)
                PeriodBucket(key, label, "Trunk-$key", start, end)
            }
        }
    }

    private val MONTH_NAMES = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
    )

    /** First instant of the given month; months past 12 roll into the next year. */
    fun at(year: Int, month: Int, zone: ZoneId = ZoneId.systemDefault()): Long {
        val rolledYear = year + Math.floorDiv(month - 1, 12)
        val rolledMonth = Math.floorMod(month - 1, 12) + 1
        return ZonedDateTime.of(rolledYear, rolledMonth, 1, 0, 0, 0, 0, zone).toInstant().toEpochMilli()
    }

    fun label(ym: Int): String {
        val year = yearOf(ym)
        val month = monthOf(ym)
        if (month !in 1..12) return year.toString()
        return "${MONTH_NAMES[month - 1]} $year"
    }
}
