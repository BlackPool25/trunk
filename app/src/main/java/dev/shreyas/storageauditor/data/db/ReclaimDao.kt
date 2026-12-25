package dev.shreyas.storageauditor.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReclaimDao {
    @Insert
    suspend fun insert(reclaim: ReclaimEntity): Long

    @Query("SELECT COALESCE(SUM(bytes), 0) FROM reclaims")
    fun observeTotalFreed(): Flow<Long>

    @Query("SELECT * FROM reclaims ORDER BY ts DESC")
    fun observeAll(): Flow<List<ReclaimEntity>>
}
