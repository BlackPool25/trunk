package dev.shreyas.storageauditor.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import dev.shreyas.storageauditor.model.Category
import dev.shreyas.storageauditor.model.JobItemKind
import dev.shreyas.storageauditor.model.JobItemState
import dev.shreyas.storageauditor.model.JobState
import dev.shreyas.storageauditor.model.JobType
import dev.shreyas.storageauditor.model.PeriodGranularity
import dev.shreyas.storageauditor.model.ReclaimKind
import dev.shreyas.storageauditor.model.TrashKind
import dev.shreyas.storageauditor.model.TrashOrigin

@Entity(
    tableName = "hashes",
    foreignKeys = [
        ForeignKey(
            entity = FileEntity::class,
            parentColumns = ["id"],
            childColumns = ["file_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class HashEntity(
    @PrimaryKey @ColumnInfo(name = "file_id") val fileId: Long,
    val algo: Int = 1,
    val size: Long,
    val mtime: Long,
    @ColumnInfo(name = "head_len") val headLen: Long = 65536L,
    @ColumnInfo(name = "head_hash") val headHash: ByteArray? = null,
    @ColumnInfo(name = "full_hash") val fullHash: ByteArray? = null,
    @ColumnInfo(name = "head_at") val headAt: Long? = null,
    @ColumnInfo(name = "full_at") val fullAt: Long? = null,
)

@Entity(
    tableName = "image_signatures",
    foreignKeys = [
        ForeignKey(
            entity = FileEntity::class,
            parentColumns = ["id"],
            childColumns = ["file_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ImageSignatureEntity(
    @PrimaryKey @ColumnInfo(name = "file_id") val fileId: Long,
    val size: Long,
    val mtime: Long,
    /** 64-bit difference hash (gradient direction). */
    val dhash: Long,
    /** 64-bit DCT perceptual hash (low-frequency structure). */
    val phash: Long = 0,
    /** 0..1 focus score: sharpness where the picture is meant to be sharp. */
    val sharpness: Double,
    @ColumnInfo(name = "global_sharpness") val globalSharpness: Double = 0.0,
    /** 0..1 exposure quality. */
    val exposure: Double = 0.0,
    /** Luminance standard deviation / 255. */
    val contrast: Double = 0.0,
    /** 0..100 composite quality used to rank frames in a similar group. */
    val quality: Double = 0.0,
    /** Pixel dimensions from the file header (before sampling). */
    val width: Int,
    val height: Int,
    @ColumnInfo(name = "scan_batch") val scanBatch: Long,
)

@Entity(
    tableName = "trash",
    indices = [Index(value = ["trashed_path"], unique = true), Index(value = ["expires_at"])],
)
data class TrashEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: TrashKind,
    @ColumnInfo(name = "original_path") val originalPath: String,
    @ColumnInfo(name = "trashed_path") val trashedPath: String,
    val name: String,
    val size: Long,
    @ColumnInfo(name = "item_count") val itemCount: Int,
    val category: Category? = null,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long,
    @ColumnInfo(name = "expires_at") val expiresAt: Long,
    val origin: TrashOrigin,
    @ColumnInfo(name = "origin_job_id") val originJobId: Long? = null,
    @ColumnInfo(name = "verified_replace") val verifiedReplace: Boolean = false,
    @ColumnInfo(name = "restored_at") val restoredAt: Long? = null,
)

@Entity(tableName = "jobs")
data class JobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: JobType,
    val state: JobState,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "started_at") val startedAt: Long? = null,
    @ColumnInfo(name = "finished_at") val finishedAt: Long? = null,
    @ColumnInfo(name = "bytes_before") val bytesBefore: Long = 0,
    @ColumnInfo(name = "bytes_after") val bytesAfter: Long = 0,
    @ColumnInfo(name = "items_total") val itemsTotal: Int = 0,
    @ColumnInfo(name = "items_done") val itemsDone: Int = 0,
    val params: String? = null,
    val note: String? = null,
)

@Entity(tableName = "job_items", indices = [Index(value = ["job_id"])])
data class JobItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "job_id") val jobId: Long,
    val kind: JobItemKind,
    @ColumnInfo(name = "file_id") val fileId: Long? = null,
    @ColumnInfo(name = "src_path") val srcPath: String,
    @ColumnInfo(name = "tmp_path") val tmpPath: String? = null,
    @ColumnInfo(name = "dst_path") val dstPath: String? = null,
    val state: JobItemState,
    @ColumnInfo(name = "bytes_before") val bytesBefore: Long = 0,
    @ColumnInfo(name = "bytes_after") val bytesAfter: Long = 0,
    val error: String? = null,
    val meta: String? = null,
)

@Entity(tableName = "archives", indices = [Index(value = ["zip_path"], unique = true)])
data class ArchiveEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "zip_path") val zipPath: String,
    @ColumnInfo(name = "source_root") val sourceRoot: String,
    @ColumnInfo(name = "period_start") val periodStart: Long,
    @ColumnInfo(name = "period_end") val periodEnd: Long,
    @ColumnInfo(name = "period_granularity") val periodGranularity: PeriodGranularity,
    @ColumnInfo(name = "entry_count") val entryCount: Int,
    @ColumnInfo(name = "source_bytes") val sourceBytes: Long,
    @ColumnInfo(name = "zip_bytes") val zipBytes: Long,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "job_id") val jobId: Long? = null,
    val verified: Boolean,
)

@Entity(tableName = "reclaims", indices = [Index(value = ["ts"])])
data class ReclaimEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ts: Long,
    val bytes: Long,
    val kind: ReclaimKind,
    @ColumnInfo(name = "job_id") val jobId: Long? = null,
    val note: String? = null,
)

@Entity(tableName = "scans")
data class ScanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "finished_at") val finishedAt: Long? = null,
    val files: Int = 0,
    val dirs: Int = 0,
    val bytes: Long = 0,
    @ColumnInfo(name = "free_bytes") val freeBytes: Long = 0,
    @ColumnInfo(name = "total_bytes") val totalBytes: Long = 0,
    val workers: Int = 0,
    @ColumnInfo(name = "duration_ms") val durationMs: Long = 0,
    val complete: Boolean = false,
)
