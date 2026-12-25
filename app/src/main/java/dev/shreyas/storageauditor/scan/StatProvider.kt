package dev.shreyas.storageauditor.scan

data class RawStat(
    val size: Long,
    val alloc: Long,
    val mtimeMs: Long,
    val ctimeMs: Long,
    val inode: Long,
    val nlink: Int,
    val isDir: Boolean,
    val isRegularFile: Boolean,
    val isSymlink: Boolean,
)

interface StatProvider {
    fun list(dirPath: String): List<String>?
    fun lstat(path: String): RawStat?
}

fun allocFromStat(stBlocks: Long, size: Long): Long = when {
    stBlocks > 0L -> stBlocks * 512L
    // shortcut: FUSE occasionally reports zero blocks for non-sparse files; fall back to a
    // 4 KB-rounded apparent size. Upgrade if a reliable allocated-bytes path becomes available.
    size <= 0L -> 0L
    else -> ((size + 4095L) / 4096L) * 4096L
}
