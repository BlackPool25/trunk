package dev.shreyas.storageauditor.scan

import org.junit.Assert.assertEquals
import org.junit.Test

class AllocRuleTest {
    @Test fun `block count wins when positive`() {
        assertEquals(4096L, allocFromStat(8, 3000))
        assertEquals(512L, allocFromStat(1, 1))
    }

    @Test fun `falls back to rounded size when blocks are zero`() {
        assertEquals(0L, allocFromStat(0, 0))
        assertEquals(4096L, allocFromStat(0, 1))
        assertEquals(4096L, allocFromStat(0, 4096))
        assertEquals(8192L, allocFromStat(0, 4097))
    }
}
