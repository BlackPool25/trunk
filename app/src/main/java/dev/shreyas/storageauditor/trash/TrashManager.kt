package dev.shreyas.storageauditor.trash

import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import dev.shreyas.storageauditor.core.SafePaths
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.data.db.ReclaimEntity
import dev.shreyas.storageauditor.data.db.TrashEntity
import dev.shreyas.storageauditor.model.ReclaimKind
import dev.shreyas.storageauditor.model.TrashKind
import dev.shreyas.storageauditor.model.TrashOrigin
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID

class TrashManager(private val context: Context, private val db: AppDatabase) {
    private val root = SafePaths.normalize(Environment.getExternalStorageDirectory().absolutePath)
    private val trashRoot = File(root, "Android/media/${context.packageName}/.trash")
    private val preferences = AppPreferences(context)

    /** Retention follows the Settings value at the moment an item is trashed. */
    private val retentionMs: Long get() = preferences.retentionDays * 24L * 60 * 60 * 1000

    fun retentionDays(): Int = preferences.retentionDays

    data class MoveOutcome(
        val movedIds: List<Long>,
        val movedCount: Int,
        val movedBytes: Long,
        val errors: List<String>,
        val movedPaths: List<String> = emptyList(),
    )

    suspend fun moveToTrash(paths: List<String>, origin: TrashOrigin = TrashOrigin.USER): MoveOutcome {
        val ids = ArrayList<Long>()
        val movedPaths = ArrayList<String>()
        val errors = ArrayList<String>()
        var movedBytes = 0L
        var moved = 0
        val now = System.currentTimeMillis()
        for (rawPath in paths.distinct()) {
            val path = SafePaths.normalize(rawPath)
            val reason = rejectReason(path)
            if (reason != null) {
                errors.add("${File(path).name} $reason and was skipped")
                continue
            }
            val source = File(path)
            if (!source.exists()) {
                errors.add("${source.name} is no longer there")
                continue
            }
            if (isSymbolicLink(source)) {
                errors.add("${source.name} is a link and was skipped")
                continue
            }
            val isDir = source.isDirectory
            val size = if (isDir) folderBytes(source) else source.length()
            val count = if (isDir) folderFileCount(source) else 1
            val idDir = File(trashRoot, UUID.randomUUID().toString()).apply { mkdirs() }
            val dest = File(idDir, source.name)
            val ok = runCatching { source.renameTo(dest) }.getOrDefault(false) ||
                (!isDir && copyThenDeleteFile(source, dest))
            if (!ok) {
                idDir.deleteRecursively()
                errors.add("Couldn't move ${source.name}")
                continue
            }
            val id = db.trashDao().insert(
                TrashEntity(
                    kind = if (isDir) TrashKind.FOLDER else TrashKind.FILE,
                    originalPath = path,
                    trashedPath = dest.absolutePath,
                    name = source.name,
                    size = size,
                    itemCount = count,
                    deletedAt = now,
                    expiresAt = now + retentionMs,
                    origin = origin,
                    verifiedReplace = false,
                ),
            )
            appendSidecar(id, path, dest.absolutePath, size, now)
            ids.add(id)
            movedPaths.add(path)
            moved++
            movedBytes += size
            refreshMedia(listOf(path))
        }
        return MoveOutcome(ids, moved, movedBytes, errors, movedPaths)
    }

    suspend fun restore(id: Long): Boolean {
        val row = db.trashDao().findById(id) ?: return false
        if (row.restoredAt != null) return false
        if (!isRestorablePath(row.originalPath)) return false
        val source = File(row.trashedPath)
        if (!source.exists()) return false
        if (!isInsideTrash(source)) return false
        val original = File(row.originalPath)
        original.parentFile?.let { if (!it.exists()) it.mkdirs() }
        val target = uniqueRestoreFile(original)
        val isDir = source.isDirectory
        val ok = runCatching { source.renameTo(target) }.getOrDefault(false) ||
            (!isDir && copyThenDeleteFile(source, target))
        if (!ok) return false
        source.parentFile?.takeIf { it.absolutePath.startsWith(trashRoot.absolutePath) }?.delete()
        db.trashDao().markRestored(id, System.currentTimeMillis())
        refreshMedia(listOf(target.absolutePath))
        return true
    }

    suspend fun purge(id: Long): Long {
        val row = db.trashDao().findById(id) ?: return 0L
        val trashed = File(row.trashedPath)
        val freed = if (trashed.exists() && isInsideTrash(trashed)) {
            val size = row.size
            if (trashed.deleteRecursively()) size else 0L
        } else 0L
        trashed.parentFile?.takeIf { it.absolutePath.startsWith(trashRoot.absolutePath) }?.delete()
        db.trashDao().deleteById(id)
        if (freed > 0L) {
            db.reclaimDao().insert(
                ReclaimEntity(
                    ts = System.currentTimeMillis(),
                    bytes = freed,
                    kind = ReclaimKind.TRASH_PURGE,
                    note = row.name,
                ),
            )
        }
        return freed
    }

