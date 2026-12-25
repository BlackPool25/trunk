package dev.shreyas.storageauditor.scan

import dev.shreyas.storageauditor.core.SafePaths
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ScanWalkerTest {
    @Rule @JvmField val tmp = TemporaryFolder()

    private fun file(path: String, content: String = "x") {
        val f = File(tmp.root, path)
        f.parentFile?.mkdirs()
        f.writeText(content)
    }

    private fun walk(provider: StatProvider = LocalFileStatProvider(), excluded: (String) -> Boolean = { SafePaths.isExcludedRelative(it) }): List<DirSnapshot> =
        runBlocking(Dispatchers.Default) { ScanWalker(provider, tmp.root.absolutePath, workers = 3, excluded = excluded).snapshots().toList() }

    @Test fun `walk emits one snapshot per directory parent before child`() {
        file("a/one.txt"); file("a/sub/two.txt"); file("b/three.txt")
        val snapshots = walk()
        val byRelative = snapshots.associateBy { SafePaths.relativeTo(it.dirPath, tmp.root.absolutePath) }
        assertEquals(setOf("", "a", "a/sub", "b"), byRelative.keys)
        assertEquals("", byRelative["a"]!!.parentPath?.let { SafePaths.relativeTo(it, tmp.root.absolutePath) })
        val order = snapshots.map { SafePaths.relativeTo(it.dirPath, tmp.root.absolutePath) }
        assertTrue(order.indexOf("") < order.indexOf("a"))
        assertTrue(order.indexOf("a") < order.indexOf("a/sub"))
    }

    @Test fun `excluded directories are pruned`() {
        file("Android/data/x.bin"); file("Android/data2/keep.jpg"); file("LOST.DIR/123")
        val snapshots = walk()
        val relatives = snapshots.map { SafePaths.relativeTo(it.dirPath, tmp.root.absolutePath) }
        assertTrue(relatives.none { it == "Android/data" || it.startsWith("Android/data/") })
        assertTrue(relatives.none { it == "LOST.DIR" })
        assertTrue(relatives.contains("Android/data2"))
        val allFiles = snapshots.flatMap { it.files }.map { it.entry.name }
        assertTrue(allFiles.none { it == "x.bin" || it == "123" })
        assertTrue(allFiles.contains("keep.jpg"))
        val androidSnapshot = snapshots.first { it.name == "Android" }
        assertEquals(listOf("data2"), androidSnapshot.subdirs)
    }

    @Test fun `custom excluded predicate prunes own app dir`() {
        file("Android/media/dev.shreyas.storageauditor/.trash/x.bin")
        file("Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/p.jpg")
        val excluded: (String) -> Boolean = { rel ->
            SafePaths.isExcludedRelative(rel) || SafePaths.isOwnAppDir(rel, "dev.shreyas.storageauditor")
        }
        val snapshots = walk(excluded = excluded)
        val allPaths = snapshots.flatMap { s -> s.files.map { "${SafePaths.relativeTo(s.dirPath, tmp.root.absolutePath)}:${it.entry.name}" } }
        assertTrue(allPaths.none { it.contains("trash") || it.contains("x.bin") })
        assertTrue(allPaths.any { it.contains("p.jpg") })
        assertTrue(snapshots.none { it.dirPath.contains(".trash") })
    }

    @Test fun `symlinks are skipped without aborting directory`() {
        file("real.jpg")
        val fake = FakeStatProvider(LocalFileStatProvider()).apply { symlinkSuffixes.add("link.jpg") }
        val snapshots = walk(fake)
        val root = snapshots.first { it.parentPath == null }
        assertEquals(listOf("real.jpg"), root.files.map { it.entry.name })
        assertTrue(!root.readError)
    }

    @Test fun `files are classified and hidden files included`() {
        file(".nomedia"); file("PHOTO.JPG")
        val root = walk().first { it.parentPath == null }
        val names = root.files.map { it.entry.name }.toSet()
        assertEquals(setOf(".nomedia", "PHOTO.JPG"), names)
        val photo = root.files.first { it.entry.name == "PHOTO.JPG" }
        assertEquals("jpg", photo.fileClass.ext)
    }

    @Test fun `unreadable directory yields readError snapshot`() {
        file("secret/hidden.jpg"); file("open/visible.txt")
        val fake = FakeStatProvider(LocalFileStatProvider()).apply { unreadableDirSuffixes.add("/secret") }
        val snapshots = walk(fake)
        val secret = snapshots.first { it.name == "secret" }
        assertTrue(secret.readError)
        assertTrue(secret.files.isEmpty())
        assertTrue(secret.subdirs.isEmpty())
        // Non-error sibling still scanned.
        assertTrue(snapshots.any { it.name == "open" && it.files.any { f -> f.entry.name == "visible.txt" } })
    }

    @Test fun `default workers is between three and eight`() {
        val workers = ScanWalker.defaultWorkers()
        assertTrue(workers in 3..8)
    }

    @Test fun `unresolved entries are recorded instead of dropped`() {
        file("real.jpg"); file("busy.jpg")
        val fake = FakeStatProvider(LocalFileStatProvider()).apply { lstatMissingSuffixes.add("busy.jpg") }
        val root = walk(fake).first { it.parentPath == null }
        assertEquals(listOf("real.jpg"), root.files.map { it.entry.name })
        assertEquals(setOf("busy.jpg"), root.unresolvedNames)
    }

    @Test fun `wide tree with blocked consumer does not deadlock`() {
        repeat(320) { index -> file("dir%03d/child.txt".format(index)) }
        val snapshots = runBlocking(Dispatchers.Default) {
            withTimeout(20_000) {
                ScanWalker(LocalFileStatProvider(), tmp.root.absolutePath, workers = 3).snapshots().toList()
            }
        }
        assertEquals(321, snapshots.size)
        assertEquals(320, snapshots.count { it.parentPath != null })
    }

    @Test fun `missing root yields readError root snapshot`() {
        val missing = File(tmp.root, "does-not-exist").absolutePath
        val snapshots = runBlocking { ScanWalker(LocalFileStatProvider(), missing, workers = 2).snapshots().toList() }
        assertEquals(1, snapshots.size)
        assertTrue(snapshots.first().readError)
        assertNotNull(snapshots.first().dirPath)
    }
}
