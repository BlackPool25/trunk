package dev.shreyas.storageauditor.scan

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.shreyas.storageauditor.data.db.AppDatabase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ScanCoordinatorTest {
    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var root: File
    private lateinit var coordinator: ScanCoordinator

    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext<Context>()
        db = AppDatabase.buildInMemory(context)
        root = File(context.cacheDir, "scan-test-${UUID.randomUUID()}").apply { mkdirs() }
        coordinator = newCoordinator(AndroidStatProvider())
    }

    @After fun tearDown() {
        db.close()
        root.deleteRecursively()
    }

    private fun newCoordinator(provider: StatProvider, limits: BatchLimits = BatchLimits()) = ScanCoordinator(
        db = db,
        statProvider = provider,
        root = root.absolutePath,
        workers = 3,
        freeSpaceProvider = { 100L to 200L },
        limits = limits,
        appPackage = context.packageName,
    )

    private fun seed(relative: String, bytes: Int) {
        val file = File(root, relative)
        file.parentFile?.mkdirs()
        file.writeBytes(ByteArray(bytes) { it.toByte() })
    }

    private fun seedDefaultTree() {
        seed("a.txt", 100)
        seed("DCIM/photo.jpg", 5000)
        seed("DCIM/sub/clip.mp4", 300)
        seed(".hidden", 1)
        seed("Android/data/skip.bin", 1000)
    }

    @Test fun firstScanIndexesNestedTreeWithRollups() = runBlocking {
        seedDefaultTree()
        val result = coordinator.scan()
        assertTrue(result.complete)
        assertEquals(4, result.stats.filesInserted)
        assertEquals(4, db.fileDao().count())
        assertEquals(100L, db.scanDao().latest()!!.freeBytes)
        assertEquals(200L, db.scanDao().latest()!!.totalBytes)
        assertTrue(db.scanDao().latest()!!.complete)
        val rootFolder = db.folderDao().findByPath(root.absolutePath)!!
        assertEquals(db.fileDao().totalAlloc(), rootFolder.alloc)
        assertEquals(4, rootFolder.fileCount)
        val names = db.fileDao().existingInFolder(rootFolder.id).map { it.name }
        assertTrue(names.containsAll(listOf("a.txt", ".hidden")))
        assertTrue(db.fileDao().existingInFolder(rootFolder.id).none { it.name == "skip.bin" })
        assertEquals(ScanPhase.DONE, coordinator.progress.value?.phase)
        assertEquals(4, coordinator.progress.value?.filesSeen)
    }

    @Test fun rescanWithoutChangesPerformsNoFileRowWrites() = runBlocking {
        seedDefaultTree()
        coordinator.scan()
        val second = coordinator.scan()
        assertTrue(second.complete)
        assertEquals(0, second.stats.filesInserted)
        assertEquals(0, second.stats.filesUpdated)
        assertEquals(0, second.stats.filesDeleted)
        assertEquals(4, db.fileDao().count())
        assertEquals(2, db.scanDao().latest()!!.id)
    }

    @Test fun modifiedFileProducesOneUpdate() = runBlocking {
        seedDefaultTree()
        coordinator.scan()
        val file = File(root, "a.txt")
        val oldMtime = file.lastModified()
        file.writeBytes(ByteArray(110) { it.toByte() })
        file.setLastModified(oldMtime + 5000)
        val result = coordinator.scan()
        assertEquals(0, result.stats.filesInserted)
        assertEquals(1, result.stats.filesUpdated)
        assertEquals(0, result.stats.filesDeleted)
        assertEquals(4, db.fileDao().count())
    }

    @Test fun deletedFolderRemovesSubtree() = runBlocking {
        seedDefaultTree()
        coordinator.scan()
        File(root, "DCIM").deleteRecursively()
        val result = coordinator.scan()
        assertTrue(result.complete)
        assertEquals(2, result.stats.filesDeleted)
        assertTrue(result.stats.foldersDeleted >= 2)
        assertEquals(null, db.folderDao().findByPath("${root.absolutePath}/DCIM"))
        assertEquals(null, db.folderDao().findByPath("${root.absolutePath}/DCIM/sub"))
        assertEquals(2, db.fileDao().count())
        val rootFolder = db.folderDao().findByPath(root.absolutePath)!!
        assertEquals(db.fileDao().totalAlloc(), rootFolder.alloc)
    }

    @Test fun ownAppDirectoryIsExcludedFromScan() = runBlocking {
        seed("Android/media/${context.packageName}/.trash/trashed.bin", 50)
        seed("Android/media/com.example.other/cache/item.bin", 20)
        val result = coordinator.scan()
        assertTrue(result.complete)
        assertEquals(1, result.stats.filesInserted)
        val rootFolder = db.folderDao().findByPath(root.absolutePath)!!
        val names = db.fileDao().existingInFolder(rootFolder.id).map { it.name }
        assertTrue(names.none { it == "trashed.bin" })
        val allPaths = root.walkTopDown().filter { it.isFile }.map { it.name }.toList()
        assertTrue(allPaths.contains("trashed.bin"))
    }

    @Test fun unreadableRootFailsScanAndMarksIncomplete() = runBlocking {
        val missing = File(context.cacheDir, "missing-${UUID.randomUUID()}").absolutePath
        val missingCoordinator = ScanCoordinator(
            db = db,
            statProvider = AndroidStatProvider(),
            root = missing,
            workers = 2,
            freeSpaceProvider = { 0L to 0L },
            appPackage = context.packageName,
        )
        val result = missingCoordinator.scan()
        assertFalse(result.complete)
        assertTrue(result.error?.contains("not readable") == true)
        val latest = db.scanDao().latest()!!
        assertFalse(latest.complete)
    }

    @Test fun cancelledScanIsMarkedIncompleteAndKeepsWrittenRows() = runBlocking {
        seed("a/f.txt", 10)
        seed("b/f.txt", 10)
        seed("gate/f.bin", 10)
        val gateEntered = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        val delegate = AndroidStatProvider()
        val gated = object : StatProvider {
            override fun list(dirPath: String): List<String>? = delegate.list(dirPath)
            override fun lstat(path: String): RawStat? {
                if (path.endsWith("gate/f.bin")) {
                    gateEntered.complete(Unit)
                    runBlocking { gate.await() }
                }
                return delegate.lstat(path)
            }
        }
        val gatedCoordinator = newCoordinator(gated, BatchLimits(maxDirsPerBatch = 2, maxFilesPerBatch = 100))
        val job = async(Dispatchers.IO) { gatedCoordinator.scan() }
        withTimeout(10_000) { gateEntered.await() }
        withTimeout(10_000) {
            while (db.fileDao().count() == 0) delay(20)
        }
        job.cancel()
        gate.complete(Unit)
        runCatching { job.await() }
        val latest = db.scanDao().latest()!!
        assertFalse(latest.complete)
        assertTrue(db.fileDao().count() > 0)
        val next = newCoordinator(AndroidStatProvider()).scan()
        assertTrue(next.complete)
        assertTrue(db.scanDao().latest()!!.complete)
    }
}