    suspend fun purgeIds(ids: List<Long>): Long = ids.sumOf { purge(it) }

    suspend fun emptyTrash(): Long {
        val rows = db.trashDao().active()
        var total = 0L
        for (row in rows) total += purge(row.id)
        return total
    }

    suspend fun purgeExpired(now: Long = System.currentTimeMillis()): Long {
        val expired = db.trashDao().expired(now)
        var total = 0L
        for (row in expired) total += purge(row.id)
        return total
    }

    fun isAllowedFolderForWholeDelete(path: String): Boolean {
        val norm = SafePaths.normalize(path)
        if (!isAllowed(norm)) return false
        val relative = SafePaths.relativeTo(norm, root)
        if (relative.isEmpty()) return false
        if (!relative.contains('/')) return false
        if (relative == "Android" || relative == "Android/media") return false
        return File(norm).isDirectory
    }

    private fun isAllowed(path: String): Boolean = rejectReason(path) == null

    /** Returns a short reason why the path can't be trashed, or null when it's allowed. */
    private fun rejectReason(path: String): String? {
        if (!SafePaths.isUnderRoot(path, root)) return "is outside shared storage"
        val relative = SafePaths.relativeTo(path, root)
        if (relative.isEmpty()) return "is Internal storage itself"
        if (SafePaths.isExcludedRelative(relative)) return "is a system folder"
        if (SafePaths.isOwnAppDir(relative, context.packageName)) return "is Trunk's own folder"
        if (preferences.isProtected(path)) return "is protected"
        return null
    }

    private fun isRestorablePath(path: String): Boolean {
        if (!SafePaths.isUnderRoot(path, root)) return false
        val relative = SafePaths.relativeTo(path, root)
        if (relative.isEmpty()) return false
        if (SafePaths.isExcludedRelative(relative)) return false
        if (SafePaths.isOwnAppDir(relative, context.packageName)) return false
        return true
    }

    /** True when the folder or anything inside it is user-protected. */
    fun isProtected(path: String): Boolean = preferences.isProtected(path)

    private fun isInsideTrash(file: File): Boolean {
        val trashCanonical = runCatching { trashRoot.canonicalPath }.getOrDefault(trashRoot.absolutePath)
        val pathCanonical = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
        return pathCanonical == trashCanonical || pathCanonical.startsWith("$trashCanonical/")
    }

    private fun isSymbolicLink(file: File): Boolean =
        runCatching { java.nio.file.Files.isSymbolicLink(file.toPath()) }.getOrDefault(false)

    private fun copyThenDeleteFile(source: File, dest: File): Boolean = try {
        dest.parentFile?.mkdirs()
        FileInputStream(source).use { input ->
            FileOutputStream(dest).use { output ->
                input.copyTo(output, 64 * 1024)
                output.fd.sync()
            }
        }
        if (dest.length() != source.length()) {
            dest.delete()
            false
        } else if (source.delete()) {
            true
        } else {
            // Never leave an unrecorded duplicate behind if the source could not be removed.
            dest.delete()
            false
        }
    } catch (_: Exception) {
        dest.delete()
        false
    }

    private fun folderBytes(dir: File): Long =
        dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    private fun folderFileCount(dir: File): Int =
        dir.walkTopDown().count { it.isFile }

    private fun refreshMedia(paths: List<String>) {
        if (paths.isEmpty()) return
        runCatching {
            MediaScannerConnection.scanFile(context, paths.toTypedArray(), null, null)
        }
    }

    private fun appendSidecar(id: Long, originalPath: String, trashedPath: String, size: Long, now: Long) {
        runCatching {
            if (!trashRoot.exists()) trashRoot.mkdirs()
            File(trashRoot, ".nomedia").writeText("")
            val line = """{"id":$id,"originalPath":${json(originalPath)},"trashedPath":${json(trashedPath)},"size":$size,"deletedAt":$now}""" + "\n"
            File(trashRoot, "index.jsonl").appendText(line)
        }
    }

    private fun json(value: String): String = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

    companion object {
        fun uniqueRestoreFile(original: File): File {
            if (!original.exists()) return original
            val parent = original.parentFile
            val name = original.name
            val dot = name.lastIndexOf('.')
            val base = if (dot > 0) name.substring(0, dot) else name
            val ext = if (dot > 0) name.substring(dot) else ""
            var candidate = File(parent, "$base (restored)$ext")
            var counter = 2
            while (candidate.exists()) {
                candidate = File(parent, "$base (restored $counter)$ext")
                counter++
            }
            return candidate
        }
    }
}
