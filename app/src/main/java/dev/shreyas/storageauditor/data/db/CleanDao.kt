package dev.shreyas.storageauditor.data.db

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import dev.shreyas.storageauditor.model.Category
import dev.shreyas.storageauditor.model.Source
import dev.shreyas.storageauditor.model.SubSource

data class DupSizeBucket(
    val size: Long,
    @ColumnInfo(name = "file_count") val fileCount: Int,
    @ColumnInfo(name = "total_alloc") val totalAlloc: Long,
)

data class HashFileRow(
    val id: Long,
    val name: String,
    val path: String,
    val size: Long,
    val alloc: Long,
    val mtime: Long,
    val category: Category,
    @ColumnInfo(name = "full_hash") val fullHash: ByteArray,
)

data class SignatureFileRow(
    val id: Long,
    val name: String,
    val path: String,
    val size: Long,
    val alloc: Long,
    val mtime: Long,
    val category: Category,
    val dhash: Long,
    val phash: Long,
    val sharpness: Double,
    @ColumnInfo(name = "global_sharpness") val globalSharpness: Double,
    val exposure: Double,
    val contrast: Double,
    val quality: Double,
    val width: Int,
    val height: Int,
)

data class EmptyFolderRow(
    val id: Long,
    val name: String,
    val path: String,
    val alloc: Long,
    @ColumnInfo(name = "file_count") val fileCount: Int,
)

data class FileAggregate(
    val count: Int,
    @ColumnInfo(name = "total_alloc") val totalAlloc: Long,
)

data class SourceAggregate(
    val source: Source,
    @ColumnInfo(name = "total_alloc") val totalAlloc: Long,
    val count: Int,
)

data class SubSourceAggregate(
    @ColumnInfo(name = "sub_source") val subSource: SubSource,
    @ColumnInfo(name = "total_alloc") val totalAlloc: Long,
    val count: Int,
)

data class MonthAggregate(
    val month: Int,
    @ColumnInfo(name = "total_alloc") val totalAlloc: Long,
    val count: Int,
)

private const val OLD_WHATSAPP = "source != 'OTHER' AND protected_kind = 'NONE' AND mtime > 0 AND mtime < :cutoff"
private const val LEFTOVER_APK = "category = 'APK' AND mtime > 0 AND mtime < :cutoff"
private const val THUMBNAIL_CACHE =
    "(lower(path) LIKE '%.thumbnails/%' OR lower(name) LIKE 'thumbdata%' OR lower(name) = 'thumbs.db' " +
        "OR sub_source = 'THUMBNAILS') AND protected_kind = 'NONE'"
private const val ZERO_BYTE = "size = 0 AND lower(name) != '.nomedia' AND protected_kind = 'NONE'"

/** Read-only queries that power the Clean hub, suggestion reviews, duplicates and WhatsApp screens. */
@Dao
interface CleanDao {
    // ---- Duplicate candidates (content hashes are cached in the `hashes` table) ----
    @Query(
        "SELECT size, COUNT(*) AS file_count, SUM(alloc) AS total_alloc FROM files " +
            "WHERE size > 0 AND protected_kind = 'NONE' GROUP BY size HAVING COUNT(*) > 1 ORDER BY total_alloc DESC, size DESC LIMIT :limit",
    )
    suspend fun duplicateSizes(limit: Int): List<DupSizeBucket>

    @Query("SELECT id, name, path, size, alloc, mtime, category FROM files WHERE size = :size AND protected_kind = 'NONE' ORDER BY path ASC")
    suspend fun filesWithSize(size: Long): List<BrowseFileRow>

    @Query("SELECT * FROM hashes")
    suspend fun allHashes(): List<HashEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHash(hash: HashEntity)

    @Query(
        "SELECT f.id, f.name, f.path, f.size, f.alloc, f.mtime, f.category, h.full_hash AS full_hash " +
            "FROM files f JOIN hashes h ON h.file_id = f.id " +
            "WHERE h.full_hash IS NOT NULL AND h.size = f.size AND h.mtime = f.mtime " +
            "AND f.protected_kind = 'NONE' ORDER BY f.size DESC, f.path ASC",
    )
    suspend fun confirmedHashFiles(): List<HashFileRow>

    // ---- Image signatures for similar / burst photo grouping ----
    @Query("SELECT * FROM image_signatures")
    suspend fun allSignatures(): List<ImageSignatureEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSignature(signature: ImageSignatureEntity)

    @Query(
        "SELECT f.id, f.name, f.path, f.size, f.alloc, f.mtime, f.category, s.dhash, s.phash, s.sharpness, " +
            "s.global_sharpness, s.exposure, s.contrast, s.quality, s.width, s.height " +
            "FROM image_signatures s JOIN files f ON f.id = s.file_id " +
            "WHERE s.size = f.size AND s.mtime = f.mtime ORDER BY f.mtime ASC, f.id ASC",
    )
    suspend fun signedImages(): List<SignatureFileRow>

