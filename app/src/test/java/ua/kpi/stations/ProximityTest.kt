package ua.kpi.stations

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.stations.data.SampleStations
import ua.kpi.stations.geo.GeofenceKind
import ua.kpi.stations.geo.GeofenceMonitor
import ua.kpi.stations.geo.Proximity
import ua.kpi.stations.model.GeoPoint
import ua.kpi.stations.model.LightingStation

class ProximityTest {

    private val stations = SampleStations.all
    private val maidan = stations.first { it.id == 1L }.location

    private fun stationAt(latitude: Double, id: Long = 100L): LightingStation =
        stations.first().copy(id = id, location = GeoPoint(latitude, 30.0))

    @Test
    fun nearestStationFromItsOwnLocationIsItself() {
        val nearest = Proximity.nearest(maidan, stations)
        assertEquals(1L, nearest?.station?.id)
        assertEquals(0.0, nearest!!.distanceM, 1e-6)
    }

    @Test
    fun distancesAreSortedAscending() {
        val list = Proximity.distances(maidan, stations)
        assertEquals(27, list.size)
        assertTrue(list.zipWithNext().all { (a, b) -> a.distanceM <= b.distanceM })
    }

    @Test
    fun withinRadiusKeepsOnlyCloseStations() {
        assertEquals(listOf(1L, 2L), Proximity.within(maidan, stations, 500.0).map { it.station.id })
        assertEquals(listOf(1L, 2L, 3L, 7L), Proximity.within(maidan, stations, 1_500.0).map { it.station.id })
        assertTrue(Proximity.within(GeoPoint(0.0, 0.0), stations, 1_000.0).isEmpty())
    }

    @Test
    fun directionToKpiFromMaidanIsWest() {
        val kpi = Proximity.distances(maidan, stations).first { it.station.id == 4L }
        assertEquals("захід", kpi.direction)
        assertTrue(kpi.distanceM in 4_000.0..5_000.0)
    }

    @Test
    fun nearestOfEmptyListIsNull() {
        assertEquals(null, Proximity.nearest(maidan, emptyList()))
    }

    @Test
    fun geofenceUsesHysteresisBetweenEnterAndExit() {
        val station = stationAt(50.0)
        val monitor = GeofenceMonitor(enterRadiusM = 150.0, exitRadiusM = 200.0)
        val list = listOf(station)

        val enter = monitor.update(GeoPoint(50.001, 30.0), list, 1L)
        assertEquals(listOf(GeofenceKind.ENTER), enter.map { it.kind })
        assertEquals(setOf(100L), monitor.insideIds)

        assertTrue(monitor.update(GeoPoint(50.0015, 30.0), list, 2L).isEmpty())

        val exit = monitor.update(GeoPoint(50.0019, 30.0), list, 3L)
        assertEquals(listOf(GeofenceKind.EXIT), exit.map { it.kind })
        assertTrue(monitor.insideIds.isEmpty())

        val again = monitor.update(GeoPoint(50.0005, 30.0), list, 4L)
        assertEquals(listOf(GeofenceKind.ENTER), again.map { it.kind })
    }

    @Test
    fun geofenceForgetsRemovedStations() {
        val monitor = GeofenceMonitor()
        monitor.update(GeoPoint(50.0005, 30.0), listOf(stationAt(50.0)), 1L)
        assertEquals(setOf(100L), monitor.insideIds)
        monitor.update(GeoPoint(50.0005, 30.0), emptyList(), 2L)
        assertTrue(monitor.insideIds.isEmpty())
        monitor.reset()
        assertTrue(monitor.insideIds.isEmpty())
    }

    @Test
    fun geofenceRejectsExitRadiusSmallerThanEnterRadius() {
        var rejected = false
        try {
            GeofenceMonitor(enterRadiusM = 200.0, exitRadiusM = 100.0)
        } catch (e: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }
}
