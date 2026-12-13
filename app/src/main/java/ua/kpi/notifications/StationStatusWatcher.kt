package ua.kpi.notifications

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ua.kpi.stations.data.StationRepository
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.model.StationStatus
import kotlinx.coroutines.flow.collect

data class StatusChange(
    val station: LightingStation,
    val from: StationStatus,
    val to: StationStatus
)

object StatusChanges {
    fun between(before: List<LightingStation>, after: List<LightingStation>): List<StatusChange> {
        val previous = before.associateBy { it.id }
        return after.mapNotNull { station ->
            val old = previous[station.id]
            if (old == null || old.status == station.status) null else StatusChange(station, old.status, station.status)
        }
    }
}

class StationStatusWatcher(
    private val scope: CoroutineScope,
    private val repository: StationRepository,
    private val onChange: (StatusChange) -> Unit
) {
    private var job: Job? = null

    val isRunning: Boolean
        get() = job?.isActive == true

    fun start() {
        if (isRunning) return
        job = scope.launch {
            var previous = repository.stations.value
            repository.stations.collect { current ->
                StatusChanges.between(previous, current).forEach(onChange)
                previous = current
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }
}
