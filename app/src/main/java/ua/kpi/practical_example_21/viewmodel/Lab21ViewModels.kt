package ua.kpi.practical_example_21.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ua.kpi.animation.AnimationKind
import ua.kpi.animation.AnimationSettings
import ua.kpi.animation.BarRace
import ua.kpi.animation.ListSort
import ua.kpi.animation.RaceItem
import ua.kpi.animation.RaceRow
import ua.kpi.animation.sortStations
import ua.kpi.practical_example_13.telemetry.TelemetrySource
import ua.kpi.practical_example_13.telemetry.aggregate
import ua.kpi.stations.data.StationRepository
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.model.StationStatus

data class AnimatedListState(
    val stations: List<LightingStation> = emptyList(),
    val sort: ListSort = ListSort.LOAD,
    val expandedId: Long? = null,
    val refreshing: Boolean = false
)

class AnimatedListViewModel(private val repository: StationRepository) : ViewModel() {

    private data class Local(
        val sort: ListSort = ListSort.LOAD,
        val expandedId: Long? = null,
        val refreshing: Boolean = false
    )

    private val local = MutableStateFlow(Local())

    val state: StateFlow<AnimatedListState> = combine(repository.stations, local) { stations, current ->
        AnimatedListState(
            stations = sortStations(stations, current.sort),
            sort = current.sort,
            expandedId = current.expandedId,
            refreshing = current.refreshing
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AnimatedListState())

    fun setSort(sort: ListSort) {
        local.update { it.copy(sort = sort) }
    }

    fun toggleExpanded(id: Long) {
        local.update { it.copy(expandedId = if (it.expandedId == id) null else id) }
    }

    fun refresh() {
        if (local.value.refreshing) return
        viewModelScope.launch {
            local.update { it.copy(refreshing = true) }
            repository.refresh()
            local.update { it.copy(refreshing = false) }
        }
    }
}

data class LiveLabState(
    val settings: AnimationSettings = AnimationSettings(),
    val running: Boolean = false,
    val totalKw: Double = 0.0,
    val ratedKw: Double = 0.0,
    val history: List<Double> = emptyList(),
    val race: List<RaceRow> = emptyList()
)

@OptIn(FlowPreview::class)
class LiveLabViewModel(
    private val repository: StationRepository,
    private val telemetry: TelemetrySource,
    private val sampleMs: Long = 800L
) : ViewModel() {

    private val local = MutableStateFlow(LiveLabState())
    val state: StateFlow<LiveLabState> = local.asStateFlow()

    private var job: Job? = null
    private var resumeAfterPause = false

    fun setKind(kind: AnimationKind) {
        local.update { it.copy(settings = it.settings.copy(kind = kind)) }
    }

    fun setDuration(durationMs: Int) {
        local.update { it.copy(settings = it.settings.copy(durationMs = durationMs.coerceIn(MIN_DURATION_MS, MAX_DURATION_MS))) }
    }

    fun setSpeed(speed: Float) {
        local.update {
            it.copy(settings = it.settings.copy(speed = speed.coerceIn(AnimationSettings.MIN_SPEED, AnimationSettings.MAX_SPEED)))
        }
    }

    fun setEnabled(enabled: Boolean) {
        local.update { it.copy(settings = it.settings.copy(enabled = enabled)) }
    }

    fun start() {
        if (job?.isActive == true) return
        val active = repository.stations.value.filter { it.status == StationStatus.ONLINE }
        if (active.isEmpty()) return
        val byId = active.associateBy { it.id }
        local.update {
            it.copy(
                running = true,
                history = emptyList(),
                race = emptyList(),
                ratedKw = active.sumOf { station -> station.ratedPowerKw }
            )
        }
        job = aggregate(active.map { station -> station to telemetry.stream(station) })
            .sample(sampleMs)
            .onEach { snapshot ->
                val items = snapshot.latest.values.map { sample ->
                    RaceItem(sample.stationId, byId[sample.stationId]?.code ?: "#${sample.stationId}", sample.powerKw)
                }
                local.update {
                    it.copy(
                        totalKw = snapshot.totalPowerKw,
                        history = (it.history + snapshot.totalPowerKw).takeLast(MAX_HISTORY),
                        race = BarRace.rank(items, RACE_SIZE)
                    )
                }
            }
            .catch { _ -> local.update { it.copy(running = false) } }
            .launchIn(viewModelScope)
    }

    fun stop() {
        resumeAfterPause = false
        pause()
    }

    fun onBackground() {
        if (job?.isActive != true) return
        pause()
        resumeAfterPause = true
    }

    fun onForeground() {
        if (!resumeAfterPause) return
        resumeAfterPause = false
        start()
    }

    private fun pause() {
        job?.cancel()
        job = null
        local.update { it.copy(running = false) }
    }

    companion object {
        const val MIN_DURATION_MS = 150
        const val MAX_DURATION_MS = 2_000
        const val MAX_HISTORY = 40
        const val RACE_SIZE = 6
    }
}
