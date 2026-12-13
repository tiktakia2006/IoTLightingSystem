package ua.kpi.practical_example_13.telemetry

import java.util.concurrent.atomic.AtomicLong

class TelemetryEnvironment(initialIntervalMs: Long = 500L) {
    private val interval = AtomicLong(initialIntervalMs)

    val failure = FailureInjector()

    val source: TelemetrySource = SimulatedTelemetrySource(
        intervalMs = { interval.get() },
        failure = failure
    )

    var intervalMs: Long
        get() = interval.get()
        set(value) {
            interval.set(value.coerceAtLeast(MIN_INTERVAL_MS))
        }

    companion object {
        const val MIN_INTERVAL_MS = 50L
    }
}