    @Query(
        "SELECT id, name, path, size, alloc, mtime, category FROM files WHERE category = 'IMAGE' " +
            "ORDER BY path ASC",
    )
    suspend fun allImages(): List<BrowseFileRow>

    // ---- Suggestion aggregates (fast SQL counts without loading rows) ----
    @Query("SELECT COUNT(*) FROM files WHERE alloc >= :minBytes AND protected_kind = 'NONE'")
    suspend fun largeFilesCount(minBytes: Long): Int

    @Query("SELECT COALESCE(SUM(alloc), 0) FROM files WHERE alloc >= :minBytes AND protected_kind = 'NONE'")
    suspend fun largeFilesBytes(minBytes: Long): Long

    @Query("SELECT id, name, path, size, alloc, mtime, category FROM files WHERE alloc >= :minBytes AND protected_kind = 'NONE' ORDER BY alloc DESC, id ASC LIMIT :limit")
    suspend fun largeFiles(minBytes: Long, limit: Int): List<BrowseFileRow>

    @Query("SELECT COUNT(*) FROM files WHERE $OLD_WHATSAPP")
    suspend fun oldWhatsAppCount(cutoff: Long): Int

    @Query("SELECT COALESCE(SUM(alloc), 0) FROM files WHERE $OLD_WHATSAPP")
    suspend fun oldWhatsAppBytes(cutoff: Long): Long

    @Query("SELECT id, name, path, size, alloc, mtime, category FROM files WHERE $OLD_WHATSAPP ORDER BY alloc DESC, id ASC LIMIT :limit")
    suspend fun oldWhatsApp(cutoff: Long, limit: Int): List<BrowseFileRow>

    @Query("SELECT COUNT(*) FROM files WHERE $LEFTOVER_APK")
    suspend fun leftoverApksCount(cutoff: Long): Int

    @Query("SELECT COALESCE(SUM(alloc), 0) FROM files WHERE $LEFTOVER_APK")
    suspend fun leftoverApksBytes(cutoff: Long): Long

    @Query("SELECT id, name, path, size, alloc, mtime, category FROM files WHERE $LEFTOVER_APK ORDER BY alloc DESC, id ASC LIMIT :limit")
    suspend fun leftoverApks(cutoff: Long, limit: Int): List<BrowseFileRow>

    @Query("SELECT COUNT(*) FROM files WHERE $THUMBNAIL_CACHE")
    suspend fun thumbnailCachesCount(): Int

    @Query("SELECT COALESCE(SUM(alloc), 0) FROM files WHERE $THUMBNAIL_CACHE")
    suspend fun thumbnailCachesBytes(): Long

    @Query("SELECT id, name, path, size, alloc, mtime, category FROM files WHERE $THUMBNAIL_CACHE ORDER BY alloc DESC, id ASC LIMIT :limit")
    suspend fun thumbnailCaches(limit: Int): List<BrowseFileRow>

    @Query("SELECT COUNT(*) FROM files WHERE $ZERO_BYTE")
    suspend fun zeroByteCount(): Int

    @Query("SELECT id, name, path, size, alloc, mtime, category FROM files WHERE $ZERO_BYTE ORDER BY path ASC, id ASC LIMIT :limit")
    suspend fun zeroByte(limit: Int): List<BrowseFileRow>

    @Query(
        "SELECT f.id, f.name, f.path, f.alloc, f.file_count FROM folders f " +
            "LEFT JOIN folders p ON p.id = f.parent_id " +
            "WHERE f.file_count = 0 AND f.path != :rootPath AND (p.id IS NULL OR p.file_count > 0) " +
            "ORDER BY f.path ASC LIMIT :limit",
    )
    suspend fun emptyFolders(rootPath: String, limit: Int): List<EmptyFolderRow>

    @Query(
        "SELECT COUNT(*) FROM folders f LEFT JOIN folders p ON p.id = f.parent_id " +
            "WHERE f.file_count = 0 AND f.path != :rootPath AND (p.id IS NULL OR p.file_count > 0)",
    )
    suspend fun emptyFoldersCount(rootPath: String): Int

    // ---- WhatsApp breakdown ----
    @Query(
        "SELECT source, SUM(alloc) AS total_alloc, COUNT(*) AS count FROM files " +
            "WHERE source != 'OTHER' GROUP BY source ORDER BY total_alloc DESC",
    )
    suspend fun whatsAppBySource(): List<SourceAggregate>

    @Query(
        "SELECT sub_source, SUM(alloc) AS total_alloc, COUNT(*) AS count FROM files " +
            "WHERE source != 'OTHER' AND sub_source != 'NONE' GROUP BY sub_source ORDER BY total_alloc DESC",
    )
    suspend fun whatsAppBySubSource(): List<SubSourceAggregate>

