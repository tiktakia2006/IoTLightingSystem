package ua.kpi.practical_example_13.telemetry

import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.transform
import ua.kpi.practical_example_12.error.RetryPolicy
import ua.kpi.stations.model.LightingStation
import kotlinx.coroutines.flow.collect

fun Flow<TelemetrySample>.movingAverage(window: Int): Flow<Double> {
    require(window > 0) { "Вікно усереднення має бути додатним" }
    val source = this
    return flow {
        val buffer = ArrayDeque<Double>()
        var sum = 0.0
        source.collect { sample ->
            buffer.addLast(sample.powerKw)
            sum += sample.powerKw
            if (buffer.size > window) sum -= buffer.removeFirst()
            emit(sum / buffer.size)
        }
    }
}

data class StreamStats(
    val count: Int = 0,
    val min: Double = 0.0,
    val max: Double = 0.0,
    val average: Double = 0.0,
    val last: Double = 0.0
)

fun StreamStats.accept(value: Double): StreamStats {
    val newCount = count + 1
    return StreamStats(
        count = newCount,
        min = if (count == 0) value else minOf(min, value),
        max = if (count == 0) value else maxOf(max, value),
        average = (average * count + value) / newCount,
        last = value
    )
}

fun Flow<Double>.runningStats(): Flow<StreamStats> =
    scan(StreamStats()) { stats, value -> stats.accept(value) }.drop(1)

fun Flow<TelemetrySample>.alerts(
    station: LightingStation,
    thresholds: Thresholds = Thresholds()
): Flow<TelemetryAlert> = transform { sample ->
    sample.alertsFor(station, thresholds).forEach { emit(it) }
}

data class StreamRetry(val attempt: Int, val waitMs: Long, val reason: String)

fun <T> Flow<T>.retryWithBackoff(
    policy: RetryPolicy = RetryPolicy(maxAttempts = Int.MAX_VALUE),
    onRetry: (StreamRetry) -> Unit = {}
): Flow<T> = retryWhen { cause, attempt ->
    if (cause is IOException && attempt + 1 < policy.maxAttempts) {
        val attemptNumber = attempt.toInt() + 1
        val wait = policy.delayAfterAttempt(attemptNumber)
        onRetry(StreamRetry(attemptNumber, wait, cause.message.orEmpty()))
        delay(wait)
        true
    } else {
        false
    }
}

fun aggregate(
    streams: List<Pair<LightingStation, Flow<TelemetrySample>>>,
    thresholds: Thresholds = Thresholds()
): Flow<NetworkSnapshot> {
    val tagged = streams.map { (station, flow) -> flow.map { sample -> station to sample } }
    return tagged.merge()
        .scan(NetworkSnapshot()) { snapshot, (station, sample) ->
            snapshot.accept(station, sample, thresholds)
        }
        .drop(1)
}
