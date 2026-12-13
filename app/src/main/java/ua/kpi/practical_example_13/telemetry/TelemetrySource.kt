package ua.kpi.practical_example_13.telemetry

import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.model.StationStatus

interface TelemetrySource {
    fun stream(station: LightingStation): Flow<TelemetrySample>
}

class FailureInjector {
    private val enabled = AtomicBoolean(false)

    val isEnabled: Boolean
        get() = enabled.get()

    fun set(value: Boolean) {
        enabled.set(value)
    }

    fun check() {
        if (enabled.get()) throw IOException("Втрачено зв'язок із датчиками")
    }
}

class SimulatedTelemetrySource(
    private val intervalMs: () -> Long = { 500L },
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val failure: FailureInjector? = null,
    private val seed: Long = 13L
) : TelemetrySource {

    override fun stream(station: LightingStation): Flow<TelemetrySample> = flow {
        if (station.status == StationStatus.OFFLINE || station.status == StationStatus.FAULT) {
            throw IOException("Станція ${station.code} не передає дані")
        }
        val random = Random(seed + station.id)
        var tick = 0
        while (true) {
            failure?.check()
            emit(sampleAt(station, tick, random.nextDouble(-1.0, 1.0), clock()))
            tick++
            delay(intervalMs())
        }
    }

    companion object {
        fun sampleAt(station: LightingStation, tick: Int, noise: Double, timestamp: Long): TelemetrySample {
            val base = if (station.status == StationStatus.MAINTENANCE) {
                station.ratedPowerKw * 0.1
            } else {
                station.currentPowerKw
            }
            val wave = 1.0 + 0.12 * sin(tick / 6.0)
            var power = (base * wave * (1.0 + 0.03 * noise)).coerceAtLeast(0.0)
            var voltage = 230.0 + 6.0 * sin(tick / 9.0) + 1.5 * noise
            var temperature = 34.0 + 9.0 * sin(tick / 15.0) + noise
            val phase = (tick + station.id.toInt()) % SPIKE_PERIOD
            if (phase in 20..22 && station.status == StationStatus.ONLINE) power = station.ratedPowerKw * 0.97
            if (phase == 30) voltage = 258.0
            if (phase == 40) voltage = 200.0
            if (phase in 50..52) temperature = 74.0
            return TelemetrySample(station.id, timestamp, power, voltage, temperature)
        }

        private const val SPIKE_PERIOD = 61
    }
}
