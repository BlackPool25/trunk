package dev.shreyas.storageauditor.data.db

import androidx.room.ColumnInfo
import dev.shreyas.storageauditor.model.Category
import dev.shreyas.storageauditor.model.ProtectedKind
import dev.shreyas.storageauditor.model.Source
import dev.shreyas.storageauditor.model.SubSource

data class CategoryAggregate(
    val category: Category,
    val alloc: Long,
    val count: Int,
)

data class FolderRollupRow(
    val id: Long,
    @ColumnInfo(name = "parent_id") val parentId: Long?,
    @ColumnInfo(name = "own_alloc") val ownAlloc: Long,
)

data class FolderRefRow(
    val id: Long,
    val name: String,
)

data class FolderDirectTotal(
    @ColumnInfo(name = "folder_id") val folderId: Long,
    @ColumnInfo(name = "file_count") val fileCount: Int,
    @ColumnInfo(name = "own_alloc") val ownAlloc: Long,
)

data class ExistingFileRow(
    val id: Long,
    val name: String,
    val size: Long,
    val alloc: Long,
    val mtime: Long,
    val ctime: Long,
    val inode: Long,
    val category: Category,
    val source: Source,
    @ColumnInfo(name = "sub_source") val subSource: SubSource,
    val compressible: Boolean,
    @ColumnInfo(name = "protected_kind") val protectedKind: ProtectedKind,
    val month: Int,
)

data class FolderStatsRow(
    val id: Long,
    val alloc: Long,
    @ColumnInfo(name = "own_alloc") val ownAlloc: Long,
    @ColumnInfo(name = "file_count") val fileCount: Int,
    @ColumnInfo(name = "direct_file_count") val directFileCount: Int,
    @ColumnInfo(name = "child_dir_count") val childDirCount: Int,
)
