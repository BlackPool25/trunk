package dev.shreyas.storageauditor.scan

import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.system.StructStat
import java.io.File

class AndroidStatProvider : StatProvider {
    override fun list(dirPath: String): List<String>? = File(dirPath).list()?.toList()

    override fun lstat(path: String): RawStat? {
        val stat: StructStat = try {
            Os.lstat(path)
        } catch (_: ErrnoException) {
            return null
        }
        val mode = stat.st_mode
        return RawStat(
            size = stat.st_size,
            alloc = allocFromStat(stat.st_blocks, stat.st_size),
            mtimeMs = stat.st_mtime * 1000L,
            ctimeMs = stat.st_ctime * 1000L,
            inode = stat.st_ino,
            nlink = stat.st_nlink.toInt(),
            isDir = OsConstants.S_ISDIR(mode),
            isRegularFile = OsConstants.S_ISREG(mode),
            isSymlink = OsConstants.S_ISLNK(mode),
        )
    }
}
