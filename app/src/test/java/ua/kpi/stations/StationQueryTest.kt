package ua.kpi.stations

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.stations.data.SampleStations
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.model.StationStatus
import ua.kpi.stations.model.StationType
import ua.kpi.stations.query.QueryPresets
import ua.kpi.stations.query.SortDirection
import ua.kpi.stations.query.SortKey
import ua.kpi.stations.query.StationQuery
import ua.kpi.stations.query.applyQuery
import ua.kpi.stations.query.groupedByDistrict
import ua.kpi.stations.query.summary

class StationQueryTest {

    private val all = SampleStations.all

    private fun ids(list: List<LightingStation>) = list.map { it.id }

    private fun idSet(list: List<LightingStation>) = list.map { it.id }.toSet()

    @Test
    fun emptyQueryReturnsEveryStationSortedByName() {
        val result = all.applyQuery(StationQuery())
        assertEquals(27, result.size)
        assertEquals(listOf(25L, 7L, 9L), ids(result).take(3))
    }

    @Test
    fun textSearchIsCaseInsensitive() {
        assertEquals(listOf(2L), ids(all.applyQuery(StationQuery(text = "хрещатик"))))
        assertEquals(listOf(1L), ids(all.applyQuery(StationQuery(text = "МАЙДАН"))))
    }

    @Test
    fun searchTreatsApostropheVariantsAsEqual() {
        assertEquals(setOf(22L, 23L), idSet(all.applyQuery(StationQuery(text = "Солом’янський"))))
        assertEquals(setOf(22L, 23L), idSet(all.applyQuery(StationQuery(text = "солом'янський"))))
    }

    @Test
    fun everyWordOfTheQueryMustMatch() {
        assertEquals(listOf(10L), ids(all.applyQuery(StationQuery(text = "парк слави"))))
        assertEquals(listOf(10L), ids(all.applyQuery(StationQuery(text = "слави парк"))))
        assertTrue(all.applyQuery(StationQuery(text = "парк неіснуюче")).isEmpty())
    }

    @Test
    fun searchFindsStationsByCode() {
        assertEquals(listOf(7L), ids(all.applyQuery(StationQuery(text = "ШК-07"))))
    }

    @Test
    fun statusFilterKeepsOnlySelectedStatuses() {
        assertEquals(setOf(12L, 27L), idSet(all.applyQuery(StationQuery(statuses = setOf(StationStatus.FAULT)))))
        assertEquals(setOf(15L, 23L), idSet(all.applyQuery(StationQuery(statuses = setOf(StationStatus.OFFLINE)))))
        assertEquals(setOf(6L, 19L), idSet(all.applyQuery(StationQuery(statuses = setOf(StationStatus.MAINTENANCE)))))
        assertEquals(
            setOf(12L, 27L, 6L, 19L),
            idSet(all.applyQuery(StationQuery(statuses = setOf(StationStatus.FAULT, StationStatus.MAINTENANCE))))
        )
    }

    @Test
    fun problemFilterShowsOfflineAndFaultyStations() {
        assertEquals(setOf(12L, 15L, 23L, 27L), idSet(all.applyQuery(StationQuery(onlyProblems = true))))
    }

    @Test
    fun typeAndDistrictFilters() {
        assertEquals(7, all.applyQuery(StationQuery(types = setOf(StationType.PARK))).size)
        assertEquals(
            setOf(14L, 15L, 16L),
            idSet(all.applyQuery(StationQuery(districts = setOf("Оболонський"))))
        )
    }

    @Test
    fun powerRangeFilterUsesRatedPower() {
        val result = all.applyQuery(StationQuery(powerRangeKw = 8.0..30.0))
        assertEquals(setOf(1L, 2L, 8L, 14L, 16L, 17L, 22L), idSet(result))
    }

    @Test
    fun filtersCombineWithLogicalAnd() {
        val query = StationQuery(text = "парк", statuses = setOf(StationStatus.FAULT))
        assertEquals(listOf(27L), ids(all.applyQuery(query)))
    }

    @Test
    fun sortByPowerDescendingPutsLargestFirst() {
        val query = StationQuery(
            powerRangeKw = 8.0..30.0,
            sortKey = SortKey.POWER,
            direction = SortDirection.DESCENDING
        )
        assertEquals(listOf(1L, 14L, 22L, 8L, 2L, 17L, 16L), ids(all.applyQuery(query)))
    }

    @Test
    fun sortByPowerAscendingPutsSmallestFirst() {
        val result = all.applyQuery(StationQuery(sortKey = SortKey.POWER))
        assertEquals(18L, result.first().id)
        assertEquals(1L, result.last().id)
    }

    @Test
    fun sortByCurrentLoadUsesActualPower() {
        val query = StationQuery(sortKey = SortKey.LOAD, direction = SortDirection.DESCENDING)
        assertEquals(listOf(1L, 14L, 8L), ids(all.applyQuery(query)).take(3))
    }

    @Test
    fun sortByStatusPutsWorstFirstAndBreaksTiesByName() {
        val query = StationQuery(sortKey = SortKey.STATUS, direction = SortDirection.DESCENDING)
        assertEquals(listOf(12L, 27L, 23L, 15L), ids(all.applyQuery(query)).take(4))
    }

    @Test
    fun sortByLastSeenDescending() {
        val query = StationQuery(sortKey = SortKey.LAST_SEEN, direction = SortDirection.DESCENDING)
        assertEquals(listOf(15L, 23L, 19L), ids(all.applyQuery(query)).take(3))
    }

    @Test
    fun sortByDistrictThenName() {
        val result = all.applyQuery(StationQuery(sortKey = SortKey.DISTRICT))
        assertEquals(listOf(20L, 21L), ids(result).take(2))
    }

