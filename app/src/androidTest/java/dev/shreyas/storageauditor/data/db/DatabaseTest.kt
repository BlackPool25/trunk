package dev.shreyas.storageauditor.data.db

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.shreyas.storageauditor.model.Category
import dev.shreyas.storageauditor.model.ProtectedKind
import dev.shreyas.storageauditor.model.ReclaimKind
import dev.shreyas.storageauditor.model.Source
import dev.shreyas.storageauditor.model.SubSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseTest {
    private lateinit var db: AppDatabase

    @Before fun setUp() {
        db = AppDatabase.buildInMemory(ApplicationProvider.getApplicationContext<Context>())
    }

    @After fun tearDown() {
        db.close()
    }

    private fun folder(path: String, parentId: Long? = null, name: String = path.substringAfterLast('/')) =
        FolderEntity(parentId = parentId, path = path, name = name)

    private fun file(folderId: Long, name: String, alloc: Long, category: Category = Category.IMAGE) = FileEntity(
        folderId = folderId,
        name = name,
        path = "/r/$name",
        size = alloc,
        alloc = alloc,
        mtime = 1_000,
        ctime = 1_000,
        inode = 5,
        category = category,
        ext = name.substringAfterLast('.'),
        source = Source.OTHER,
        subSource = SubSource.NONE,
        compressible = false,
        protectedKind = ProtectedKind.NONE,
        month = 202603,
    )

    @Test fun insertAndReadBackFolderAndFile() = runBlocking {
        val folderId = db.folderDao().insert(folder("/r"))
        db.fileDao().insertAll(listOf(file(folderId, "a.jpg", 10)))
        val rows = db.fileDao().existingInFolder(folderId)
        assertEquals(1, rows.size)
        assertEquals(Category.IMAGE, rows.single().category)
        assertEquals(202603, rows.single().month)
        assertEquals(SubSource.NONE, rows.single().subSource)
        assertEquals(ProtectedKind.NONE, rows.single().protectedKind)
    }

    @Test(expected = SQLiteConstraintException::class)
    fun uniquePathConstraintFails() = runBlocking {
        val folderId = db.folderDao().insert(folder("/r"))
        db.fileDao().insertAll(listOf(file(folderId, "a.jpg", 10), file(folderId, "a.jpg", 20)))
    }

    @Test fun foreignKeyCascadeDeletesFilesHashesAndSignatures() = runBlocking {
        val folderId = db.folderDao().insert(folder("/r"))
        val fileId = db.fileDao().insertAll(listOf(file(folderId, "a.jpg", 10))).single()
        val sqlite = db.openHelper.writableDatabase
        sqlite.execSQL("INSERT INTO hashes (file_id, algo, size, mtime) VALUES ($fileId, 1, 10, 1000)")
        sqlite.execSQL(
            "INSERT INTO image_signatures (file_id, size, mtime, dhash, phash, sharpness, global_sharpness, " +
                "exposure, contrast, quality, width, height, scan_batch) " +
                "VALUES ($fileId, 10, 1000, 42, 7, 0.62, 0.5, 0.8, 0.2, 71.5, 10, 10, 1)",
        )
        db.folderDao().deleteById(folderId)
        assertEquals(0, db.fileDao().count())
        assertEquals(0, countRows("hashes"))
        assertEquals(0, countRows("image_signatures"))
    }

    @Test fun categoryAggregateQuerySumsAllocAndCounts() = runBlocking {
        val folderId = db.folderDao().insert(folder("/r"))
        db.fileDao().insertAll(
            listOf(
                file(folderId, "a.jpg", 10),
                file(folderId, "b.jpg", 20),
                file(folderId, "c.mp4", 5, Category.VIDEO),
            ),
        )
        val result = db.fileDao().observeByCategory().first().associateBy { it.category }
        assertEquals(Category.IMAGE, result.getValue(Category.IMAGE).category)
        assertEquals(30L, result.getValue(Category.IMAGE).alloc)
        assertEquals(2, result.getValue(Category.IMAGE).count)
        assertEquals(5L, result.getValue(Category.VIDEO).alloc)
        assertEquals(1, result.getValue(Category.VIDEO).count)
    }

    @Test fun observeTopFoldersOrdersByAllocDesc() = runBlocking {
        val rootId = db.folderDao().insert(FolderEntity(path = "/r", name = "r", alloc = 560))
        db.folderDao().insertAll(
            listOf(
                FolderEntity(path = "/r/big", name = "big", parentId = rootId, alloc = 500),
                FolderEntity(path = "/r/small", name = "small", parentId = rootId, alloc = 10),
            ),
        )
        val top = db.folderDao().observeTopFolders(2).first()
        assertEquals(listOf("big", "small"), top.map { it.name })
    }

    @Test fun reclaimTotalFreedSumsBytes() = runBlocking {
        db.reclaimDao().insert(ReclaimEntity(ts = 1, bytes = 100, kind = ReclaimKind.TRASH_PURGE))
        db.reclaimDao().insert(ReclaimEntity(ts = 2, bytes = 250, kind = ReclaimKind.VERIFIED_ORIGINALS_PURGE))
        assertEquals(350L, db.reclaimDao().observeTotalFreed().first())
        assertEquals(2, db.reclaimDao().observeAll().first().size)
    }

    @Test fun scanLatestReturnsLastInserted() = runBlocking {
        val first = db.scanDao().insert(ScanEntity(startedAt = 10))
        db.scanDao().insert(ScanEntity(startedAt = 20))
        db.scanDao().finish(first, 30, 5, 2, 100, 50, 200, 4, 20, true)
        assertTrue(db.scanDao().latest()!!.startedAt == 20L)
    }

    private fun countRows(table: String): Int {
        db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM $table").use { cursor ->
            cursor.moveToFirst()
            return cursor.getInt(0)
        }
    }
}
