package dev.shreyas.storageauditor.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafePathsTest {
    private val root = "/storage/emulated/0"

    @Test fun `isUnderRoot accepts root and descendants`() {
        assertTrue(SafePaths.isUnderRoot(root, root))
        assertTrue(SafePaths.isUnderRoot("$root/DCIM/a.jpg", root))
    }

    @Test fun `isUnderRoot rejects lookalike prefix and traversal`() {
        assertFalse(SafePaths.isUnderRoot("/storage/emulated/0x/DCIM/a", root))
        assertFalse(SafePaths.isUnderRoot("$root/../data/x", root))
    }

    @Test fun `relativeTo returns normalized relative path`() {
        assertEquals("DCIM/a.jpg", SafePaths.relativeTo("$root/DCIM//a.jpg", root))
        assertEquals("", SafePaths.relativeTo(root, root))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `relativeTo rejects paths outside root`() {
        SafePaths.relativeTo("/storage/emulated/0x/a", root)
    }

    @Test fun `excluded prefixes match exact and nested only`() {
        assertTrue(SafePaths.isExcludedRelative("Android/data"))
        assertTrue(SafePaths.isExcludedRelative("Android/data/com.x/f"))
        assertTrue(SafePaths.isExcludedRelative("LOST.DIR/123"))
        assertFalse(SafePaths.isExcludedRelative("Android/data2/x"))
        assertFalse(SafePaths.isExcludedRelative("DCIM/Android/data/x"))
        assertFalse(SafePaths.isExcludedRelative("lost.dir"))
        assertFalse(SafePaths.isExcludedRelative(""))
    }

    @Test fun `own app dir matches only own package`() {
        assertTrue(SafePaths.isOwnAppDir("Android/media/dev.shreyas.storageauditor/.trash/a", "dev.shreyas.storageauditor"))
        assertTrue(SafePaths.isOwnAppDir("Android/media/dev.shreyas.storageauditor", "dev.shreyas.storageauditor"))
        assertFalse(SafePaths.isOwnAppDir("Android/media/com.whatsapp/WhatsApp/Media/a.jpg", "dev.shreyas.storageauditor"))
        assertFalse(SafePaths.isOwnAppDir("Android/media/dev.shreyas.storageauditor2/x", "dev.shreyas.storageauditor"))
    }

    @Test fun `normalize resolves dot segments`() {
        assertEquals("/a/c", SafePaths.normalize("/a/b/../c/"))
        assertEquals("/", SafePaths.normalize("/"))
        assertEquals("/a/b", SafePaths.normalize("//a/./b/"))
    }
}
