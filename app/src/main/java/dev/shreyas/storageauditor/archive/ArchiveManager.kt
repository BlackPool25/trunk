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

data class ArchiveSource(val path: String, val fallbackName: String)

/**
 * Verified ZIP creation and safe extraction. Originals are only moved to Trash after the archive
 * passes a central-directory and entry-size verification.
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

    data class ZipBuild(
        val file: File?,
        val zipBytes: Long,
        val sourceBytes: Long,
        val sources: List<File>,
        val errors: List<String>,
    )

    data class ZipEntryInfo(
        val name: String,
        val size: Long,
        val compressedSize: Long,
        val modifiedAt: Long,
    )

    data class ExtractOutcome(
        val destDir: String?,
        val files: Int,
        val bytes: Long,
        val errors: List<String>,
    )

    fun outputFolderDir(): File? {
        val relative = preferences.defaultOutputFolder.trim().trim('/')
        if (relative.isEmpty()) return null
        if (SafePaths.isExcludedRelative(relative)) return null
        if (SafePaths.isOwnAppDir(relative, context.packageName)) return null
        val candidate = File(root, relative)
        if (!SafePaths.isUnderRoot(candidate.absolutePath, root)) return null
        if (candidate.absolutePath == root) return null
        return candidate
    }

    fun outputFolderLabel(): String = "Internal storage / ${preferences.defaultOutputFolder.trim('/')}/"

    /** Archives the basket selection into one ZIP in the default output folder, then trashes the originals. */
    suspend fun archive(items: List<BasketItem>, origin: dev.shreyas.storageauditor.model.TrashOrigin = dev.shreyas.storageauditor.model.TrashOrigin.ARCHIVE): ArchiveOutcome =
        withContext(Dispatchers.IO) {
            if (items.isEmpty()) return@withContext ArchiveOutcome(null, 0, 0, emptyList(), listOf("Nothing to archive"))
            val outputFolder = outputFolderDir()
                ?: return@withContext ArchiveOutcome(null, 0, 0, emptyList(), listOf("Default output folder is not available"))
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            val build = buildZip(outputFolder, "Trunk-$stamp", items.map { ArchiveSource(it.path, it.name) })
            val zip = build.file
                ?: return@withContext ArchiveOutcome(null, 0, build.sourceBytes, emptyList(), build.errors.ifEmpty { listOf("Couldn't create the archive") })

            val now = System.currentTimeMillis()
            val trashOutcome = trash.moveToTrash(build.sources.map { it.absolutePath }, origin)
            val errors = build.errors + trashOutcome.errors
            runCatching {
                db.archiveDao().insert(
                    ArchiveEntity(
                        zipPath = zip.absolutePath,
                        sourceRoot = root,
                        periodStart = now,
                        periodEnd = now,
                        periodGranularity = PeriodGranularity.CUSTOM,
                        entryCount = build.sources.size,
                        sourceBytes = build.sourceBytes,
                        zipBytes = build.zipBytes,
                        createdAt = now,
                        jobId = null,
                        verified = true,
                    ),
                )
            }
            runCatching { MediaScannerConnection.scanFile(context, arrayOf(zip.absolutePath), null, null) }
            ArchiveOutcome(
                zipPath = zip.absolutePath,
                zipBytes = build.zipBytes,
                sourceBytes = build.sourceBytes,
                archivedPaths = trashOutcome.movedPaths,
                errors = errors,
            )
        }

    /**
     * Streams [sources] into a temporary ZIP, verifies it by reopening, then renames it to a unique
     * `.zip` in [destDir]. Protected or missing files are skipped and reported in `errors`.
     */
    fun buildZip(destDir: File, baseName: String, sources: List<ArchiveSource>): ZipBuild {
        val errors = ArrayList<String>()
        destDir.mkdirs()
        if (!destDir.isDirectory) {
            return ZipBuild(null, 0, 0, emptyList(), listOf("Couldn't create the output folder"))
        }
        val valid = ArrayList<File>()
        val usedNames = HashSet<String>()
        var sourceBytes = 0L
        val safeBase = sanitizeBaseName(baseName)
        val finalZip = uniqueZipFile(destDir, safeBase)
        val tempZip = File(destDir, ".${finalZip.name}.part")
        tempZip.delete()

        val entries = ArrayList<Pair<String, File>>()
        for (source in sources) {
            val path = SafePaths.normalize(source.path)
            val file = File(path)
            if (!file.isFile) {
                errors.add("${source.fallbackName} is no longer there")
                continue
            }
            if (!SafePaths.isUnderRoot(file.absolutePath, root)) {
                errors.add("${file.name} is outside shared storage")
                continue
            }
            if (preferences.isProtected(file.absolutePath)) {
                errors.add("${file.name} is protected")
                continue
            }
            val relative = runCatching { SafePaths.relativeTo(file.absolutePath, root) }.getOrNull()
            if (relative.isNullOrEmpty()) {
                errors.add("${file.name} is outside shared storage")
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
            entries.add(entryName to file)
        }
        if (entries.isEmpty()) {
            errors.add("No readable files to archive")
            return ZipBuild(null, 0, 0, emptyList(), errors)
        }

        try {
            ZipOutputStream(BufferedOutputStream(FileOutputStream(tempZip), BUFFER_BYTES)).use { zip ->
                zip.setLevel(6)
                for ((entryName, source) in entries) {
                    val entry = ZipEntry(entryName)
                    entry.time = source.lastModified().takeIf { it > 0 } ?: System.currentTimeMillis()
                    zip.putNextEntry(entry)
                    FileInputStream(source).use { input ->
                        val buffer = ByteArray(BUFFER_BYTES)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            zip.write(buffer, 0, read)
                            sourceBytes += read
                        }
                    }
                    zip.closeEntry()
                    valid.add(source)
                }
            }
            verifyZip(tempZip, valid.associate { it.absolutePath to it.length() }.values.toList())
            if (finalZip.exists()) finalZip.delete()
            if (!tempZip.renameTo(finalZip)) throw IOException("Couldn't finish the archive file")
        } catch (error: Exception) {
            runCatching { tempZip.delete() }
            runCatching { finalZip.delete() }
            errors.add(error.message ?: "Couldn't create the archive")
            return ZipBuild(null, 0, sourceBytes, emptyList(), errors)
        }
        return ZipBuild(finalZip, finalZip.length(), sourceBytes, valid, errors)
    }

    /** Lists file entries of a ZIP; returns an empty list when the archive can't be read. */
    suspend fun listEntries(zipPath: String): List<ZipEntryInfo> = withContext(Dispatchers.IO) {
        runCatching {
            ZipFile(File(zipPath)).use { zip ->
                zip.entries().asSequence()
                    .filter { !it.isDirectory }
                    .map { ZipEntryInfo(it.name, it.size, it.compressedSize, it.time) }
                    .toList()
            }
        }.getOrDefault(emptyList())
    }

    /**
     * Extracts [entryNames] (or every entry when null) of the ZIP into
     * `<default output folder>/<zip name without .zip>/`, keeping relative paths and never
     * overwriting an existing file.
     */
    suspend fun extract(zipPath: String, entryNames: Set<String>?): ExtractOutcome = withContext(Dispatchers.IO) {
        val outputFolder = outputFolderDir()
            ?: return@withContext ExtractOutcome(null, 0, 0, listOf("Default output folder is not available"))
        val zipFile = File(SafePaths.normalize(zipPath))
        if (!zipFile.isFile || !SafePaths.isUnderRoot(zipFile.absolutePath, root) || preferences.isProtected(zipFile.absolutePath)) {
            return@withContext ExtractOutcome(null, 0, 0, listOf("Archive is not readable"))
        }
        val destDir = File(outputFolder, zipFile.name.removeSuffix(".zip").ifEmpty { "Archive" })
        destDir.mkdirs()
        if (!destDir.isDirectory) return@withContext ExtractOutcome(null, 0, 0, listOf("Couldn't create the output folder"))
        val errors = ArrayList<String>()
        val extracted = ArrayList<String>()
        var bytes = 0L
        try {
            ZipFile(zipFile).use { zip ->
                for (entry in zip.entries()) {
                    if (entry.isDirectory) continue
                    if (entryNames != null && entry.name !in entryNames) continue
                    val parts = entry.name.replace('\\', '/').split('/')
                        .filter { it.isNotEmpty() && it != "." && it != ".." }
                    if (parts.isEmpty()) {
                        errors.add("Skipped an unsafe entry name")
                        continue
                    }
                    var target = File(destDir, parts.joinToString("/"))
                    if (!SafePaths.isUnderRoot(target.absolutePath, destDir.absolutePath)) {
                        errors.add("Skipped ${entry.name}")
                        continue
                    }
                    if (target.exists()) target = uniqueExtractFile(target)
                    target.parentFile?.mkdirs()
                    zip.getInputStream(entry).use { input ->
                        FileOutputStream(target).use { output ->
                            val buffer = ByteArray(BUFFER_BYTES)
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                output.write(buffer, 0, read)
                                bytes += read
                            }
                        }
                    }
                    extracted.add(target.absolutePath)
                }
            }
        } catch (error: Exception) {
            errors.add(error.message ?: "Couldn't extract the archive")
        }
        if (extracted.isNotEmpty()) {
            runCatching { MediaScannerConnection.scanFile(context, extracted.toTypedArray(), null, null) }
        }
        ExtractOutcome(destDir.absolutePath, extracted.size, bytes, errors)
    }

    private fun uniqueZipFile(dir: File, base: String): File {
        var candidate = File(dir, "$base.zip")
        var counter = 2
        while (candidate.exists()) {
            candidate = File(dir, "$base ($counter).zip")
            counter++
        }
        return candidate
    }

    private fun uniqueExtractFile(original: File): File {
        val parent = original.parentFile
        val name = original.name
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var counter = 1
        var candidate = File(parent, "$base ($counter)$ext")
        while (candidate.exists()) {
            counter++
            candidate = File(parent, "$base ($counter)$ext")
        }
        return candidate
    }

    private fun sanitizeBaseName(name: String): String =
        name.replace('/', '-').replace('\\', '-').trim().ifEmpty { "Archive" }

    private fun sanitizeEntryName(relativePath: String): String {
        val parts = relativePath.split('/', '\\').filter { it.isNotEmpty() && it != "." && it != ".." }
        return parts.joinToString("/").ifEmpty { "file" }
    }

    private fun verifyZip(zipFile: File, expectedSizes: List<Long>) {
        ZipFile(zipFile).use { zip ->
            val entries = zip.entries().asSequence().filter { !it.isDirectory }.toList()
            if (entries.size != expectedSizes.size) throw IOException("Archive verification failed")
            val expected = expectedSizes.sorted()
            val actual = entries.map { it.size }.sorted()
            if (expected != actual) throw IOException("Archive verification failed")
        }
    }

    private companion object {
        const val BUFFER_BYTES = 64 * 1024
    }
}
