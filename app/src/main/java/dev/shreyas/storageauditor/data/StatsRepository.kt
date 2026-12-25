package dev.shreyas.storageauditor.data

import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.data.db.CategoryAggregate
import dev.shreyas.storageauditor.data.db.FolderEntity
import dev.shreyas.storageauditor.data.db.ScanEntity
import kotlinx.coroutines.flow.Flow

class StatsRepository(private val db: AppDatabase) {
    fun observeByCategory(): Flow<List<CategoryAggregate>> = db.fileDao().observeByCategory()

    fun observeTopFolders(limit: Int = 5): Flow<List<FolderEntity>> = db.folderDao().observeTopFolders(limit)

    fun observeLatestScan(): Flow<ScanEntity?> = db.scanDao().observeLatest()

    fun observeTotalAlloc(): Flow<Long> = db.fileDao().observeTotalAlloc()

    fun observeTotalFreed(): Flow<Long> = db.reclaimDao().observeTotalFreed()

    suspend fun fileCount(): Int = db.fileDao().count()

    suspend fun dbSizeBytes(): Long {
        val sqlite = db.openHelper.readableDatabase
        val pageCount = pragmaLong(sqlite, "PRAGMA page_count")
        val pageSize = pragmaLong(sqlite, "PRAGMA page_size")
        return pageCount * pageSize
    }

    private fun pragmaLong(sqlite: androidx.sqlite.db.SupportSQLiteDatabase, pragma: String): Long =
        sqlite.query(pragma).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
}
