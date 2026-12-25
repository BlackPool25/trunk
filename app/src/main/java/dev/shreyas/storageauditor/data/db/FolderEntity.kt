package dev.shreyas.storageauditor.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "folders",
    indices = [
        Index(value = ["parent_id"]),
        Index(value = ["alloc"]),
        Index(value = ["path"], unique = true),
    ],
)
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "parent_id") val parentId: Long? = null,
    val path: String,
    val name: String,
    val alloc: Long = 0,
    @ColumnInfo(name = "own_alloc") val ownAlloc: Long = 0,
    @ColumnInfo(name = "file_count") val fileCount: Int = 0,
    @ColumnInfo(name = "direct_file_count") val directFileCount: Int = 0,
    @ColumnInfo(name = "child_dir_count") val childDirCount: Int = 0,
    val protected: Boolean = false,
)
