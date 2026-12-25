package dev.shreyas.storageauditor.archive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchiveNamesTest {
    @Test fun `sanitize strips traversal, absolute prefixes and empty segments`() {
        assertEquals("DCIM/Camera/a.jpg", ArchiveNames.sanitizeEntry("/DCIM/Camera/a.jpg"))
        assertEquals("etc/passwd", ArchiveNames.sanitizeEntry("../../etc/passwd"))
        assertEquals("a/b/b.txt", ArchiveNames.sanitizeEntry("a\\b\\.\\..\\b.txt"))
        assertEquals("file", ArchiveNames.sanitizeEntry("../.."))
        assertEquals("file", ArchiveNames.sanitizeEntry(""))
    }

    @Test fun `sanitized entry can never escape the destination`() {
        val hostile = listOf("../../evil.sh", "/abs/path", "..\\..\\win.ini", "./../x/../../y")
        hostile.forEach { raw ->
            val clean = ArchiveNames.sanitizeEntry(raw)
            assertTrue("$raw -> $clean", !clean.startsWith("/") && clean.split('/').none { it == ".." })
        }
    }

    @Test fun `uniqueEntry keeps the extension readable and never repeats a name`() {
        val used = mutableSetOf<String>()
        assertEquals("a.txt", ArchiveNames.uniqueEntry(used, "a.txt"))
        assertEquals("a (2).txt", ArchiveNames.uniqueEntry(used, "a.txt"))
        assertEquals("a (3).txt", ArchiveNames.uniqueEntry(used, "a.txt"))
        assertEquals("dir/a.txt", ArchiveNames.uniqueEntry(used, "dir/a.txt"))
        assertEquals("dir/a (2).txt", ArchiveNames.uniqueEntry(used, "dir/a.txt"))
        assertEquals("noext", ArchiveNames.uniqueEntry(used, "noext"))
        assertEquals("noext (2)", ArchiveNames.uniqueEntry(used, "noext"))
        assertEquals("dotfile.hidden", ArchiveNames.uniqueEntry(used, "dotfile.hidden"))
        assertEquals("dotfile (2).hidden", ArchiveNames.uniqueEntry(used, "dotfile.hidden"))
        assertEquals(9, used.size)
    }
}
