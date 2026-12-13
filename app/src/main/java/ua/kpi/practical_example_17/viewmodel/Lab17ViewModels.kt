package ua.kpi.practical_example_17.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import ua.kpi.sensors.MonitorState
import ua.kpi.sensors.SensorMonitor
import ua.kpi.sensors.source.DeviceSensorSummary
import ua.kpi.sensors.source.SensorSourceFactory
import ua.kpi.stations.data.StationRepository
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.model.StationStatus

class SensorMonitorViewModel(
    private val repository: StationRepository,
    factory: SensorSourceFactory
) : ViewModel() {

    private val monitor = SensorMonitor(viewModelScope, repository, factory)

    val state: StateFlow<MonitorState> = monitor.state

    val stations: StateFlow<List<LightingStation>> = repository.stations

    val summary: DeviceSensorSummary = factory.summary()

    val stationChoices: List<LightingStation>
        get() = repository.stations.value
            .filter { it.status == StationStatus.ONLINE || it.status == StationStatus.MAINTENANCE }
            .take(MAX_CHOICES)

    fun start() = monitor.start()

    fun stop() = monitor.stop()

    fun onForeground() = monitor.onForeground()

    fun onBackground() = monitor.onBackground()

    fun setSimulation(enabled: Boolean) = monitor.setSimulation(enabled)

    fun setInterval(intervalMs: Long) = monitor.setInterval(intervalMs)

    fun selectStation(stationId: Long?) = monitor.selectStation(stationId)

    fun setAutoControl(enabled: Boolean) = monitor.setAutoControl(enabled)

    fun clearEvents() = monitor.clearEvents()

    override fun onCleared() {
        monitor.stop()
    }

    private companion object {
        const val MAX_CHOICES = 10
    }
}
