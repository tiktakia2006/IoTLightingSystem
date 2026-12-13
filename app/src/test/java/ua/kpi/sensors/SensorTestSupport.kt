package ua.kpi.sensors

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import ua.kpi.sensors.model.SensorChannel
import ua.kpi.sensors.model.SensorReading
import ua.kpi.sensors.source.DeviceSensorSummary
import ua.kpi.sensors.source.SensorSource
import ua.kpi.sensors.source.SensorSourceFactory
import ua.kpi.stations.model.LightingStation

class FakeSource(
    override val title: String,
    override val channels: List<SensorChannel>,
    private val stream: Flow<SensorReading> = emptyFlow(),
    override val isAvailable: Boolean = true
) : SensorSource {
    override fun readings(intervalMs: Long): Flow<SensorReading> = stream
}

class FakeFactory(
    private val phoneSources: List<SensorSource> = emptyList(),
    private val simulatedSources: List<SensorSource> = emptyList(),
    private val stationStream: Flow<SensorReading> = emptyFlow()
) : SensorSourceFactory {
    var lastStationInterval: Long = -1L
        private set

    override fun phone(): List<SensorSource> = phoneSources

    override fun simulatedPhone(): List<SensorSource> = simulatedSources

    override fun station(station: LightingStation, intervalMs: Long): SensorSource {
        lastStationInterval = intervalMs
        return FakeSource(
            "Станція ${station.code}",
            ua.kpi.sensors.model.SensorChannels.forStation(station),
            stationStream
        )
    }

    override fun summary(): DeviceSensorSummary = DeviceSensorSummary(total = 3, light = true)
}
