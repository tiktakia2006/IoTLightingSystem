package ua.kpi.practical_example_12

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.practical_example_12.error.RetryEvent
import ua.kpi.practical_example_12.error.RetryPolicy
import ua.kpi.practical_example_12.error.RetryTracker
import ua.kpi.practical_example_12.error.RetryingRemoteDataSource
import ua.kpi.practical_example_12.error.withRetry
import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.practical_example_9.data.remote.LampRemoteDataSource
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.OperationLog
import ua.kpi.practical_example_9.domain.Outcome
import ua.kpi.practical_example_9.domain.errorOrNull

class RetryTest {

    @Test
    fun policy_growsExponentiallyAndIsCapped() {
        val policy = RetryPolicy(maxAttempts = 6, initialDelayMs = 500, factor = 2.0, maxDelayMs = 3_000)
        assertEquals(listOf(500L, 1_000L, 2_000L, 3_000L, 3_000L), (1..5).map { policy.delayAfterAttempt(it) })
    }

    @Test(expected = IllegalArgumentException::class)
    fun policy_requiresAtLeastOneAttempt() {
        RetryPolicy(maxAttempts = 0)
    }

    @Test
    fun withRetry_returnsSuccessWithoutWaiting(): Unit = runBlocking<Unit> {
        val waits = mutableListOf<Long>()
        val result = withRetry(sleep = { waits.add(it) }) { Outcome.Success(1) }
        assertEquals(Outcome.Success(1), result)
        assertTrue(waits.isEmpty())
    }

    @Test
    fun withRetry_retriesTransientErrorsUntilSuccess(): Unit = runBlocking<Unit> {
        val waits = mutableListOf<Long>()
        val events = mutableListOf<RetryEvent>()
        var calls = 0
        val result = withRetry(
            policy = RetryPolicy(maxAttempts = 3, initialDelayMs = 100),
            onRetry = { events.add(it) },
            sleep = { waits.add(it) }
        ) {
            calls++
            if (calls < 3) Outcome.Failure(AppError.Server(503)) else Outcome.Success("ok")
        }
        assertEquals(Outcome.Success("ok"), result)
        assertEquals(3, calls)
        assertEquals(listOf(100L, 200L), waits)
        assertEquals(listOf(2, 3), events.map { it.attempt })
        assertEquals(AppError.Server(503), events.first().error)
    }

    @Test
    fun withRetry_givesUpAfterMaxAttempts(): Unit = runBlocking<Unit> {
        var calls = 0
        val result = withRetry<Unit>(policy = RetryPolicy(maxAttempts = 3), sleep = {}) {
            calls++
            Outcome.Failure(AppError.NoConnection)
        }
        assertEquals(3, calls)
        assertEquals(AppError.NoConnection, result.errorOrNull())
    }

    @Test
    fun withRetry_doesNotRetryPermanentErrors(): Unit = runBlocking<Unit> {
        var calls = 0
        val result = withRetry<Unit>(sleep = {}) {
            calls++
            Outcome.Failure(AppError.Forbidden)
        }
        assertEquals(1, calls)
        assertEquals(AppError.Forbidden, result.errorOrNull())
    }

    @Test
    fun withRetry_honoursCustomRule(): Unit = runBlocking<Unit> {
        var calls = 0
        withRetry<Unit>(policy = RetryPolicy(maxAttempts = 4), shouldRetry = { true }, sleep = {}) {
            calls++
            Outcome.Failure(AppError.Forbidden)
        }
        assertEquals(4, calls)
    }

    private class ScriptedRemote(private val failures: Int, private val error: AppError) : LampRemoteDataSource {
        var calls = 0
        private val lamp = Lamp(id = 1, name = "Люстра", zone = "Кухня", nominalPowerW = 10.0, brightnessPercent = 50)

        private fun <T> next(value: T): Outcome<T> {
            calls++
            return if (calls <= failures) Outcome.Failure(error) else Outcome.Success(value)
        }

        override suspend fun fetchAll() = next(listOf(lamp))
        override suspend fun create(lamp: Lamp) = next(lamp)
        override suspend fun update(lamp: Lamp) = next(lamp)
        override suspend fun delete(id: Long) = next(Unit)
        override suspend fun applyMode(mode: LightingMode) = next(listOf(lamp))
    }

    private fun retrying(remote: LampRemoteDataSource, tracker: RetryTracker? = null, log: OperationLog? = null) =
        RetryingRemoteDataSource(remote, RetryPolicy(maxAttempts = 3, initialDelayMs = 10), tracker, log) {}

    @Test
    fun remote_retriesReadsAndIdempotentWrites(): Unit = runBlocking<Unit> {
        val fetch = ScriptedRemote(2, AppError.Server(503))
        assertTrue(retrying(fetch).fetchAll() is Outcome.Success)
        assertEquals(3, fetch.calls)

        val update = ScriptedRemote(1, AppError.Timeout)
        assertTrue(retrying(update).update(Lamp(id = 1, name = "А", zone = "Б", nominalPowerW = 1.0, brightnessPercent = 1)) is Outcome.Success)
        assertEquals(2, update.calls)

        val delete = ScriptedRemote(1, AppError.NoConnection)
        assertTrue(retrying(delete).delete(1) is Outcome.Success)

        val mode = ScriptedRemote(1, AppError.Server(500))
        assertTrue(retrying(mode).applyMode(LightingMode.NIGHT) is Outcome.Success)
    }

    @Test
    fun remote_neverRetriesCreate(): Unit = runBlocking<Unit> {
        val remote = ScriptedRemote(5, AppError.Server(503))
        val result = retrying(remote).create(Lamp(name = "Нова", zone = "Кухня", nominalPowerW = 5.0, brightnessPercent = 10))
        assertEquals(1, remote.calls)
        assertEquals(AppError.Server(503), result.errorOrNull())
    }

    @Test
    fun remote_reportsProgressAndClearsTrackerAtTheEnd(): Unit = runBlocking<Unit> {
        val tracker = RetryTracker()
        val log = OperationLog()
        val seen = mutableListOf<Int>()
        val remote = object : LampRemoteDataSource {
            var calls = 0
            override suspend fun fetchAll(): Outcome<List<Lamp>> {
                calls++
                tracker.status.value?.let { seen.add(it.attempt) }
                return Outcome.Failure(AppError.Timeout)
            }
            override suspend fun create(lamp: Lamp) = Outcome.Failure(AppError.Timeout)
            override suspend fun update(lamp: Lamp) = Outcome.Failure(AppError.Timeout)
            override suspend fun delete(id: Long) = Outcome.Failure(AppError.Timeout)
            override suspend fun applyMode(mode: LightingMode) = Outcome.Failure(AppError.Timeout)
        }

        val result = retrying(remote, tracker, log).fetchAll()

        assertEquals(AppError.Timeout, result.errorOrNull())
        assertEquals(3, remote.calls)
        assertEquals(listOf(2, 3), seen)
        assertNull(tracker.status.value)
        assertEquals(2, log.entries.value.count { it.tag == "RETRY" })
    }

    @Test
    fun remote_doesNotRetryClientErrors(): Unit = runBlocking<Unit> {
        val remote = ScriptedRemote(5, AppError.NotFound("Світильник"))
        retrying(remote).delete(1)
        assertEquals(1, remote.calls)
    }
}
