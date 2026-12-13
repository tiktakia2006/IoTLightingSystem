package ua.kpi.practical_example_13

import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.practical_example_12.error.RetryPolicy
import ua.kpi.practical_example_13.telemetry.StreamRetry
import ua.kpi.practical_example_13.telemetry.StreamStats
import ua.kpi.practical_example_13.telemetry.TelemetrySample
import ua.kpi.practical_example_13.telemetry.accept
import ua.kpi.practical_example_13.telemetry.aggregate
import ua.kpi.practical_example_13.telemetry.alerts
import ua.kpi.practical_example_13.telemetry.movingAverage
import ua.kpi.practical_example_13.telemetry.retryWithBackoff
import ua.kpi.practical_example_13.telemetry.runningStats
import ua.kpi.stations.data.SampleStations

class FlowOperatorsTest {

    private val station = SampleStations.all.first { it.id == 1L }.copy(ratedPowerKw = 10.0)

    private fun sample(power: Double, id: Long = station.id, at: Long = 0L) =
        TelemetrySample(id, at, power, 230.0, 35.0)

    @Test
    fun movingAverageUsesTheLastWindowValues() = runTest {
        val result = flowOf(sample(3.0), sample(6.0), sample(9.0), sample(12.0)).movingAverage(3).toList()
        assertEquals(listOf(3.0, 4.5, 6.0, 9.0), result)
    }

    @Test
    fun movingAverageRejectsEmptyWindow() {
        var rejected = false
        try {
            flowOf(sample(1.0)).movingAverage(0)
        } catch (e: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }

    @Test
    fun runningStatsTracksMinMaxAndAverage() = runTest {
        val stats = flowOf(2.0, 4.0, 6.0).runningStats().toList()
        assertEquals(3, stats.size)
        val last = stats.last()
        assertEquals(3, last.count)
        assertEquals(2.0, last.min, 1e-9)
        assertEquals(6.0, last.max, 1e-9)
        assertEquals(4.0, last.average, 1e-9)
        assertEquals(6.0, last.last, 1e-9)
    }

    @Test
    fun statsAcceptStartsFromTheFirstValue() {
        val stats = StreamStats().accept(5.0)
        assertEquals(1, stats.count)
        assertEquals(5.0, stats.min, 1e-9)
        assertEquals(5.0, stats.max, 1e-9)
    }

    @Test
    fun alertsOperatorEmitsOnlyDangerousReadings() = runTest {
        val alerts = flowOf(sample(5.0), sample(9.8), sample(5.0), sample(9.9)).alerts(station).toList()
        assertEquals(listOf(9.8, 9.9), alerts.map { it.value })
    }

    @Test
    fun retryWithBackoffWaitsLongerAfterEveryFailure() = runTest {
        var attempts = 0
        val source = flow {
            attempts++
            if (attempts < 3) throw IOException("збій $attempts")
            emit(42)
        }
        val retries = mutableListOf<StreamRetry>()
        val policy = RetryPolicy(maxAttempts = 5, initialDelayMs = 100, factor = 2.0, maxDelayMs = 1_000)

        val result = source.retryWithBackoff(policy) { retries.add(it) }.toList()

        assertEquals(listOf(42), result)
        assertEquals(3, attempts)
        assertEquals(listOf(1, 2), retries.map { it.attempt })
        assertEquals(listOf(100L, 200L), retries.map { it.waitMs })
        assertEquals(300L, testScheduler.currentTime)
    }

    @Test
    fun retryWithBackoffGivesUpAfterMaxAttempts() = runTest {
        var attempts = 0
        val source = flow<Int> {
            attempts++
            throw IOException("завжди збій")
        }
        var failure: Throwable? = null
        try {
            source.retryWithBackoff(RetryPolicy(maxAttempts = 3, initialDelayMs = 10)).toList()
        } catch (e: IOException) {
            failure = e
        }
        assertNotNull(failure)
        assertEquals(3, attempts)
    }

    @Test
    fun retryWithBackoffDoesNotHideProgrammingErrors() = runTest {
        var attempts = 0
        val source = flow<Int> {
            attempts++
            throw IllegalStateException("помилка коду")
        }
        var failure: Throwable? = null
        try {
            source.retryWithBackoff().toList()
        } catch (e: IllegalStateException) {
            failure = e
        }
        assertNotNull(failure)
        assertEquals(1, attempts)
    }

    @Test
    fun aggregateMergesStreamsInTimeOrder() = runTest {
        val second = SampleStations.all.first { it.id == 2L }.copy(ratedPowerKw = 10.0)
        val first = flow {
            emit(sample(2.0))
            delay(10)
            emit(sample(4.0))
        }
        val late = flow {
            delay(5)
            emit(sample(3.0, id = second.id))
        }

        val snapshots = aggregate(listOf(station to first, second to late)).toList()

        assertEquals(listOf(2.0, 5.0, 7.0), snapshots.map { it.totalPowerKw })
        assertEquals(listOf(1L, 2L, 3L), snapshots.map { it.samplesCount })
        assertEquals(2, snapshots.last().stationsReporting)
    }

    @Test
    fun aggregateOfNoStreamsCompletesWithoutValues() = runTest {
        assertTrue(aggregate(emptyList()).toList().isEmpty())
    }
}
