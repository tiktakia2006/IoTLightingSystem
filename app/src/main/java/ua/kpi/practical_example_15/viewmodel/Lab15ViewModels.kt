package ua.kpi.practical_example_15.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import ua.kpi.practical_example_15.search.SearchHistoryStore
import ua.kpi.stations.data.KyivDistricts
import ua.kpi.stations.data.StationRepository
import ua.kpi.stations.geo.GeoMath
import ua.kpi.stations.model.GeoPoint
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.model.StationStatus
import ua.kpi.stations.model.StationType
import ua.kpi.stations.query.QueryPreset
import ua.kpi.stations.query.RecentSearches
import ua.kpi.stations.query.SearchText
import ua.kpi.stations.query.SortDirection
import ua.kpi.stations.query.SortKey
import ua.kpi.stations.query.StationQuery
import ua.kpi.stations.query.StationSummary
import ua.kpi.stations.query.applyQuery
import ua.kpi.stations.query.summary

data class CatalogUiState(
    val query: StationQuery = StationQuery(),
    val applied: StationQuery = StationQuery(),
    val results: List<LightingStation> = emptyList(),
    val total: Int = 0,
    val summary: StationSummary = StationSummary(0, 0, 0.0, 0.0, emptyMap(), emptyMap()),
    val distances: Map<Long, Double> = emptyMap(),
    val tokens: List<String> = emptyList(),
    val recent: List<String> = emptyList(),
    val origin: GeoPoint = KyivDistricts.cityCenter
) {
    val searching: Boolean
        get() = query.text.trim() != applied.text.trim()
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class StationCatalogViewModel(
    repository: StationRepository,
    private val history: SearchHistoryStore,
    debounceMs: Long = 300,
    computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    origin: GeoPoint = KyivDistricts.cityCenter
) : ViewModel() {

    private val queryState = MutableStateFlow(StationQuery())
    private val originState = MutableStateFlow(origin)
    private val recentSearches = RecentSearches(initial = history.load())
    private val recentState = MutableStateFlow(recentSearches.toList())

    private val debouncedText: Flow<String> = queryState
        .map { it.text }
        .distinctUntilChanged()
        .debounce { text -> if (text.isBlank()) 0L else debounceMs }
        .onStart { emit(queryState.value.text) }

    private val appliedQuery: Flow<StationQuery> =
        combine(queryState, debouncedText) { current, text -> current.copy(text = text) }
            .distinctUntilChanged()

    val state: StateFlow<CatalogUiState> = combine(
        repository.stations,
        appliedQuery,
        originState,
        queryState,
        recentState
    ) { stations, applied, from, raw, recent ->
        val results = stations.applyQuery(applied, from)
        CatalogUiState(
            query = raw,
            applied = applied,
            results = results,
            total = stations.size,
            summary = results.summary(),
            distances = results.associate { it.id to GeoMath.distanceMeters(from, it.location) },
            tokens = SearchText.tokens(applied.text),
            recent = recent,
            origin = from
        )
    }
        .flowOn(computeDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CatalogUiState(origin = origin))

    fun setText(text: String) = change { it.copy(text = text) }

    fun clearText() = change { it.copy(text = "") }

    fun commitSearch() {
        recentSearches.add(queryState.value.text)
        publishRecent()
    }

    fun useRecent(text: String) = change { it.copy(text = text) }

    fun removeRecent(text: String) {
        recentSearches.remove(text)
        publishRecent()
    }

    fun clearRecent() {
        recentSearches.clear()
        publishRecent()
    }

    fun toggleStatus(status: StationStatus) = change { it.copy(statuses = it.statuses.toggled(status)) }

    fun toggleType(type: StationType) = change { it.copy(types = it.types.toggled(type)) }

    fun toggleDistrict(district: String) = change { it.copy(districts = it.districts.toggled(district)) }

    fun setPowerRange(range: ClosedFloatingPointRange<Double>?) = change { it.copy(powerRangeKw = range) }

    fun setOnlyProblems(value: Boolean) = change { it.copy(onlyProblems = value) }

    fun setMaxDistance(meters: Double?) = change { it.copy(maxDistanceM = meters) }

    fun setSortKey(key: SortKey) = change { current ->
        if (current.sortKey == key) current.copy(direction = current.direction.toggled()) else current.copy(sortKey = key)
    }

    fun setDirection(direction: SortDirection) = change { it.copy(direction = direction) }

    fun applyPreset(preset: QueryPreset) = change { current -> preset.query.copy(text = current.text) }

    fun reset() = change { StationQuery() }

    fun setOrigin(point: GeoPoint) {
        originState.value = point
    }

    private fun change(transform: (StationQuery) -> StationQuery) {
        queryState.update(transform)
    }

    private fun publishRecent() {
        val list = recentSearches.toList()
        recentState.value = list
        history.save(list)
    }

    private fun <T> Set<T>.toggled(item: T): Set<T> = if (item in this) this - item else this + item
}
