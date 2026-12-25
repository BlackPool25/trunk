package dev.shreyas.storageauditor.scan

import org.junit.Assert.assertEquals
import org.junit.Test

class RollupCalculatorTest {
    @Test fun `nested tree rolls up allocated bytes files and child dirs`() {
        val inputs = listOf(
            RollupCalculator.Input(1, null, 100, 1),
            RollupCalculator.Input(2, 1, 200, 2),
            RollupCalculator.Input(3, 1, 50, 1),
            RollupCalculator.Input(4, 2, 300, 3),
        )
        val out = RollupCalculator.compute(inputs)
        assertEquals(RollupCalculator.Output(650, 7, 2), out[1])
        assertEquals(RollupCalculator.Output(500, 5, 1), out[2])
        assertEquals(RollupCalculator.Output(50, 1, 0), out[3])
        assertEquals(RollupCalculator.Output(300, 3, 0), out[4])
    }

    @Test fun `single empty folder has zero totals`() {
        val out = RollupCalculator.compute(listOf(RollupCalculator.Input(1, null, 0, 0)))
        assertEquals(RollupCalculator.Output(0, 0, 0), out[1])
    }

    @Test fun `orphan folder still returns own totals`() {
        val out = RollupCalculator.compute(listOf(RollupCalculator.Input(9, 999, 42, 2)))
        assertEquals(RollupCalculator.Output(42, 2, 0), out[9])
    }
}