    @Test
    fun sortByDistanceUsesOrigin() {
        val origin = all.first { it.id == 1L }.location
        val result = all.applyQuery(StationQuery(sortKey = SortKey.DISTANCE), origin)
        assertEquals(listOf(1L, 2L, 3L, 7L), ids(result).take(4))
    }

    @Test
    fun sortByDistanceWithoutOriginFallsBackToName() {
        val withDistance = all.applyQuery(StationQuery(sortKey = SortKey.DISTANCE))
        val byName = all.applyQuery(StationQuery(sortKey = SortKey.NAME))
        assertEquals(ids(byName), ids(withDistance))
    }

    @Test
    fun distanceLimitNeedsAnOrigin() {
        val origin = all.first { it.id == 1L }.location
        assertEquals(setOf(1L, 2L), idSet(all.applyQuery(StationQuery(maxDistanceM = 500.0), origin)))
        assertEquals(27, all.applyQuery(StationQuery(maxDistanceM = 500.0), null).size)
    }

    @Test
    fun ukrainianLettersFollowAlphabetOrder() {
        fun named(id: Long, name: String) = all.first().copy(id = id, name = name, district = "Район")
        val stations = listOf(
            named(1, "Яків"),
            named(2, "Іван"),
            named(3, "Їжак"),
            named(4, "Євген"),
            named(5, "Олег")
        )
        val result = stations.applyQuery(StationQuery())
        assertEquals(listOf("Євген", "Іван", "Їжак", "Олег", "Яків"), result.map { it.name })
    }

    @Test
    fun filterCountersAndClearingKeepSorting() {
        val query = StationQuery(
            text = "a",
            statuses = setOf(StationStatus.ONLINE),
            onlyProblems = true,
            sortKey = SortKey.POWER,
            direction = SortDirection.DESCENDING
        )
        assertEquals(3, query.activeFilterCount)
        assertTrue(query.hasFilters)
        assertFalse(StationQuery().hasFilters)
        val cleared = query.cleared()
        assertEquals(0, cleared.activeFilterCount)
        assertEquals(SortKey.POWER, cleared.sortKey)
        assertEquals(SortDirection.DESCENDING, cleared.direction)
        assertEquals(SortDirection.ASCENDING, SortDirection.DESCENDING.toggled())
    }

    @Test
    fun groupingByDistrictIsAlphabetical() {
        val groups = all.groupedByDistrict()
        assertEquals(
            listOf(
                "Голосіївський", "Дарницький", "Деснянський", "Дніпровський", "Оболонський",
                "Печерський", "Подільський", "Святошинський", "Солом'янський", "Шевченківський"
            ),
            groups.keys.toList()
        )
        assertEquals(27, groups.values.sumOf { it.size })
    }

    @Test
    fun summaryAggregatesPowerAndCounts() {
        val summary = all.summary()
        assertEquals(27, summary.total)
        assertEquals(4, summary.problems)
        assertEquals(21, summary.online)
        assertEquals(170.8, summary.ratedPowerKw, 1e-6)
        assertEquals(82.741, summary.currentPowerKw, 1e-6)
        assertEquals(48, summary.loadPercent)
        assertEquals(7, summary.byType[StationType.PARK])
        assertEquals(2, summary.byStatus[StationStatus.MAINTENANCE])
    }

    @Test
    fun presetsProduceExpectedSelections() {
        fun preset(title: String) = QueryPresets.all.first { it.title == title }.query
        assertEquals(setOf(12L, 15L, 23L, 27L), idSet(all.applyQuery(preset("Проблемні"))))
        assertEquals(7, all.applyQuery(preset("Парки")).size)
        assertEquals(27, all.applyQuery(preset("Усі станції")).size)
        assertEquals(setOf(6L, 19L), idSet(all.applyQuery(preset("На обслуговуванні"))))
    }

    @Test
    fun offlineStationsDoNotDrawPower() {
        val offline = all.first { it.id == 15L }
        assertEquals(0.0, offline.currentPowerKw, 1e-9)
        val online = all.first { it.id == 1L }
        assertEquals(8.96, online.currentPowerKw, 1e-9)
    }

    @Test
    fun impossibleCombinationGivesAnEmptyList() {
        val query = StationQuery(
            text = "парк",
            statuses = setOf(StationStatus.ONLINE),
            types = setOf(StationType.FACADE),
            onlyProblems = true
        )
        assertTrue(all.applyQuery(query).isEmpty())
    }

    @Test
    fun clearingFiltersRestoresEveryStation() {
        val query = StationQuery(text = "парк", onlyProblems = true, powerRangeKw = 1.0..2.0)
        assertEquals(all.size, all.applyQuery(query.cleared()).size)
    }

    @Test
    fun largeCatalogueIsFilteredAndSortedConsistently() {
        val template = all.first()
        val big = (1..20_000).map { index ->
            template.copy(
                id = index.toLong(),
                name = "Станція " + (20_001 - index),
                status = if (index % 7 == 0) StationStatus.FAULT else StationStatus.ONLINE,
                ratedPowerKw = (index % 50 + 1).toDouble()
            )
        }
        val result = big.applyQuery(StationQuery(onlyProblems = true, sortKey = SortKey.POWER, direction = SortDirection.DESCENDING))

        assertEquals(big.count { it.status == StationStatus.FAULT }, result.size)
        assertTrue(result.zipWithNext().all { (a, b) -> a.ratedPowerKw >= b.ratedPowerKw })
        assertEquals(big.size, big.applyQuery(StationQuery()).size)
    }
}
