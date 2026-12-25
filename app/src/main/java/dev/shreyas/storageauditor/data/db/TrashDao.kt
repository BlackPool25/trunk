package dev.shreyas.storageauditor.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TrashDao {
    @Insert
    suspend fun insert(trash: TrashEntity): Long

    @Query("SELECT * FROM trash WHERE restored_at IS NULL ORDER BY deleted_at DESC")
    fun observeActive(): Flow<List<TrashEntity>>

    @Query("SELECT * FROM trash WHERE restored_at IS NULL ORDER BY deleted_at DESC")
    suspend fun active(): List<TrashEntity>

    @Query("SELECT * FROM trash WHERE id = :id")
    suspend fun findById(id: Long): TrashEntity?

    @Query("UPDATE trash SET restored_at = :restoredAt WHERE id = :id")
    suspend fun markRestored(id: Long, restoredAt: Long)

    @Query("DELETE FROM trash WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COALESCE(SUM(size), 0) FROM trash WHERE restored_at IS NULL")
    fun observeTotalBytes(): Flow<Long>

    @Query("SELECT COALESCE(SUM(size), 0) FROM trash WHERE restored_at IS NULL")
    suspend fun totalBytes(): Long

    @Query("SELECT * FROM trash WHERE restored_at IS NULL AND expires_at < :now")
    suspend fun expired(now: Long): List<TrashEntity>
}
