package dev.shreyas.storageauditor.scan

import dev.shreyas.storageauditor.model.EntryKind

data class DirEntry(
    val name: String,
    val kind: EntryKind,
    val size: Long,
    val alloc: Long,
    val mtimeMs: Long,
    val ctimeMs: Long,
    val inode: Long,
    val nlink: Int,
)

data class ScannedFile(val entry: DirEntry, val fileClass: FileClass)

data class DirSnapshot(
    val dirPath: String,
    val parentPath: String?,
    val name: String,
    val files: List<ScannedFile>,
    val subdirs: List<String>,
    val readError: Boolean = false,
    /** Names listed by the directory but whose lstat failed or raced; never deleted on their behalf. */
    val unresolvedNames: Set<String> = emptySet(),
)
