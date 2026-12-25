package dev.shreyas.storageauditor.trash

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.nio.file.Files

class UniqueRestoreFileTest {
    @Test fun `restore name avoids overwriting existing files`() {
        val dir = Files.createTempDirectory("trunk-restore").toFile()
        try {
            val original = File(dir, "photo.jpg")
            assertEquals(original, TrashManager.uniqueRestoreFile(original))
            original.writeText("existing")
            val first = TrashManager.uniqueRestoreFile(original)
            assertEquals("photo (restored).jpg", first.name)
            first.writeText("second")
            val second = TrashManager.uniqueRestoreFile(original)
            assertEquals("photo (restored 2).jpg", second.name)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun `name without extension still gets a unique suffix`() {
        val dir = Files.createTempDirectory("trunk-restore").toFile()
        try {
            val original = File(dir, "notes")
            original.writeText("x")
            val restored = TrashManager.uniqueRestoreFile(original)
            assertEquals("notes (restored)", restored.name)
        } finally {
            dir.deleteRecursively()
        }
    }
}
