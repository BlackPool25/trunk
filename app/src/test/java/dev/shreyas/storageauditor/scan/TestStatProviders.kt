package dev.shreyas.storageauditor.scan

import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.BasicFileAttributes

class LocalFileStatProvider : StatProvider {
    override fun list(dirPath: String): List<String>? = File(dirPath).list()?.toList()

    override fun lstat(path: String): RawStat? {
        val file = File(path)
        val attrs = runCatching { Files.readAttributes(file.toPath(), BasicFileAttributes::class.java) }.getOrNull()
            ?: return null
        val isLink = Files.isSymbolicLink(file.toPath())
        val isDir = attrs.isDirectory && !isLink
        val isRegular = attrs.isRegularFile && !isLink
        val size = if (isRegular) attrs.size() else 0L
        val mtime = attrs.lastModifiedTime().toMillis()
        return RawStat(
            size = size,
            alloc = allocFromStat(0, size),
            mtimeMs = mtime,
            ctimeMs = mtime,
            inode = 0,
            nlink = 1,
            isDir = isDir,
            isRegularFile = isRegular,
            isSymlink = isLink,
        )
    }
}

class FakeStatProvider(private val delegate: StatProvider) : StatProvider {
    val symlinkSuffixes = mutableSetOf<String>()
    val unreadableDirSuffixes = mutableSetOf<String>()
    val lstatMissingSuffixes = mutableSetOf<String>()
    var lstatCalls = 0

    override fun list(dirPath: String): List<String>? {
        if (unreadableDirSuffixes.any { dirPath.endsWith(it) }) return null
        return delegate.list(dirPath)
    }

    override fun lstat(path: String): RawStat? {
        lstatCalls++
        if (lstatMissingSuffixes.any { path.endsWith(it) }) return null
        if (symlinkSuffixes.any { path.endsWith(it) }) {
            return RawStat(0, 0, 0, 0, 0, 1, isDir = false, isRegularFile = false, isSymlink = true)
        }
        return delegate.lstat(path)
    }
}
