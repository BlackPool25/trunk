package dev.shreyas.storageauditor.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import dev.shreyas.storageauditor.model.Category
import dev.shreyas.storageauditor.model.ProtectedKind
import dev.shreyas.storageauditor.model.Source
import dev.shreyas.storageauditor.model.SubSource

@Entity(
    tableName = "files",
    foreignKeys = [
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["folder_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["folder_id"]),
        Index(value = ["path"], unique = true),
        Index(value = ["category", "alloc"]),
        Index(value = ["source", "mtime", "alloc"]),
        Index(value = ["month", "category", "alloc"]),
        Index(value = ["size"]),
        Index(value = ["folder_id", "alloc"]),
        Index(value = ["compressible", "mtime"]),
        Index(value = ["name"]),
    ],
)
data class FileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "folder_id") val folderId: Long,
    val name: String,
    val path: String,
    val size: Long,
    val alloc: Long,
    val mtime: Long,
    val ctime: Long,
    val inode: Long,
    val category: Category,
    val ext: String,
    val source: Source,
    @ColumnInfo(name = "sub_source") val subSource: SubSource,
    val compressible: Boolean,
    @ColumnInfo(name = "protected_kind") val protectedKind: ProtectedKind,
    val month: Int,
    val meta: String? = null,
)
