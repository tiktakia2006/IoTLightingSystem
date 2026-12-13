package ua.kpi.stations.query

import java.text.Collator
import java.util.Locale
import ua.kpi.stations.geo.GeoMath
import ua.kpi.stations.model.GeoPoint
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.model.StationStatus
import ua.kpi.stations.model.StationType

enum class SortKey(val title: String) {
    NAME("Назва"),
    POWER("Потужність"),
    LOAD("Навантаження"),
    STATUS("Стан"),
    DISTRICT("Район"),
    LAST_SEEN("Останній сигнал"),
    DISTANCE("Відстань")
}

enum class SortDirection {
    ASCENDING,
    DESCENDING;

    fun toggled(): SortDirection = if (this == ASCENDING) DESCENDING else ASCENDING
}

data class StationQuery(
    val text: String = "",
    val statuses: Set<StationStatus> = emptySet(),
    val types: Set<StationType> = emptySet(),
    val districts: Set<String> = emptySet(),
    val powerRangeKw: ClosedFloatingPointRange<Double>? = null,
    val onlyProblems: Boolean = false,
    val maxDistanceM: Double? = null,
    val sortKey: SortKey = SortKey.NAME,
    val direction: SortDirection = SortDirection.ASCENDING
) {
    val activeFilterCount: Int
        get() = listOf(
            text.isNotBlank(),
            statuses.isNotEmpty(),
            types.isNotEmpty(),
            districts.isNotEmpty(),
            powerRangeKw != null,
            onlyProblems,
            maxDistanceM != null
        ).count { it }

    val hasFilters: Boolean
        get() = activeFilterCount > 0

    fun cleared(): StationQuery = StationQuery(sortKey = sortKey, direction = direction)
}

object UkrainianOrder {
    private val collator: Collator = Collator.getInstance(Locale.forLanguageTag("uk-UA")).apply {
        strength = Collator.SECONDARY
    }

    val strings: Comparator<String> = Comparator { first, second -> collator.compare(first, second) }
}

fun List<LightingStation>.applyQuery(
    query: StationQuery,
    origin: GeoPoint? = null
): List<LightingStation> {
    val tokens = SearchText.tokens(query.text)
    val filtered = filter { station ->
        SearchText.matches(station, tokens) &&
            (query.statuses.isEmpty() || station.status in query.statuses) &&
            (query.types.isEmpty() || station.type in query.types) &&
            (query.districts.isEmpty() || station.district in query.districts) &&
            (query.powerRangeKw == null || station.ratedPowerKw in query.powerRangeKw) &&
            (!query.onlyProblems || station.isProblem) &&
            withinDistance(station, query.maxDistanceM, origin)
    }
    return filtered.sortedWith(stationComparator(query, origin))
}

private fun withinDistance(station: LightingStation, maxDistanceM: Double?, origin: GeoPoint?): Boolean {
    if (maxDistanceM == null || origin == null) return true
    return GeoMath.distanceMeters(origin, station.location) <= maxDistanceM
}

fun stationComparator(query: StationQuery, origin: GeoPoint? = null): Comparator<LightingStation> {
    val primary: Comparator<LightingStation> = when (query.sortKey) {
        SortKey.NAME -> compareBy(UkrainianOrder.strings) { it.name }
        SortKey.POWER -> compareBy { it.ratedPowerKw }
        SortKey.LOAD -> compareBy { it.currentPowerKw }
        SortKey.STATUS -> compareBy { it.status.severity }
        SortKey.DISTRICT -> compareBy(UkrainianOrder.strings) { it.district }
        SortKey.LAST_SEEN -> compareBy { it.lastSeenMinutesAgo }
        SortKey.DISTANCE ->
            if (origin == null) {
                compareBy(UkrainianOrder.strings) { it.name }
            } else {
                compareBy { GeoMath.distanceMeters(origin, it.location) }
            }
    }
    val directed = if (query.direction == SortDirection.DESCENDING) primary.reversed() else primary
    return directed
        .thenBy(UkrainianOrder.strings) { it.name }
        .thenBy { it.id }
}

fun List<LightingStation>.groupedByDistrict(): Map<String, List<LightingStation>> =
    groupBy { it.district }
        .entries
        .sortedWith(compareBy(UkrainianOrder.strings) { it.key })
        .associate { it.key to it.value }

data class StationSummary(
    val total: Int,
    val problems: Int,
    val currentPowerKw: Double,
    val ratedPowerKw: Double,
    val byStatus: Map<StationStatus, Int>,
    val byType: Map<StationType, Int>
) {
    val online: Int
        get() = byStatus[StationStatus.ONLINE] ?: 0

    val loadPercent: Int
        get() = if (ratedPowerKw <= 0.0) 0 else (currentPowerKw / ratedPowerKw * 100.0).toInt()
}

fun List<LightingStation>.summary(): StationSummary = StationSummary(
    total = size,
    problems = count { it.isProblem },
    currentPowerKw = sumOf { it.currentPowerKw },
    ratedPowerKw = sumOf { it.ratedPowerKw },
    byStatus = groupingBy { it.status }.eachCount(),
    byType = groupingBy { it.type }.eachCount()
)

data class QueryPreset(val title: String, val query: StationQuery)

object QueryPresets {
    val all: List<QueryPreset> = listOf(
        QueryPreset("Усі станції", StationQuery()),
        QueryPreset(
            "Проблемні",
            StationQuery(onlyProblems = true, sortKey = SortKey.STATUS, direction = SortDirection.DESCENDING)
        ),
        QueryPreset("На обслуговуванні", StationQuery(statuses = setOf(StationStatus.MAINTENANCE))),
        QueryPreset("Парки", StationQuery(types = setOf(StationType.PARK))),
        QueryPreset(
            "Найпотужніші",
            StationQuery(
                powerRangeKw = 8.0..30.0,
                sortKey = SortKey.POWER,
                direction = SortDirection.DESCENDING
            )
        )
    )
}

class RecentSearches(private val capacity: Int = 6, initial: List<String> = emptyList()) {
    private val items = ArrayList<String>()

    init {
        initial.asReversed().forEach { add(it) }
    }

    fun add(text: String) {
        val trimmed = text.trim()
        if (trimmed.length < MIN_LENGTH) return
        items.removeAll { SearchText.normalize(it) == SearchText.normalize(trimmed) }
        items.add(0, trimmed)
        while (items.size > capacity) items.removeAt(items.lastIndex)
    }

    fun remove(text: String) {
        items.remove(text)
    }

    fun clear() {
        items.clear()
    }

    fun toList(): List<String> = items.toList()

    companion object {
        const val MIN_LENGTH = 2
    }
}
