package dev.shreyas.storageauditor.scan

import dev.shreyas.storageauditor.model.Category
import dev.shreyas.storageauditor.model.ProtectedKind
import dev.shreyas.storageauditor.model.Source
import dev.shreyas.storageauditor.model.SubSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DirReconcilerTest {
    private fun existing(
        id: Long,
        name: String,
        size: Long = 100,
        alloc: Long = 4096,
        mtime: Long = 1_000,
        category: Category = Category.OTHER,
        source: Source = Source.OTHER,
        subSource: SubSource = SubSource.NONE,
        compressible: Boolean = false,
        protectedKind: ProtectedKind = ProtectedKind.NONE,
        month: Int = 202603,
    ) = ExistingFile(id, name, size, alloc, mtime, category, source, subSource, compressible, protectedKind, month)

    private fun scanned(
        name: String,
        size: Long = 100,
        alloc: Long = 4096,
        mtime: Long = 1_000,
        category: Category = Category.OTHER,
        source: Source = Source.OTHER,
        subSource: SubSource = SubSource.NONE,
        compressible: Boolean = false,
        protectedKind: ProtectedKind = ProtectedKind.NONE,
        month: Int = 202603,
    ) = ScannedFile(
        DirEntry(name, dev.shreyas.storageauditor.model.EntryKind.FILE, size, alloc, mtime, mtime, 0, 1),
        FileClass(category, "bin", source, subSource, compressible, protectedKind, month),
    )

    private fun snapshot(name: String, files: List<ScannedFile> = emptyList(), subdirs: List<String> = emptyList(), readError: Boolean = false) =
        DirSnapshot("/r/$name", "/r", name, files, subdirs, readError)

    @Test fun `new files and subdirs are inserts`() {
        val diff = DirReconciler.diff(emptyList(), emptyList(), snapshot("r", listOf(scanned("a.jpg", category = Category.IMAGE)), listOf("DCIM")))
        assertEquals(1, diff.inserts.size)
        assertEquals(listOf("DCIM"), diff.insertSubdirs)
        assertTrue(diff.updates.isEmpty() && diff.deleteFileIds.isEmpty() && diff.deleteSubdirIds.isEmpty())
    }

    @Test fun `unchanged files produce empty diff`() {
        val diff = DirReconciler.diff(
            listOf(existing(1, "a.jpg", category = Category.IMAGE, compressible = false)),
            listOf(FolderRef(2, "DCIM")),
            snapshot("r", listOf(scanned("a.jpg", category = Category.IMAGE)), listOf("DCIM")),
        )
        assertTrue(diff.inserts.isEmpty() && diff.updates.isEmpty() && diff.deleteFileIds.isEmpty())
        assertTrue(diff.insertSubdirs.isEmpty() && diff.deleteSubdirIds.isEmpty())
    }

    @Test fun `changed size or mtime updates with same id`() {
        val diff = DirReconciler.diff(
            listOf(existing(7, "a.jpg", size = 100, mtime = 1000)),
            emptyList(),
            snapshot("r", listOf(scanned("a.jpg", size = 200, mtime = 1000))),
        )
        assertEquals(1, diff.updates.size)
        assertEquals(7L, diff.updates.single().id)
        assertTrue(diff.inserts.isEmpty())

        val diff2 = DirReconciler.diff(
            listOf(existing(7, "a.jpg", mtime = 1000)),
            emptyList(),
            snapshot("r", listOf(scanned("a.jpg", mtime = 2000))),
        )
        assertEquals(1, diff2.updates.size)
    }

    @Test fun `changed classification updates`() {
        val diff = DirReconciler.diff(
            listOf(existing(3, "a.jpg", source = Source.OTHER)),
            emptyList(),
            snapshot("r", listOf(scanned("a.jpg", source = Source.WHATSAPP_IMAGE, protectedKind = ProtectedKind.WHATSAPP_BACKUP))),
        )
        assertEquals(1, diff.updates.size)
        assertEquals(ProtectedKind.WHATSAPP_BACKUP, diff.updates.single().scanned.fileClass.protectedKind)
    }

    @Test fun `missing file is deleted`() {
        val diff = DirReconciler.diff(
            listOf(existing(1, "keep.jpg"), existing(2, "gone.jpg")),
            emptyList(),
            snapshot("r", listOf(scanned("keep.jpg"))),
        )
        assertEquals(listOf(2L), diff.deleteFileIds)
    }

    @Test fun `changed subdir set inserts and deletes folders`() {
        val diff = DirReconciler.diff(
            emptyList(),
            listOf(FolderRef(10, "Old"), FolderRef(11, "Keep")),
            snapshot("r", subdirs = listOf("Keep", "New")),
        )
        assertEquals(listOf("New"), diff.insertSubdirs)
        assertEquals(listOf(10L), diff.deleteSubdirIds)
    }

    @Test fun `read error snapshot deletes nothing and inserts nothing`() {
        val diff = DirReconciler.diff(
            listOf(existing(1, "a.jpg")),
            listOf(FolderRef(2, "DCIM")),
            snapshot("r", files = emptyList(), subdirs = emptyList(), readError = true),
        )
        assertTrue(diff.inserts.isEmpty() && diff.updates.isEmpty() && diff.deleteFileIds.isEmpty())
        assertTrue(diff.insertSubdirs.isEmpty() && diff.deleteSubdirIds.isEmpty())
    }
}
