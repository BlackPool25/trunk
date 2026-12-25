package dev.shreyas.storageauditor.archive

import android.content.Context
import android.os.Environment
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.trash.TrashManager
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(AndroidJUnit4::class)
class ArchiveManagerTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val root = Environment.getExternalStorageDirectory()
    private val workDir = File(root, "Android/media/${context.packageName}/archive-test-${UUID.randomUUID()}")
    private val prefs = AppPreferences(context)
    private val db = AppDatabase.buildInMemory(context)
    private val manager = ArchiveManager(context, db, TrashManager(context, db), prefs)
    private val originalOutputFolder = prefs.defaultOutputFolder

    @After fun cleanup() {
        prefs.defaultOutputFolder = originalOutputFolder
        workDir.deleteRecursively()
    }

    private fun write(file: File, text: String) {
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { it.write(text.toByteArray()) }
    }

    @Test fun buildZipAndListEntries_roundTripsFilesAndNames() = runBlocking {
        val src = File(workDir, "src")
        write(File(src, "notes.txt"), "hello trunk")
        write(File(src, "photo.jpg"), "not really a jpeg")
        val dest = File(workDir, "out")
        val build = manager.buildZip(dest, "Trunk-test", listOf(ArchiveSource(File(src, "notes.txt").absolutePath, "notes.txt"), ArchiveSource(File(src, "photo.jpg").absolutePath, "photo.jpg")))
        assertNotNull(build.errors.toString(), build.file)
        val zip = build.file!!
        assertTrue(zip.exists())
        assertEquals(2, build.sources.size)
        assertTrue(build.sourceBytes > 0)
        val entries = manager.listEntries(zip.absolutePath)
        assertEquals(2, entries.size)
        assertTrue(entries.any { it.name.endsWith("notes.txt") && it.size == "hello trunk".length.toLong() })
        // A second archive with the same base name gets a unique name instead of overwriting.
        val second = manager.buildZip(dest, "Trunk-test", listOf(ArchiveSource(File(src, "notes.txt").absolutePath, "notes.txt")))
        assertNotNull(second.errors.toString(), second.file)
        assertTrue(second.file!!.name != zip.name)
        assertTrue(zip.exists() && zip.length() > 0)
    }

    @Test fun extract_sanitizesHostilePathsAndKeepsRelativeFolders() = runBlocking {
        assumeTrue("Needs All Files Access to write the extract folder", Environment.isExternalStorageManager())
        val outRelative = "StorageAuditor/TrunkTest-${UUID.randomUUID()}"
        prefs.defaultOutputFolder = outRelative
        val outputDir = File(root, outRelative)
        val hostileZip = File(workDir, "hostile.zip")
        hostileZip.parentFile?.mkdirs()
        ZipOutputStream(FileOutputStream(hostileZip)).use { zip ->
            zip.putNextEntry(ZipEntry("../../evil.txt"))
            zip.write("evil".toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("sub/ok.txt"))
            zip.write("ok".toByteArray())
            zip.closeEntry()
        }
        val outcome = manager.extract(hostileZip.absolutePath, null)
        assertTrue(outcome.errors.toString(), outcome.errors.isEmpty())
        assertEquals(2, outcome.files)
        val destDir = File(outputDir, "hostile")
        assertTrue(File(destDir, "evil.txt").exists())
        assertTrue(File(destDir, "sub/ok.txt").exists())
        assertFalse(File(outputDir.parentFile, "evil.txt").exists())
        assertFalse(File(root, "evil.txt").exists())
        // Extracting again never overwrites: the second copy gets a suffix.
        val again = manager.extract(hostileZip.absolutePath, setOf("sub/ok.txt"))
        assertEquals(1, again.files)
        assertTrue(outcome.errors.toString(), again.errors.isEmpty())
        assertTrue(File(destDir, "sub/ok (1).txt").exists())
        outputDir.deleteRecursively()
    }
}
