package dev.shreyas.storageauditor.trash

import android.content.Context
import android.os.Environment
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.data.db.AppDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class TrashManagerTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val root = Environment.getExternalStorageDirectory()
    private val prefs = AppPreferences(context)
    private val db = AppDatabase.buildInMemory(context)
    private val trash = TrashManager(context, db)
    private val testDir = File(root, "Download/TrunkTrashTest-${UUID.randomUUID()}")
    private val originalRetention = prefs.retentionDays

    @After fun cleanup() {
        prefs.retentionDays = originalRetention
        prefs.unprotectFolder(testDir.absolutePath)
        testDir.deleteRecursively()
    }

    @Test fun moveRestorePurge_roundTripsAndCountsReclaimedBytes() = runBlocking {
        assumeTrue("Needs All Files Access to create files in Download", Environment.isExternalStorageManager())
        testDir.mkdirs()
        val file = File(testDir, "note.txt")
        file.writeText("trunk trash test")
        val size = file.length()

        val move = trash.moveToTrash(listOf(file.absolutePath))
        assertEquals(move.errors.toString(), 1, move.movedCount)
        assertFalse(file.exists())
        val row = db.trashDao().active().single()
        assertEquals(file.absolutePath, row.originalPath)
        // Retention follows the Setting at the time of trashing (7 days).
        prefs.retentionDays = 7
        val file2 = File(testDir, "note2.txt")
        file2.writeText("seven days")
        val move2 = trash.moveToTrash(listOf(file2.absolutePath))
        val row2 = db.trashDao().findById(move2.movedIds.single())!!
        assertEquals(7L * 24 * 60 * 60 * 1000, row2.expiresAt - row2.deletedAt)

        assertTrue(trash.restore(row.id))
        assertTrue(file.exists())
        assertEquals("trunk trash test", file.readText())
        assertEquals(1, db.trashDao().active().size) // restored row leaves the active list

        val freed = trash.purge(row2.id)
        assertEquals(size, freed)
        assertFalse(file2.exists())
        assertEquals(freed, db.reclaimDao().observeTotalFreed().first())
    }

    @Test fun protectedFolder_blocksTrashUntilUnprotected() = runBlocking {
        assumeTrue("Needs All Files Access to create files in Download", Environment.isExternalStorageManager())
        testDir.mkdirs()
        val file = File(testDir, "keep.txt")
        file.writeText("keep me")
        prefs.protectFolder(testDir.absolutePath)
        val blocked = trash.moveToTrash(listOf(file.absolutePath))
        assertEquals(0, blocked.movedCount)
        assertTrue(blocked.errors.single().contains("protected"))
        assertTrue(file.exists())
        prefs.unprotectFolder(testDir.absolutePath)
        val allowed = trash.moveToTrash(listOf(file.absolutePath))
        assertEquals(1, allowed.movedCount)
        assertFalse(file.exists())
        assertTrue(trash.restore(allowed.movedIds.single()))
        assertTrue(file.exists())
    }

    @Test fun uniqueRestoreFile_neverOverwritesExistingFile() {
        val dir = File(context.cacheDir, "restore-${UUID.randomUUID()}").apply { mkdirs() }
        try {
            val original = File(dir, "photo.jpg")
            original.writeText("existing")
            val restored = TrashManager.uniqueRestoreFile(original)
            assertEquals("photo (restored).jpg", restored.name)
            restored.writeText("second")
            val third = TrashManager.uniqueRestoreFile(original)
            assertEquals("photo (restored 2).jpg", third.name)
        } finally {
            dir.deleteRecursively()
        }
    }
}
