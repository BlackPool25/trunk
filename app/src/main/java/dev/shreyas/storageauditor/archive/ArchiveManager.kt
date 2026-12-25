package dev.shreyas.storageauditor.archive

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Environment
import dev.shreyas.storageauditor.core.SafePaths
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.data.BasketItem
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.data.db.ArchiveEntity
import dev.shreyas.storageauditor.model.PeriodGranularity
import dev.shreyas.storageauditor.trash.TrashManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Creates a verified ZIP archive of the selected basket files in the default output folder,
 * then moves the archived originals to Trash. Originals are only touched after the ZIP passes
 * a central-directory and entry-size check.
 */
class ArchiveManager(
    private val context: Context,
    private val db: AppDatabase,
    private val trash: TrashManager,
    private val preferences: AppPreferences,
) {
    private val root = SafePaths.normalize(Environment.getExternalStorageDirectory().absolutePath)

    data class ArchiveOutcome(
        val zipPath: String?,
        val zipBytes: Long,
        val sourceBytes: Long,
        val archivedPaths: List<String>,
        val errors: List<String>,
    )

    suspend fun archive(items: List<BasketItem>): ArchiveOutcome = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext ArchiveOutcome(null, 0, 0, emptyList(), listOf("Nothing to archive"))
        val outputFolder = resolveOutputFolder()
            ?: return@withContext ArchiveOutcome(null, 0, 0, emptyList(), listOf("Default output folder is not available"))
        outputFolder.mkdirs()
        if (!outputFolder.isDirectory) {
            return@withContext ArchiveOutcome(null, 0, 0, emptyList(), listOf("Couldn't create the output folder"))
        }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        var baseName = "Trunk-$stamp"
        var counter = 2
        while (File(outputFolder, "$baseName.zip").exists()) {
            baseName = "Trunk-$stamp-${counter++}"
        }
        val finalZip = File(outputFolder, "$baseName.zip")
        val tempZip = File(outputFolder, "$baseName.zip.tmp")
        val errors = ArrayList<String>()
        val archivedFiles = LinkedHashMap<String, File>() // entry name -> source file
        val usedNames = HashSet<String>()
        var sourceBytes = 0L

        try {
            ZipOutputStream(BufferedOutputStream(FileOutputStream(tempZip), BUFFER_BYTES)).use { zip ->
                zip.setLevel(6)
                for (item in items) {
                    val source = File(SafePaths.normalize(item.path))
                    val relative = runCatching { SafePaths.relativeTo(source.absolutePath, root) }.getOrNull()
                    if (relative.isNullOrEmpty() || !SafePaths.isUnderRoot(source.absolutePath, root)) {
                        errors.add("${item.name} is outside shared storage")
                        continue
                    }
                    if (!source.isFile) {
                        errors.add("${item.name} is no longer there")
                        continue
                    }
                    var entryName = sanitizeEntryName(relative)
                    if (!usedNames.add(entryName)) {
                        var suffix = 2
                        var candidate = "$entryName ($suffix)"
                        while (!usedNames.add(candidate)) {
                            suffix++
                            candidate = "$entryName ($suffix)"
                        }
                        entryName = candidate
                    }
                    val entry = ZipEntry(entryName)
                    entry.time = source.lastModified().takeIf { it > 0 } ?: System.currentTimeMillis()
                    zip.putNextEntry(entry)
                    FileInputStream(source).use { input ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            zip.write(buffer, 0, read)
                            sourceBytes += read
                        }
                    }
                    zip.closeEntry()
                    archivedFiles[entryName] = source
                }
                if (archivedFiles.isEmpty()) {
                    throw IOException(errors.firstOrNull() ?: "No readable files to archive")
                }
            }
            verifyZip(tempZip, archivedFiles)
            if (finalZip.exists()) finalZip.delete()
            if (!tempZip.renameTo(finalZip)) {
                throw IOException("Couldn't finish the archive file")
            }
        } catch (error: Exception) {
            runCatching { tempZip.delete() }
            runCatching { finalZip.delete() }
            val message = error.message ?: "Couldn't create the archive"
            errors.add(message)
            return@withContext ArchiveOutcome(null, 0, 0, emptyList(), errors)
        }

        val zipBytes = finalZip.length()
        val now = System.currentTimeMillis()
        val trashOutcome = trash.moveToTrash(archivedFiles.values.map { it.absolutePath }, dev.shreyas.storageauditor.model.TrashOrigin.ARCHIVE)
        errors.addAll(trashOutcome.errors)
        runCatching {
            db.archiveDao().insert(
                ArchiveEntity(
                    zipPath = finalZip.absolutePath,
                    sourceRoot = root,
                    periodStart = now,
                    periodEnd = now,
                    periodGranularity = PeriodGranularity.CUSTOM,
                    entryCount = archivedFiles.size,
                    sourceBytes = sourceBytes,
                    zipBytes = zipBytes,
                    createdAt = now,
                    jobId = null,
                    verified = true,
                ),
            )
        }
        runCatching {
            MediaScannerConnection.scanFile(context, arrayOf(finalZip.absolutePath), null, null)
        }
        ArchiveOutcome(
            zipPath = finalZip.absolutePath,
            zipBytes = zipBytes,
            sourceBytes = sourceBytes,
            archivedPaths = trashOutcome.movedPaths,
            errors = errors,
        )
    }

    private fun resolveOutputFolder(): File? {
        val relative = preferences.defaultOutputFolder.trim().trim('/')
        if (relative.isEmpty()) return null
        if (SafePaths.isExcludedRelative(relative)) return null
        if (SafePaths.isOwnAppDir(relative, context.packageName)) return null
        val candidate = File(root, relative)
        if (!SafePaths.isUnderRoot(candidate.absolutePath, root)) return null
        if (candidate.absolutePath == root) return null
        return candidate
    }

    private fun sanitizeEntryName(relativePath: String): String {
        val parts = relativePath.split('/').filter { it.isNotEmpty() && it != "." && it != ".." }
        return parts.joinToString("/").ifEmpty { "file" }
    }

    private fun verifyZip(zipFile: File, expected: Map<String, File>) {
        ZipFile(zipFile).use { zip ->
            val entries = zip.entries().toList()
            if (entries.size != expected.size) throw IOException("Archive verification failed")
            for (entry in entries) {
                if (entry.isDirectory) continue
                val source = expected[entry.name] ?: throw IOException("Archive verification failed")
                if (entry.size != source.length()) throw IOException("Archive verification failed")
            }
        }
    }

    private companion object {
        const val BUFFER_BYTES = 64 * 1024
    }
}
