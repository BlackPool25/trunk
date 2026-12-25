package dev.shreyas.storageauditor.scan

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.model.Category
import dev.shreyas.storageauditor.model.EntryKind
import dev.shreyas.storageauditor.model.ProtectedKind
import dev.shreyas.storageauditor.model.Source
import dev.shreyas.storageauditor.model.SubSource
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScanDatabaseWriterTest {
    private lateinit var db: AppDatabase
    private lateinit var writer: ScanDatabaseWriter

    @Before fun setUp() {
        db = AppDatabase.buildInMemory(ApplicationProvider.getApplicationContext<Context>())
        writer = ScanDatabaseWriter(db)
    }

    @After fun tearDown() {
        db.close()
    }

    private fun scanned(
        name: String,
        alloc: Long,
        category: Category = Category.OTHER,
        mtime: Long = 1_000,
        source: Source = Source.OTHER,
    ): ScannedFile = ScannedFile(
        DirEntry(name, EntryKind.FILE, alloc, alloc, mtime, mtime, 0, 1),
        FileClass(category, name.substringAfterLast('.'), source, SubSource.NONE, false, ProtectedKind.NONE, 202603),
    )

    private fun snapshot(
        dir: String,
        parent: String?,
        name: String,
        files: List<ScannedFile> = emptyList(),
        subdirs: List<String> = emptyList(),
        readError: Boolean = false,
    ) = DirSnapshot(dir, parent, name, files, subdirs, readError)

    private suspend fun seedTree(): Pair<Long, MutableMap<String, Long>> {
        val rootId = writer.ensureRoot("/r", "r")
        val ids = mutableMapOf("/r" to rootId)
        writer.writeBatch(
            listOf(
                snapshot("/r", null, "r", listOf(scanned("a.jpg", 4096), scanned("b.txt", 8192)), listOf("DCIM")),
                snapshot("/r/DCIM", "/r", "DCIM", listOf(scanned("photo.jpg", 4096, Category.IMAGE))),
            ),
            ids,
        )
        writer.rollup()
        return rootId to ids
    }

    @Test fun firstWriteInsertsFoldersFilesAndRollups() = runBlocking {
        val (_, ids) = seedTree()
        assertEquals(3, db.fileDao().count())
        assertEquals(2, ids.size)
        val root = db.folderDao().findByPath("/r")!!
        assertEquals(16384L, root.alloc)
        assertEquals(12288L, root.ownAlloc)
        assertEquals(3, root.fileCount)
        assertEquals(2, root.directFileCount)
        assertEquals(1, root.childDirCount)
        val dcim = db.folderDao().findByPath("/r/DCIM")!!
        assertEquals(4096L, dcim.alloc)
        assertEquals(1, dcim.fileCount)
        assertEquals(0, dcim.childDirCount)
        assertEquals(root.id, dcim.parentId)
    }

    @Test fun secondIdenticalWritePerformsZeroWrites() = runBlocking {
        val (_, _) = seedTree()
        val root = db.folderDao().findByPath("/r")!!
        val ids = mutableMapOf("/r" to root.id)
        val counters = writer.writeBatch(
            listOf(
                snapshot("/r", null, "r", listOf(scanned("a.jpg", 4096), scanned("b.txt", 8192)), listOf("DCIM")),
                snapshot("/r/DCIM", "/r", "DCIM", listOf(scanned("photo.jpg", 4096, Category.IMAGE))),
            ),
            ids,
        )
        assertEquals(ScanDatabaseWriter.WriteCounters(), counters)
        assertEquals(0, writer.rollup())
    }

    @Test fun changedFileUpdatesAndMissingFileDeletes() = runBlocking {
        val (rootId, _) = seedTree()
        val ids = mutableMapOf("/r" to rootId)
        val counters = writer.writeBatch(
            listOf(
                snapshot("/r", null, "r", listOf(scanned("b.txt", 16384, mtime = 5000)), listOf("DCIM")),
                snapshot("/r/DCIM", "/r", "DCIM", listOf(scanned("photo.jpg", 4096, Category.IMAGE))),
            ),
            ids,
        )
        assertEquals(0, counters.filesInserted)
        assertEquals(1, counters.filesUpdated)
        assertEquals(1, counters.filesDeleted)
        assertTrue(writer.rollup() >= 1)
        assertEquals(2, db.fileDao().count())
        val root = db.folderDao().findByPath("/r")!!
        assertEquals(16384L + 4096L, root.alloc)
        assertEquals(2, root.fileCount)
    }

    @Test fun missingSubfolderDeletesWholeSubtreeAndHashesCascade() = runBlocking {
        val (rootId, _) = seedTree()
        val dcim = db.folderDao().findByPath("/r/DCIM")!!
        val dcimFiles = db.fileDao().existingInFolder(dcim.id)
        assertEquals(1, dcimFiles.size)
        val sqlite = db.openHelper.writableDatabase
        sqlite.execSQL("INSERT INTO hashes (file_id, algo, size, mtime) VALUES (${dcimFiles.single().id}, 1, 4096, 1000)")

        val ids = mutableMapOf("/r" to rootId)
        val counters = writer.writeBatch(
            listOf(snapshot("/r", null, "r", listOf(scanned("a.jpg", 4096), scanned("b.txt", 8192)), emptyList())),
            ids,
        )
        assertEquals(1, counters.foldersDeleted)
        assertNull(db.folderDao().findByPath("/r/DCIM"))
        assertEquals(2, db.fileDao().count())
        assertEquals(0, countRows("hashes"))
        assertEquals(setOf("/r"), ids.keys)
    }

    @Test fun rootAndChildInSeparateBatchesResolveFolderIds() = runBlocking {
        val rootId = writer.ensureRoot("/r", "r")
        val ids = mutableMapOf("/r" to rootId)
        val first = writer.writeBatch(
            listOf(snapshot("/r", null, "r", listOf(scanned("a.jpg", 4096)), listOf("DCIM"))),
            ids,
        )
        val second = writer.writeBatch(
            listOf(snapshot("/r/DCIM", "/r", "DCIM", listOf(scanned("p.jpg", 2048, Category.IMAGE)))),
            ids,
        )
        assertEquals(1, first.foldersInserted)
        assertEquals(1, second.filesInserted)
        assertEquals(2, ids.size)
        assertEquals(2, writer.rollup())
        val dcim = db.folderDao().findByPath("/r/DCIM")!!
        assertEquals(rootId, dcim.parentId)
        assertEquals(2048L, dcim.alloc)
        val root = db.folderDao().findByPath("/r")!!
        assertEquals(6144L, root.alloc)
        assertEquals(2, root.fileCount)
    }

    @Test fun readErrorSnapshotLeavesRowsUntouched() = runBlocking {
        val (rootId, _) = seedTree()
        val ids = mutableMapOf("/r" to rootId)
        val counters = writer.writeBatch(listOf(snapshot("/r", null, "r", readError = true)), ids)
        assertEquals(ScanDatabaseWriter.WriteCounters(), counters)
        assertEquals(3, db.fileDao().count())
        assertNotNull(db.folderDao().findByPath("/r/DCIM"))
    }

    private fun countRows(table: String): Int {
        db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM $table").use { cursor ->
            cursor.moveToFirst()
            return cursor.getInt(0)
        }
    }
}
