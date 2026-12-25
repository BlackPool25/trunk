package dev.shreyas.storageauditor.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.data.db.FileEntity
import dev.shreyas.storageauditor.data.db.FolderEntity
import dev.shreyas.storageauditor.data.db.ReclaimEntity
import dev.shreyas.storageauditor.data.db.ScanEntity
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
class StatsRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: StatsRepository

    @Before fun setUp() {
        db = AppDatabase.buildInMemory(ApplicationProvider.getApplicationContext<Context>())
        repo = StatsRepository(db)
    }

    @After fun tearDown() {
        db.close()
    }

    private fun file(folderId: Long, path: String, alloc: Long, category: Category) = FileEntity(
        folderId = folderId, name = path.substringAfterLast('/'), path = path, size = alloc, alloc = alloc,
        mtime = 1_000, ctime = 1_000, inode = 0, category = category, ext = "bin", source = Source.OTHER,
        subSource = SubSource.NONE, compressible = false, protectedKind = ProtectedKind.NONE, month = 202603,
    )

    @Test fun exposesAggregatesLatestScanAndFreedTotals() = runBlocking {
        val rootId = db.folderDao().insert(FolderEntity(path = "/r", name = "r", alloc = 400))
        val big = db.folderDao().insert(FolderEntity(path = "/r/Big", name = "Big", parentId = rootId, alloc = 300))
        val small = db.folderDao().insert(FolderEntity(path = "/r/Small", name = "Small", parentId = rootId, alloc = 100))
        db.fileDao().insertAll(
            listOf(
                file(big, "/r/Big/a.jpg", 200, Category.IMAGE),
                file(big, "/r/Big/b.jpg", 100, Category.IMAGE),
                file(small, "/r/Small/c.mp4", 100, Category.VIDEO),
            ),
        )
        db.scanDao().insert(ScanEntity(startedAt = 10, finishedAt = 20, files = 3, dirs = 3, bytes = 400, complete = true))
        db.reclaimDao().insert(ReclaimEntity(ts = 5, bytes = 128, kind = ReclaimKind.TRASH_PURGE))

        val categories = repo.observeByCategory().first().associateBy { it.category }
        assertEquals(300L, categories.getValue(Category.IMAGE).alloc)
        assertEquals(2, categories.getValue(Category.IMAGE).count)
        assertEquals(100L, categories.getValue(Category.VIDEO).alloc)
        assertEquals(listOf("Big", "Small"), repo.observeTopFolders(2).first().map { it.name })
        assertEquals(3, repo.observeLatestScan().first()!!.files)
        assertEquals(400L, repo.observeTotalAlloc().first())
        assertEquals(128L, repo.observeTotalFreed().first())
        assertEquals(3, repo.fileCount())
        assertTrue(repo.dbSizeBytes() > 0L)
    }
}
