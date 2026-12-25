package dev.shreyas.storageauditor.archive

import android.os.Environment
import dev.shreyas.storageauditor.core.SafePaths
import dev.shreyas.storageauditor.data.AppPreferences
import java.io.File

/** Resolves the user's default output folder and unique destination files for compressed copies. */
object OutputFolders {
    fun root(): File = File(SafePaths.normalize(Environment.getExternalStorageDirectory().absolutePath))

    fun resolve(preferences: AppPreferences, packageName: String): File? {
        val root = root()
        val relative = preferences.defaultOutputFolder.trim().trim('/')
        if (relative.isEmpty()) return null
        if (SafePaths.isExcludedRelative(relative)) return null
        if (SafePaths.isOwnAppDir(relative, packageName)) return null
        val candidate = File(root, relative)
        if (!SafePaths.isUnderRoot(candidate.absolutePath, root.absolutePath)) return null
        if (candidate.absolutePath == root.absolutePath) return null
        return candidate
    }

    fun label(preferences: AppPreferences): String =
        "Internal storage / ${preferences.defaultOutputFolder.trim('/')}/"

    /**
     * Destination for a compressed copy: mirrors the source's relative path inside [outputDir]
     * with [newExtension]. Never returns the source itself and never overwrites an existing file.
     */
    fun targetFor(root: File, outputDir: File, source: File, newExtension: String): File {
        val relative = runCatching { SafePaths.relativeTo(source.absolutePath, root.absolutePath) }
            .getOrDefault(source.name)
        val withoutExt = relative.substringBeforeLast('.', relative)
        var candidate = File(outputDir, "$withoutExt.$newExtension")
        if (candidate.absolutePath == SafePaths.normalize(source.absolutePath)) {
            candidate = File(outputDir, "$withoutExt (compressed).$newExtension")
        }
        val base = candidate
        var counter = 2
        while (candidate.exists()) {
            candidate = File(base.parentFile, "${base.nameWithoutExtension} ($counter).${base.extension}")
            counter++
        }
        return candidate
    }
}
