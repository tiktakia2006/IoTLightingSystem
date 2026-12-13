package ua.kpi.practical_example_16

import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.practical_example_16.location.MapIntents
import ua.kpi.practical_example_16.location.RouteWalker
import ua.kpi.practical_example_16.location.SimulatedLocationSource
import ua.kpi.stations.data.SampleStations
import ua.kpi.stations.geo.GeoMath
import ua.kpi.stations.model.GeoPoint

class LocationTest {

    private val start = GeoPoint(50.0, 30.0)
    private val end = GeoPoint(50.01, 30.0)

    @Test
    fun walkerMovesAlongTheSegmentAtTheGivenSpeed() {
        val walker = RouteWalker(listOf(start, end), speedMps = 100.0)
        val first = walker.step(5.0)
        assertEquals(500.0, GeoMath.distanceMeters(start, first), 1.0)
        val second = walker.step(5.0)
        assertEquals(1_000.0, GeoMath.distanceMeters(start, second), 1.5)
    }

    @Test
    fun walkerTurnsAroundAtTheEndOfTheRoute() {
        val walker = RouteWalker(listOf(start, end), speedMps = 100.0)
        walker.step(10.0)
        val position = walker.step(2.0)
        assertEquals(1_024.0, GeoMath.distanceMeters(start, position), 2.0)
    }

    @Test
    fun walkerNeverLeavesTheRouteArea() {
        val walker = RouteWalker(listOf(start, end), speedMps = 55.0)
        repeat(500) {
            val point = walker.step(1.0)
            assertTrue(point.latitude in 49.9999..50.0101)
        }
    }

    @Test
    fun walkerRejectsDegenerateInput() {
        var rejected = 0
        try {
            RouteWalker(listOf(start), 10.0)
        } catch (e: IllegalArgumentException) {
            rejected++
        }
        try {
            RouteWalker(listOf(start, end), 0.0)
        } catch (e: IllegalArgumentException) {
            rejected++
        }
        assertEquals(2, rejected)
    }

    @Test
    fun walkerSurvivesRoutesWithRepeatedPoints() {
        val walker = RouteWalker(listOf(start, start, start), speedMps = 10.0)
        val point = walker.step(1.0)
        assertEquals(start, point)
    }

    @Test
    fun simulatedSourceEmitsMovingPositionsWithVirtualClock() = runTest {
        val source = SimulatedLocationSource(listOf(start, end), speedMps = 10.0, clock = { testScheduler.currentTime })
        val updates = source.updates(1_000L).take(3).toList()

        assertEquals(listOf(0L, 1_000L, 2_000L), updates.map { it.timestamp })
        assertTrue(updates.all { it.simulated && it.accuracyM == 8f })
        assertEquals(10.0, GeoMath.distanceMeters(updates[0].point, updates[1].point), 0.5)
        assertEquals(10.0, GeoMath.distanceMeters(updates[1].point, updates[2].point), 0.5)
    }

    @Test
    fun simulatedSourceKnowsItsStartingPoint() = runTest {
        val source = SimulatedLocationSource(listOf(start, end))
        assertEquals(start, source.lastKnown().point)
    }

    @Test
    fun navigationLinkUsesDotAsDecimalSeparator() {
        val station = SampleStations.all.first { it.id == 1L }
        assertEquals("google.navigation:q=50.450100,30.523400&mode=w", MapIntents.navigationUri(station))
    }
}
