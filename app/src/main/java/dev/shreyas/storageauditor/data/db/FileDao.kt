package dev.shreyas.storageauditor.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.sqlite.db.SupportSQLiteQuery
import dev.shreyas.storageauditor.model.Category
import dev.shreyas.storageauditor.model.ProtectedKind
import dev.shreyas.storageauditor.model.Source
import dev.shreyas.storageauditor.model.SubSource
import kotlinx.coroutines.flow.Flow

@Dao
interface FileDao {
    @Query(
        "SELECT id, name, size, alloc, mtime, ctime, inode, category, source, sub_source, compressible, " +
            "protected_kind, month FROM files WHERE folder_id = :folderId",
    )
    suspend fun existingInFolder(folderId: Long): List<ExistingFileRow>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(files: List<FileEntity>): List<Long>

    @Query(
        "UPDATE files SET name = :name, path = :path, size = :size, alloc = :alloc, mtime = :mtime, " +
            "ctime = :ctime, inode = :inode, category = :category, ext = :ext, source = :source, " +
            "sub_source = :subSource, compressible = :compressible, protected_kind = :protectedKind, " +
            "month = :month WHERE id = :id",
    )
    suspend fun updateFile(
        id: Long,
        name: String,
        path: String,
        size: Long,
        alloc: Long,
        mtime: Long,
        ctime: Long,
        inode: Long,
        category: Category,
        ext: String,
        source: Source,
        subSource: SubSource,
        compressible: Boolean,
        protectedKind: ProtectedKind,
        month: Int,
    ): Int

    @Query("DELETE FROM files WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("SELECT COALESCE(SUM(alloc), 0) FROM files")
    fun observeTotalAlloc(): Flow<Long>

    @Query("SELECT category, SUM(alloc) AS alloc, COUNT(*) AS count FROM files GROUP BY category")
    fun observeByCategory(): Flow<List<CategoryAggregate>>

    @Query("SELECT folder_id, COUNT(*) AS file_count, COALESCE(SUM(alloc), 0) AS own_alloc FROM files GROUP BY folder_id")
    suspend fun directTotalsByFolder(): List<FolderDirectTotal>

    @Query("SELECT COALESCE(SUM(alloc), 0) FROM files")
    suspend fun totalAlloc(): Long

    @Query("SELECT COUNT(*) FROM files")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM files WHERE folder_id = :folderId")
    suspend fun countInFolder(folderId: Long): Int

    @Query(
        "SELECT id, name, path, size, alloc, mtime, category FROM files " +
            "WHERE (:category IS NULL OR category = :category) " +
            "AND (:query = '' OR name LIKE '%' || :query || '%' OR path LIKE '%' || :query || '%') " +
            "ORDER BY alloc DESC, id ASC LIMIT :limit OFFSET :offset",
    )
    suspend fun browse(category: Category?, query: String, limit: Int, offset: Int): List<BrowseFileRow>

    @Query(
        "SELECT COUNT(*) AS count, COALESCE(SUM(alloc), 0) AS total_alloc, COALESCE(MAX(alloc), 0) AS largest, " +
            "COALESCE(MIN(mtime), 0) AS oldest, COALESCE(MAX(mtime), 0) AS newest FROM files " +
            "WHERE (:category IS NULL OR category = :category) " +
            "AND (:query = '' OR name LIKE '%' || :query || '%' OR path LIKE '%' || :query || '%')",
    )
    suspend fun browseStats(category: Category?, query: String): BrowseStatsRow

    @Query(
        "SELECT id, name, path, size, alloc, mtime, category FROM files " +
            "WHERE folder_id = :folderId ORDER BY alloc DESC, id ASC LIMIT :limit OFFSET :offset",
    )
    suspend fun browseInFolder(folderId: Long, limit: Int, offset: Int): List<BrowseFileRow>

    @RawQuery
    suspend fun browseRaw(query: SupportSQLiteQuery): List<BrowseFileRow>

}