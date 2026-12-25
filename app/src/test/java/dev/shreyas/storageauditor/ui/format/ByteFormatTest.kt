package dev.shreyas.storageauditor.ui.format

import org.junit.Assert.assertEquals
import org.junit.Test

class ByteFormatTest {
    @Test fun formatsBytes() {
        assertEquals("0 B", ByteFormat.format(0))
        assertEquals("1023 B", ByteFormat.format(1023))
        assertEquals("1.0 KB", ByteFormat.format(1024))
        assertEquals("1.5 KB", ByteFormat.format(1536))
        assertEquals("1.0 MB", ByteFormat.format(1048576))
        assertEquals("1.4 GB", ByteFormat.format(1_500_000_000))
    }

    @Test fun formatsRelativeAndDuration() {
        assertEquals("just now", TimeFormat.relative(59_000))
        assertEquals("2 min ago", TimeFormat.relative(120_000))
        assertEquals("3 h ago", TimeFormat.relative(3 * 3_600_000L))
        assertEquals("2 d ago", TimeFormat.relative(2 * 86_400_000L))
        assertEquals("2.5 s", TimeFormat.duration(2500))
    }
}
