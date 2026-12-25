package dev.shreyas.storageauditor.clean

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoPicksTest {
    @Test fun `guard disabled means no recent files`() {
        assertFalse(PhotoPicks.isRecent(1000L, 0L))
        assertTrue(PhotoPicks.defaultKeepExtras(listOf(1L to 1000L, 2L to 2000L), keeperId = 1L, cutoff = 0L).isEmpty())
    }

    @Test fun `zero or unknown mtime is never treated as recent`() {
        assertFalse(PhotoPicks.isRecent(0L, 500L))
        assertFalse(PhotoPicks.isRecent(-1L, 500L))
        assertTrue(PhotoPicks.isRecent(500L, 500L))
    }

    @Test fun `recent non-keepers are kept by default and the keeper is never included`() {
        val files = listOf(
            1L to 100L,   // old keeper
            2L to 900L,   // recent extra -> kept by default
            3L to 200L,   // old extra -> ticked for Trash
            4L to 1000L,  // recent extra -> kept by default
        )
        assertEquals(setOf(2L, 4L), PhotoPicks.defaultKeepExtras(files, keeperId = 1L, cutoff = 800L))
        // If the recent file itself is the keeper, it is not marked as an "extra".
        assertEquals(setOf(4L), PhotoPicks.defaultKeepExtras(files, keeperId = 2L, cutoff = 800L))
    }
}
