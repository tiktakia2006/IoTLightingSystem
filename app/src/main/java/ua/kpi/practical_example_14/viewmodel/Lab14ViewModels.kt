package ua.kpi.practical_example_14.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.Outcome
import ua.kpi.stations.data.KyivDistricts
import ua.kpi.stations.data.StationRepository
import ua.kpi.stations.model.GeoPoint
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.model.NewStation
import ua.kpi.stations.model.StationStatus
import ua.kpi.stations.model.StationType
import ua.kpi.stations.query.StationSummary
import ua.kpi.stations.query.groupedByDistrict
import ua.kpi.stations.query.summary

data class ListEvent(val id: Long, val text: String, val error: AppError? = null)

data class StationListState(
    val stations: List<LightingStation> = emptyList(),
    val grouped: Map<String, List<LightingStation>> = emptyMap(),
    val summary: StationSummary = StationSummary(0, 0, 0.0, 0.0, emptyMap(), emptyMap()),
    val selectedId: Long? = null,
    val expandedIds: Set<Long> = emptySet(),
    val busy: Boolean = false,
    val event: ListEvent? = null
) {
    val selected: LightingStation?
        get() = stations.firstOrNull { it.id == selectedId }
}

class StationListViewModel(private val repository: StationRepository) : ViewModel() {

    private val ui = MutableStateFlow(UiPart())

    val state: StateFlow<StationListState> =
        combine(repository.stations, ui) { stations, part ->
            StationListState(
                stations = stations,
                grouped = stations.groupedByDistrict(),
                summary = stations.summary(),
                selectedId = part.selectedId.takeIf { id -> stations.any { it.id == id } },
                expandedIds = part.expandedIds,
                busy = part.busy,
                event = part.event
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StationListState())

    private var counter = 0L

    fun select(id: Long?) {
        ui.update { it.copy(selectedId = id) }
    }

    fun toggleExpanded(id: Long) {
        ui.update {
            it.copy(expandedIds = if (id in it.expandedIds) it.expandedIds - id else it.expandedIds + id)
        }
    }

    fun refresh() {
        execute("Список оновлено") { repository.refresh() }
    }

    fun addStation(
        name: String,
        district: String,
        type: StationType,
        lamps: Int,
        powerKw: Double,
        chosenLocation: GeoPoint? = null
    ) {
        val center = KyivDistricts.centers[district] ?: KyivDistricts.cityCenter
        val offset = (repository.stations.value.size % OFFSET_STEPS) * OFFSET_DEGREES
        val location = chosenLocation ?: GeoPoint(center.latitude + offset, center.longitude + offset)
        val draft = NewStation(name, district, type, lamps, powerKw, location)
        execute("Станцію «${name.trim()}» додано") {
            val result = repository.add(draft)
            if (result is Outcome.Success) select(result.value.id)
            result
        }
    }

    fun remove(station: LightingStation) {
        execute("Станцію «${station.name}» видалено") { repository.remove(station.id) }
    }

    fun toggleMaintenance(station: LightingStation) {
        val next = if (station.status == StationStatus.MAINTENANCE) StationStatus.ONLINE else StationStatus.MAINTENANCE
        execute("«${station.name}»: ${next.title}") { repository.setStatus(station.id, next) }
    }

    fun setMode(station: LightingStation, mode: LightingMode) {
        execute("«${station.name}»: режим «${mode.title}»") { repository.setMode(station.id, mode) }
    }

    fun eventShown(id: Long) {
        ui.update { if (it.event?.id == id) it.copy(event = null) else it }
    }

    private fun execute(successText: String, action: suspend () -> Outcome<*>) {
        viewModelScope.launch {
            ui.update { it.copy(busy = true) }
            val event = when (val result = action()) {
                is Outcome.Success -> ListEvent(++counter, successText)
                is Outcome.Failure -> ListEvent(++counter, "", result.error)
            }
            ui.update { it.copy(busy = false, event = event) }
        }
    }

    private data class UiPart(
        val selectedId: Long? = null,
        val expandedIds: Set<Long> = emptySet(),
        val busy: Boolean = false,
        val event: ListEvent? = null
    )

    private companion object {
        const val OFFSET_STEPS = 6
        const val OFFSET_DEGREES = 0.004
    }
}
