package ua.kpi.practical_example_12.error

import kotlin.math.pow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.practical_example_9.data.remote.LampRemoteDataSource
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.OperationLog
import ua.kpi.practical_example_9.domain.Outcome
import ua.kpi.practical_example_9.domain.brief
import ua.kpi.practical_example_9.domain.isRetryable

data class RetryPolicy(
    val maxAttempts: Int = 3,
    val initialDelayMs: Long = 500,
    val factor: Double = 2.0,
    val maxDelayMs: Long = 4_000
) {
    init {
        require(maxAttempts >= 1) { "maxAttempts must be at least 1" }
        require(initialDelayMs >= 0) { "initialDelayMs must not be negative" }
        require(factor >= 1.0) { "factor must be at least 1" }
    }

    fun delayAfterAttempt(attempt: Int): Long {
        val raw = initialDelayMs * factor.pow((attempt - 1).coerceAtLeast(0).toDouble())
        return raw.toLong().coerceAtMost(maxDelayMs)
    }
}

data class RetryEvent(
    val attempt: Int,
    val maxAttempts: Int,
    val error: AppError,
    val waitMs: Long
)

suspend fun <T> withRetry(
    policy: RetryPolicy = RetryPolicy(),
    shouldRetry: (AppError) -> Boolean = { it.isRetryable },
    onRetry: (RetryEvent) -> Unit = {},
    sleep: suspend (Long) -> Unit = { delay(it) },
    block: suspend () -> Outcome<T>
): Outcome<T> {
    var attempt = 1
    while (true) {
        val result = block()
        if (result !is Outcome.Failure) return result
        if (attempt >= policy.maxAttempts || !shouldRetry(result.error)) return result
        val wait = policy.delayAfterAttempt(attempt)
        onRetry(RetryEvent(attempt + 1, policy.maxAttempts, result.error, wait))
        sleep(wait)
        attempt++
    }
}

data class RetryStatus(
    val operation: String,
    val attempt: Int,
    val maxAttempts: Int,
    val waitMs: Long,
    val error: AppError
)

class RetryTracker {
    private val state = MutableStateFlow<RetryStatus?>(null)
    val status: StateFlow<RetryStatus?> = state.asStateFlow()

    fun report(status: RetryStatus) {
        state.value = status
    }

    fun clear() {
        state.value = null
    }
}

class RetryingRemoteDataSource(
    private val delegate: LampRemoteDataSource,
    private val policy: RetryPolicy = RetryPolicy(),
    private val tracker: RetryTracker? = null,
    private val log: OperationLog? = null,
    private val sleep: suspend (Long) -> Unit = { delay(it) }
) : LampRemoteDataSource {

    override suspend fun fetchAll(): Outcome<List<Lamp>> =
        retrying("GET /lamps") { delegate.fetchAll() }

    override suspend fun create(lamp: Lamp): Outcome<Lamp> = delegate.create(lamp)

    override suspend fun update(lamp: Lamp): Outcome<Lamp> =
        retrying("PUT /lamps/${lamp.id}") { delegate.update(lamp) }

    override suspend fun delete(id: Long): Outcome<Unit> =
        retrying("DELETE /lamps/$id") { delegate.delete(id) }

    override suspend fun applyMode(mode: LightingMode): Outcome<List<Lamp>> =
        retrying("POST /modes/apply") { delegate.applyMode(mode) }

    private suspend fun <T> retrying(operation: String, block: suspend () -> Outcome<T>): Outcome<T> {
        try {
            return withRetry(
                policy = policy,
                sleep = sleep,
                onRetry = { event ->
                    tracker?.report(
                        RetryStatus(operation, event.attempt, event.maxAttempts, event.waitMs, event.error)
                    )
                    log?.add(
                        "RETRY",
                        "$operation: спроба ${event.attempt} з ${event.maxAttempts} через ${event.waitMs} мс (${event.error.brief()})"
                    )
                },
                block = block
            )
        } finally {
            tracker?.clear()
        }
    }
}
