package ua.kpi.practical_example_16.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ua.kpi.practical_example_16.location.LocationSource
import ua.kpi.practical_example_16.location.UserLocation
import ua.kpi.stations.data.StationRepository
import ua.kpi.stations.geo.GeofenceEvent
import ua.kpi.stations.geo.GeofenceMonitor
import ua.kpi.stations.geo.Proximity
import ua.kpi.stations.geo.StationDistance
import ua.kpi.stations.model.GeoPoint
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.query.SortKey
import ua.kpi.stations.query.StationQuery
import ua.kpi.stations.query.applyQuery

data class LocationUiState(
    val tracking: Boolean = false,
    val useSimulator: Boolean = false,
    val sourceTitle: String = "",
    val location: UserLocation? = null,
    val trail: List<GeoPoint> = emptyList(),
    val error: String? = null,
    val stations: List<LightingStation> = emptyList(),
    val nearest: StationDistance? = null,
    val nearby: List<StationDistance> = emptyList(),
    val radiusM: Double = DEFAULT_RADIUS_M,
    val onlyProblems: Boolean = false,
    val selectedId: Long? = null,
    val insideIds: Set<Long> = emptySet(),
    val events: List<GeofenceEvent> = emptyList()
) {
    val selected: StationDistance?
        get() = selectedId?.let { id ->
            nearby.firstOrNull { it.station.id == id }
                ?: location?.let { Proximity.distances(it.point, stations).firstOrNull { d -> d.station.id == id } }
        }

    val selectedStation: LightingStation?
        get() = stations.firstOrNull { it.id == selectedId }

    companion object {
        const val DEFAULT_RADIUS_M = 1_000.0
    }
}

class LocationViewModel(
    private val repository: StationRepository,
    private val device: LocationSource,
    private val simulator: LocationSource,
    private val updateIntervalMs: Long = 1_000L
) : ViewModel() {

    private data class Part(
        val tracking: Boolean = false,
        val useSimulator: Boolean = false,
        val location: UserLocation? = null,
        val trail: List<GeoPoint> = emptyList(),
        val error: String? = null,
        val radiusM: Double = LocationUiState.DEFAULT_RADIUS_M,
        val onlyProblems: Boolean = false,
        val selectedId: Long? = null,
        val insideIds: Set<Long> = emptySet(),
        val events: List<GeofenceEvent> = emptyList()
    )

    private val part = MutableStateFlow(Part())
    private val geofence = GeofenceMonitor()
    private var job: Job? = null
    private var resumeAfterPause = false

    val state: StateFlow<LocationUiState> = combine(repository.stations, part) { stations, current ->
        val origin = current.location?.point
        val query = StationQuery(
            maxDistanceM = current.radiusM,
            onlyProblems = current.onlyProblems,
            sortKey = SortKey.DISTANCE
        )
        val nearby = if (origin == null) {
            emptyList()
        } else {
            Proximity.distances(origin, stations.applyQuery(query, origin))
        }
        LocationUiState(
            tracking = current.tracking,
            useSimulator = current.useSimulator,
            sourceTitle = if (current.useSimulator) simulator.title else device.title,
            location = current.location,
            trail = current.trail,
            error = current.error,
            stations = stations,
            nearest = origin?.let { Proximity.nearest(it, stations) },
            nearby = nearby,
            radiusM = current.radiusM,
            onlyProblems = current.onlyProblems,
            selectedId = current.selectedId?.takeIf { id -> stations.any { it.id == id } },
            insideIds = current.insideIds,
            events = current.events
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        LocationUiState(sourceTitle = device.title)
    )

    fun startTracking() {
        if (job?.isActive == true) return
        val source = if (part.value.useSimulator) simulator else device
        part.update { it.copy(tracking = true, error = null) }
        job = source.updates(updateIntervalMs)
            .onEach { location -> accept(location) }
            .catch { error -> part.update { it.copy(error = describe(error)) } }
            .onCompletion { part.update { it.copy(tracking = false) } }
            .launchIn(viewModelScope)
    }

    fun stopTracking() {
        resumeAfterPause = false
        job?.cancel()
        job = null
        part.update { it.copy(tracking = false) }
    }

    fun onBackground() {
        if (job?.isActive != true) return
        stopTracking()
        resumeAfterPause = true
    }

    fun onForeground() {
        if (!resumeAfterPause) return
        resumeAfterPause = false
        startTracking()
    }

    fun locateOnce() {
        val source = if (part.value.useSimulator) simulator else device
        viewModelScope.launch {
            val location = source.lastKnown()
            if (location != null) {
                accept(location)
            } else {
                part.update { it.copy(error = "Остання позиція недоступна. Запустіть відстеження й зачекайте на сигнал.") }
            }
        }
    }

    fun setSimulator(enabled: Boolean) {
        if (part.value.useSimulator == enabled) return
        val wasTracking = part.value.tracking
        stopTracking()
        geofence.reset()
        part.update { it.copy(useSimulator = enabled, location = null, trail = emptyList(), insideIds = emptySet(), error = null) }
        if (wasTracking) startTracking()
    }

    fun setRadius(meters: Double) {
        part.update { it.copy(radiusM = meters) }
    }

    fun setOnlyProblems(value: Boolean) {
        part.update { it.copy(onlyProblems = value) }
    }

    fun select(id: Long?) {
        part.update { it.copy(selectedId = id) }
    }

    fun selectNearest() {
        val nearest = state.value.nearest ?: return
        select(nearest.station.id)
    }

    fun clearEvents() {
        part.update { it.copy(events = emptyList()) }
    }

    fun clearError() {
        part.update { it.copy(error = null) }
    }

    private fun accept(location: UserLocation) {
        val events = geofence.update(location.point, repository.stations.value, location.timestamp)
        part.update {
            it.copy(
                location = location,
                trail = (it.trail + location.point).takeLast(MAX_TRAIL),
                insideIds = geofence.insideIds,
                events = (events + it.events).take(MAX_EVENTS),
                error = null
            )
        }
    }

    private fun describe(error: Throwable): String = when (error) {
        is SecurityException -> "Немає дозволу на доступ до геолокації."
        is IllegalStateException -> error.message ?: "Служби геолокації недоступні."
        is IOException -> "Помилка зв'язку з сервісом геолокації."
        else -> error.message ?: "Не вдалося отримати місцезнаходження."
    }

    private companion object {
        const val MAX_TRAIL = 120
        const val MAX_EVENTS = 30
    }
}
