package dev.shreyas.storageauditor.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ArchiveDao {
    @Insert
    suspend fun insert(archive: ArchiveEntity): Long

    @Query("SELECT * FROM archives ORDER BY created_at DESC")
    fun observeAll(): Flow<List<ArchiveEntity>>
}
