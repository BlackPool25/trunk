package dev.shreyas.storageauditor.archive

import dev.shreyas.storageauditor.data.db.MonthAggregate
import dev.shreyas.storageauditor.model.PeriodGranularity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PeriodsTest {
    @Test fun `year bucket labels and zip name`() {
        val bucket = Periods.bucketFor(202611, PeriodGranularity.YEAR)
        assertEquals("Y2026", bucket.key)
        assertEquals("Trunk-2026", bucket.zipBaseName)
        assertTrue(bucket.startMs < bucket.endMs)
    }

    @Test fun `quarter bucket follows calendar quarters`() {
        assertEquals("Q2026-4", Periods.bucketFor(202611, PeriodGranularity.QUARTER).key)
        assertEquals("Q2026-1", Periods.bucketFor(202601, PeriodGranularity.QUARTER).key)
        assertEquals("Trunk-2026-Q2", Periods.bucketFor(202606, PeriodGranularity.QUARTER).zipBaseName)
    }

    @Test fun `month bucket names the month and zip`() {
        val bucket = Periods.bucketFor(202602, PeriodGranularity.MONTH)
        assertEquals("2026-02", bucket.key)
        assertEquals("Trunk-2026-02", bucket.zipBaseName)
        assertEquals("Feb 2026", bucket.label)
    }

    @Test fun `grouping merges months into periods newest first`() {
        val rows = listOf(
            MonthAggregate(202601, 100, 2),
            MonthAggregate(202602, 50, 1),
            MonthAggregate(202610, 300, 3),
            MonthAggregate(202510, 20, 1),
        )
        val years = PeriodGrouping.group(rows, PeriodGranularity.YEAR)
        assertEquals(listOf("Y2026", "Y2025"), years.map { it.bucket.key })
        assertEquals(6, years[0].fileCount)
        assertEquals(450L, years[0].bytes)

        val quarters = PeriodGrouping.group(rows, PeriodGranularity.QUARTER)
        assertEquals(listOf("Q2026-4", "Q2026-1", "Q2025-4"), quarters.map { it.bucket.key })
        assertEquals(150L, quarters[1].bytes)

        val months = PeriodGrouping.group(rows, PeriodGranularity.MONTH)
        assertEquals(4, months.size)
        assertEquals("2026-10", months.first().bucket.key)
    }
}
