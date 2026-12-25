package dev.shreyas.storageauditor.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders WHERE path = :path LIMIT 1")
    suspend fun findByPath(path: String): FolderEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(folder: FolderEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(folders: List<FolderEntity>): List<Long>

    @Query(
        "UPDATE folders SET alloc = :alloc, own_alloc = :ownAlloc, file_count = :fileCount, " +
            "direct_file_count = :directFileCount, child_dir_count = :childDirCount WHERE id = :id",
    )
    suspend fun updateRollup(
        id: Long,
        alloc: Long,
        ownAlloc: Long,
        fileCount: Int,
        directFileCount: Int,
        childDirCount: Int,
    )

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT id, parent_id, own_alloc FROM folders")
    suspend fun rollupRows(): List<FolderRollupRow>

    @Query("SELECT id, name FROM folders WHERE parent_id = :parentId")
    suspend fun childrenOf(parentId: Long): List<FolderRefRow>

    @Query(
        "SELECT id, name, path, alloc, file_count FROM folders " +
            "WHERE parent_id = :parentId ORDER BY alloc DESC, name ASC",
    )
    suspend fun childrenWithStats(parentId: Long): List<FolderChildRow>

    @Query("SELECT id FROM folders WHERE parent_id = :parentId")
    suspend fun childIds(parentId: Long): List<Long>

    @Query("SELECT id, alloc, own_alloc, file_count, direct_file_count, child_dir_count FROM folders")
    suspend fun statsRows(): List<FolderStatsRow>

    @Query("SELECT * FROM folders WHERE parent_id IS NOT NULL ORDER BY alloc DESC, path ASC LIMIT :limit")
    fun observeTopFolders(limit: Int): Flow<List<FolderEntity>>

    @Query("SELECT COALESCE(SUM(alloc), 0) FROM folders WHERE id = :id")
    suspend fun allocOf(id: Long): Long
}
