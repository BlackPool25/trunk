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

    @Query("SELECT * FROM archives ORDER BY created_at DESC")
    suspend fun all(): List<ArchiveEntity>

    @Query("SELECT * FROM archives WHERE zip_path = :path LIMIT 1")
    suspend fun findByPath(path: String): ArchiveEntity?

    @Query("DELETE FROM archives WHERE id = :id")
    suspend fun deleteById(id: Long)
}
