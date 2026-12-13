package ua.kpi.sensors.source

import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.transform
import ua.kpi.practical_example_13.telemetry.TelemetrySource
import ua.kpi.sensors.model.Quantity
import ua.kpi.sensors.model.SensorChannel
import ua.kpi.sensors.model.SensorChannels
import ua.kpi.sensors.model.SensorReading
import ua.kpi.sensors.processing.SensorBoard
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.model.StationStatus

interface SensorSource {
    val title: String
    val channels: List<SensorChannel>
    val isAvailable: Boolean

    fun readings(intervalMs: Long): Flow<SensorReading>
}

class SimulatedSensorSource(
    override val channels: List<SensorChannel>,
    override val title: String = "Симульовані датчики",
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val spikes: Boolean = true
) : SensorSource {

    override val isAvailable: Boolean = true

    override fun readings(intervalMs: Long): Flow<SensorReading> = flow {
        var tick = 0
        while (true) {
            val now = clock()
            for (channel in channels) {
                emit(SensorReading(channel.id, value(channel, tick, spikes), now))
            }
            tick++
            delay(intervalMs)
        }
    }

    companion object {
        fun value(channel: SensorChannel, tick: Int, spikes: Boolean = true): Double {
            val range = channel.displayMax - channel.displayMin
            val phase = (channel.id.hashCode() and 0xFF) / 40.0
            if (channel.quantity == Quantity.ILLUMINANCE) {
                val wave = 0.5 + 0.5 * sin(tick / 20.0 + phase)
                return (1_200.0 * wave.pow(2) + 5.0).coerceIn(channel.displayMin, channel.displayMax)
            }
            var v = channel.displayMin + range * 0.5 +
                range * 0.10 * sin(tick / 7.0 + phase) +
                range * 0.02 * sin(tick * 1.7 + phase)
            val limits = channel.limits
            if (spikes && limits != null) {
                val cycle = tick % SPIKE_PERIOD
                if (cycle in WARNING_SPIKE) limits.warningHigh?.let { v = it + range * 0.005 }
                if (cycle in CRITICAL_SPIKE) limits.criticalHigh?.let { v = it + range * 0.01 }
            }
            return v.coerceIn(channel.displayMin, channel.displayMax)
        }

        private const val SPIKE_PERIOD = 90
        private val WARNING_SPIKE = 40..43
        private val CRITICAL_SPIKE = 72..74
    }
}

class StationSensorSource(
    private val station: LightingStation,
    private val telemetry: TelemetrySource
) : SensorSource {

    override val title: String = "Станція ${station.code}"

    override val channels: List<SensorChannel> = SensorChannels.forStation(station)

    override val isAvailable: Boolean =
        station.status == StationStatus.ONLINE || station.status == StationStatus.MAINTENANCE

    override fun readings(intervalMs: Long): Flow<SensorReading> =
        telemetry.stream(station).transform { sample ->
            emit(SensorReading(SensorChannels.stationTemperatureId(station.id), sample.temperatureC, sample.timestamp))
            emit(SensorReading(SensorChannels.stationVoltageId(station.id), sample.voltageV, sample.timestamp))
            if (sample.voltageV > 0.0) {
                val amperes = sample.powerKw * 1_000.0 / sample.voltageV
                emit(SensorReading(SensorChannels.stationCurrentId(station.id), amperes, sample.timestamp))
            }
        }
}

class SensorHub(
    private val sources: List<SensorSource>,
    private val capacity: Int = 120,
    private val window: Int = 5,
    private val onSourceError: (SensorSource, Throwable) -> Unit = { _, _ -> }
) {
    val channels: List<SensorChannel> = sources.flatMap { it.channels }

    val availableSources: List<SensorSource>
        get() = sources.filter { it.isAvailable }

    val unavailableSources: List<SensorSource>
        get() = sources.filterNot { it.isAvailable }

    fun boards(intervalMs: Long, seed: SensorBoard? = null): Flow<SensorBoard> {
        val flows = availableSources.map { source ->
            source.readings(intervalMs).catch { error -> onSourceError(source, error) }
        }
        val initial = seed ?: SensorBoard.of(channels, capacity, window)
        return flows.merge().scan(initial) { board, reading -> board.accept(reading) }
    }
}
