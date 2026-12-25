package dev.shreyas.storageauditor.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanDao {
    @Insert
    suspend fun insert(scan: ScanEntity): Long

    @Query(
        "UPDATE scans SET finished_at = :finishedAt, files = :files, dirs = :dirs, bytes = :bytes, " +
            "free_bytes = :freeBytes, total_bytes = :totalBytes, workers = :workers, " +
            "duration_ms = :durationMs, complete = :complete WHERE id = :id",
    )
    suspend fun finish(
        id: Long,
        finishedAt: Long,
        files: Int,
        dirs: Int,
        bytes: Long,
        freeBytes: Long,
        totalBytes: Long,
        workers: Int,
        durationMs: Long,
        complete: Boolean,
    )

    @Query("SELECT * FROM scans ORDER BY id DESC LIMIT 1")
    fun observeLatest(): Flow<ScanEntity?>

    @Query("SELECT * FROM scans ORDER BY id DESC LIMIT 1")
    suspend fun latest(): ScanEntity?

    @Query("SELECT * FROM scans WHERE complete = 1 ORDER BY id DESC LIMIT 10")
    fun observeRecentComplete(): Flow<List<ScanEntity>>
}
