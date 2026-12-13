package ua.kpi.practical_example_13

import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.practical_example_13.telemetry.LabOperator
import ua.kpi.practical_example_13.telemetry.LabResult
import ua.kpi.practical_example_13.telemetry.runOperatorLab

class OperatorLabTest {

    private suspend fun TestScope.lab(operator: LabOperator): LabResult =
        runOperatorLab(operator, now = { testScheduler.currentTime })

    @Test
    fun plainCollectionIsSequential() = runTest {
        val result = lab(LabOperator.NONE)
        assertEquals(10, result.emitted)
        assertEquals(10, result.received)
        assertEquals(3_500L, result.elapsedMs)
    }

    @Test
    fun bufferLetsProducerRunAhead() = runTest {
        val result = lab(LabOperator.BUFFER)
        assertEquals(10, result.emitted)
        assertEquals(10, result.received)
        assertEquals(2_500L, result.elapsedMs)
    }

    @Test
    fun conflateDropsIntermediateValues() = runTest {
        val result = lab(LabOperator.CONFLATE)
        assertEquals(10, result.emitted)
        assertTrue(result.received in 3..9)
        assertTrue(result.elapsedMs < 3_500L)
    }

    @Test
    fun collectLatestKeepsOnlyTheLastCompletedItem() = runTest {
        val result = lab(LabOperator.COLLECT_LATEST)
        assertEquals(10, result.emitted)
        assertEquals(1, result.received)
        assertTrue(result.elapsedMs >= 1_150L)
    }

    @Test
    fun debouncePassesOnlyTheValueAfterQuiet() = runTest {
        val result = lab(LabOperator.DEBOUNCE)
        assertEquals(10, result.emitted)
        assertEquals(1, result.received)
    }

    @Test
    fun sampleTakesPeriodicSnapshots() = runTest {
        val result = lab(LabOperator.SAMPLE)
        assertEquals(10, result.emitted)
        assertTrue(result.received in 2..4)
    }

    @Test
    fun filterAndMapKeepEvenNumbersOnly() = runTest {
        val result = lab(LabOperator.FILTER_MAP)
        assertEquals(10, result.emitted)
        assertEquals(5, result.received)
    }

    @Test
    fun timelineStartsWithFirstEmissionAtTimeZero() = runTest {
        val result = lab(LabOperator.NONE)
        assertEquals(0L, result.events.first().atMs)
        assertEquals("емісія 1", result.events.first().text)
        assertTrue(result.events.zipWithNext().all { (a, b) -> a.atMs <= b.atMs })
    }
}
