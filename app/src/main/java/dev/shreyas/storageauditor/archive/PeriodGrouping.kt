package dev.shreyas.storageauditor.archive

import dev.shreyas.storageauditor.data.db.MonthAggregate
import dev.shreyas.storageauditor.model.PeriodGranularity

data class PeriodGroup(val bucket: PeriodBucket, val fileCount: Int, val bytes: Long)

/** Folds YYYYMM month buckets into Year / Quarter / Month archive groups, newest first. */
object PeriodGrouping {
    fun group(rows: List<MonthAggregate>, granularity: PeriodGranularity): List<PeriodGroup> {
        val merged = LinkedHashMap<String, PeriodGroup>()
        for (row in rows) {
            if (row.month <= 0 || row.count <= 0) continue
            val bucket = Periods.bucketFor(row.month, granularity)
            val existing = merged[bucket.key]
            merged[bucket.key] = if (existing == null) {
                PeriodGroup(bucket, row.count, row.totalAlloc)
            } else {
                existing.copy(fileCount = existing.fileCount + row.count, bytes = existing.bytes + row.totalAlloc)
            }
        }
        return merged.values.sortedByDescending { it.bucket.startMs }
    }
}