    @Query(
        "SELECT month, SUM(alloc) AS total_alloc, COUNT(*) AS count FROM files " +
            "WHERE source != 'OTHER' AND source != 'WHATSAPP_BACKUP' GROUP BY month ORDER BY month DESC LIMIT 18",
    )
    suspend fun whatsAppByMonth(): List<MonthAggregate>

    @Query(
        "SELECT id, name, path, size, alloc, mtime, category FROM files " +
            "WHERE source != 'OTHER' AND source != 'WHATSAPP_BACKUP' " +
            "AND (:subSource IS NULL OR sub_source = :subSource) " +
            "ORDER BY alloc DESC, id ASC LIMIT :limit OFFSET :offset",
    )
    suspend fun whatsAppFiles(subSource: SubSource?, limit: Int, offset: Int): List<BrowseFileRow>

    @Query(
        "SELECT COUNT(*) FROM files WHERE source != 'OTHER' AND source != 'WHATSAPP_BACKUP' " +
            "AND (:subSource IS NULL OR sub_source = :subSource)",
    )
    suspend fun whatsAppFilesCount(subSource: SubSource?): Int

    @Query("SELECT id, name, path, size, alloc, mtime, category FROM files WHERE source = 'WHATSAPP_BACKUP' ORDER BY alloc DESC, id ASC LIMIT :limit")
    suspend fun whatsAppBackups(limit: Int): List<BrowseFileRow>

    // ---- Period archive preview ----
    @Query(
        "SELECT month, SUM(alloc) AS total_alloc, COUNT(*) AS count FROM files " +
            "WHERE (:compressibleOnly = 0 OR compressible = 1) AND mtime > 0 " +
            "GROUP BY month ORDER BY month DESC",
    )
    suspend fun periodBuckets(compressibleOnly: Boolean): List<MonthAggregate>

    @Query(
        "SELECT id, name, path, size, alloc, mtime, category FROM files " +
            "WHERE mtime >= :start AND mtime < :end AND (:compressibleOnly = 0 OR compressible = 1) " +
            "AND protected_kind = 'NONE' ORDER BY path ASC",
    )
    suspend fun filesInPeriod(start: Long, end: Long, compressibleOnly: Boolean): List<BrowseFileRow>

    // ---- Compression candidates ----
    @Query("SELECT COUNT(*) AS count, COALESCE(SUM(alloc), 0) AS total_alloc FROM files WHERE category = 'IMAGE' AND ext IN ('jpg', 'jpeg', 'png') AND size >= :minBytes")
    suspend fun compressiblePhotosAggregate(minBytes: Long): FileAggregate

    @Query("SELECT id, name, path, size, alloc, mtime, category FROM files WHERE category = 'IMAGE' AND ext IN ('jpg', 'jpeg', 'png') AND size >= :minBytes ORDER BY alloc DESC, id ASC LIMIT :limit")
    suspend fun compressiblePhotos(minBytes: Long, limit: Int): List<BrowseFileRow>

    @Query("SELECT COUNT(*) AS count, COALESCE(SUM(alloc), 0) AS total_alloc FROM files WHERE category = 'AUDIO' AND ext = 'wav' AND size >= :minBytes")
    suspend fun wavFilesAggregate(minBytes: Long): FileAggregate

    @Query("SELECT id, name, path, size, alloc, mtime, category FROM files WHERE category = 'AUDIO' AND ext = 'wav' AND size >= :minBytes ORDER BY alloc DESC, id ASC LIMIT :limit")
    suspend fun wavFiles(minBytes: Long, limit: Int): List<BrowseFileRow>

    @Query("SELECT COUNT(*) AS count, COALESCE(SUM(alloc), 0) AS total_alloc FROM files WHERE category = 'VIDEO' AND size >= :minBytes")
    suspend fun videosAggregate(minBytes: Long): FileAggregate

    @Query("SELECT id, name, path, size, alloc, mtime, category FROM files WHERE category = 'VIDEO' AND size >= :minBytes ORDER BY alloc DESC, id ASC LIMIT :limit")
    suspend fun videos(minBytes: Long, limit: Int): List<BrowseFileRow>

    // ---- Treemap ----
    @Query("SELECT id, name, path, size, alloc, mtime, category FROM files WHERE folder_id = :folderId ORDER BY alloc DESC, id ASC LIMIT :limit")
    suspend fun directFiles(folderId: Long, limit: Int): List<BrowseFileRow>

    @Query("SELECT COUNT(*) FROM files WHERE folder_id = :folderId")
    suspend fun directFileCount(folderId: Long): Int

    // ---- Archive totals ----
    @Query("SELECT COUNT(*) FROM archives")
    suspend fun archiveCount(): Int

    @Query("SELECT COALESCE(SUM(source_bytes), 0) FROM archives")
    suspend fun archiveSourceBytes(): Long

    @Query("SELECT COALESCE(SUM(zip_bytes), 0) FROM archives")
    suspend fun archiveZipBytes(): Long
}
