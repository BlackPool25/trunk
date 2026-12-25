package dev.shreyas.storageauditor.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface JobDao {
    @Insert
    suspend fun insertJob(job: JobEntity): Long

    @Update
    suspend fun updateJob(job: JobEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<JobItemEntity>)

    @Update
    suspend fun updateItem(item: JobItemEntity)

    @Query("SELECT * FROM jobs WHERE id = :id")
    suspend fun findJob(id: Long): JobEntity?

    @Query("SELECT * FROM jobs WHERE id = :id")
    fun observeJob(id: Long): Flow<JobEntity?>

    @Query("SELECT * FROM jobs ORDER BY created_at DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<JobEntity>>

    @Query("SELECT * FROM jobs ORDER BY created_at DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<JobEntity>

    @Query("SELECT * FROM job_items WHERE job_id = :jobId ORDER BY id ASC")
    suspend fun items(jobId: Long): List<JobItemEntity>

    @Query("SELECT * FROM job_items WHERE job_id = :jobId ORDER BY id ASC")
    fun observeItems(jobId: Long): Flow<List<JobItemEntity>>

    @Query("UPDATE jobs SET state = 'FAILED', finished_at = :now, note = 'Interrupted when Trunk closed' WHERE state IN ('PLANNED', 'RUNNING', 'PAUSED')")
    suspend fun failStale(now: Long)

    @Query("SELECT COALESCE(SUM(bytes_before - bytes_after), 0) FROM jobs WHERE state = 'DONE'")
    fun observeTotalSaved(): Flow<Long>
}
