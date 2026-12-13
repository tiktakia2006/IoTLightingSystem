package ua.kpi.practical_example_16

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ua.kpi.practical_example_16.location.LocationSource
import ua.kpi.practical_example_16.location.UserLocation
import ua.kpi.practical_example_16.viewmodel.LocationViewModel
import ua.kpi.stations.data.SimulatedStationRepository
import ua.kpi.stations.geo.GeofenceKind
import ua.kpi.stations.model.GeoPoint

@OptIn(ExperimentalCoroutinesApi::class)
class LocationViewModelTest {

    private class FakeSource(
        override val title: String,
        private val stream: Flow<UserLocation>,
        private val last: UserLocation? = null
    ) : LocationSource {
        override fun updates(intervalMs: Long): Flow<UserLocation> = stream

        override suspend fun lastKnown(): UserLocation? = last
    }

    private val repository = SimulatedStationRepository(latencyMs = 0)
    private val maidan = GeoPoint(50.4501, 30.5234)
    private val deviceUpdates = MutableSharedFlow<UserLocation>()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun location(point: GeoPoint, at: Long = 1_000L) =
        UserLocation(point = point, accuracyM = 5f, speedMps = 0f, timestamp = at)

    private fun TestScope.viewModel(
        device: LocationSource = FakeSource("GPS", deviceUpdates),
        simulator: LocationSource = FakeSource("Симулятор", flowOf(location(maidan, 5L)), location(maidan, 5L))
    ): LocationViewModel {
        val viewModel = LocationViewModel(repository, device, simulator, updateIntervalMs = 10L)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect { } }
        return viewModel
    }

    @Test
    fun initialStateHasNoPositionAndShowsDeviceSource() = runTest {
        val viewModel = viewModel()
        val state = viewModel.state.value
        assertNull(state.location)
        assertNull(state.nearest)
        assertTrue(state.nearby.isEmpty())
        assertFalse(state.tracking)
        assertEquals("GPS", state.sourceTitle)
        assertEquals(27, state.stations.size)
    }

    @Test
    fun trackingPublishesPositionNearestStationAndNearbyList() = runTest {
        val viewModel = viewModel()
        viewModel.startTracking()
        assertTrue(viewModel.state.value.tracking)

        deviceUpdates.emit(location(maidan))

        val state = viewModel.state.value
        assertEquals(maidan, state.location?.point)
        assertEquals(1L, state.nearest?.station?.id)
        assertEquals(listOf(1L, 2L), state.nearby.map { it.station.id })
        assertEquals(listOf(maidan), state.trail)
    }

    @Test
    fun trackingStopsInTheBackgroundAndResumesInTheForeground() = runTest {
        val viewModel = viewModel()
        viewModel.startTracking()
        assertTrue(viewModel.state.value.tracking)

        viewModel.onBackground()
        assertFalse(viewModel.state.value.tracking)

        viewModel.onForeground()
        assertTrue(viewModel.state.value.tracking)
    }

    @Test
    fun aManualStopIsNotUndoneByTheForeground() = runTest {
        val viewModel = viewModel()
        viewModel.startTracking()
        viewModel.stopTracking()
        viewModel.onBackground()
        viewModel.onForeground()
        assertFalse(viewModel.state.value.tracking)
    }

    @Test
    fun enteringStationZoneIsLoggedOnce() = runTest {
        val viewModel = viewModel()
        viewModel.startTracking()

        deviceUpdates.emit(location(maidan, at = 1L))
        deviceUpdates.emit(location(maidan, at = 2L))

        val events = viewModel.state.value.events
        assertEquals(1, events.size)
        assertEquals(GeofenceKind.ENTER, events.first().kind)
        assertEquals(1L, events.first().station.id)
        assertEquals(setOf(1L), viewModel.state.value.insideIds)
    }

    @Test
    fun leavingStationZoneIsLogged() = runTest {
        val viewModel = viewModel()
        viewModel.startTracking()
        deviceUpdates.emit(location(maidan, at = 1L))
        deviceUpdates.emit(location(GeoPoint(50.46, 30.60), at = 2L))

        val kinds = viewModel.state.value.events.map { it.kind }
        assertEquals(listOf(GeofenceKind.EXIT, GeofenceKind.ENTER), kinds)
        assertTrue(viewModel.state.value.insideIds.isEmpty())
    }

    @Test
    fun largerRadiusListsMoreStations() = runTest {
        val viewModel = viewModel()
        viewModel.startTracking()
        deviceUpdates.emit(location(maidan))

        viewModel.setRadius(1_500.0)
        assertEquals(listOf(1L, 2L, 3L, 7L), viewModel.state.value.nearby.map { it.station.id })

        viewModel.setRadius(250.0)
        assertEquals(listOf(1L), viewModel.state.value.nearby.map { it.station.id })
    }

    @Test
    fun problemFilterHidesHealthyStations() = runTest {
        val viewModel = viewModel()
        viewModel.startTracking()
        deviceUpdates.emit(location(maidan))

        viewModel.setOnlyProblems(true)
        assertTrue(viewModel.state.value.nearby.isEmpty())

        viewModel.setRadius(20_000.0)
        assertEquals(setOf(12L, 15L, 23L, 27L), viewModel.state.value.nearby.map { it.station.id }.toSet())
    }

    @Test
    fun selectingNearestStationMarksItSelected() = runTest {
        val viewModel = viewModel()
        viewModel.startTracking()
        deviceUpdates.emit(location(GeoPoint(50.4472, 30.5225)))

        viewModel.selectNearest()

        assertEquals(2L, viewModel.state.value.selectedId)
        assertEquals(2L, viewModel.state.value.selected?.station?.id)
        assertNotNull(viewModel.state.value.selectedStation)
        viewModel.select(null)
        assertNull(viewModel.state.value.selectedId)
    }

    @Test
    fun selectedStationOutsideRadiusStillHasDistance() = runTest {
        val viewModel = viewModel()
        viewModel.startTracking()
        deviceUpdates.emit(location(maidan))
        viewModel.select(22L)
        assertTrue(viewModel.state.value.nearby.none { it.station.id == 22L })
        assertTrue(viewModel.state.value.selected!!.distanceM > 1_000.0)
    }

    @Test
    fun stoppingTrackingKeepsLastPosition() = runTest {
        val viewModel = viewModel()
        viewModel.startTracking()
        deviceUpdates.emit(location(maidan))
        viewModel.stopTracking()

        assertFalse(viewModel.state.value.tracking)
        assertNotNull(viewModel.state.value.location)
    }

    @Test
    fun sourceFailureIsReportedAndStopsTracking() = runTest {
        val failing = FakeSource("GPS", flow { throw SecurityException("no permission") })
        val viewModel = viewModel(device = failing)

        viewModel.startTracking()

        val state = viewModel.state.value
        assertFalse(state.tracking)
        assertEquals("Немає дозволу на доступ до геолокації.", state.error)
        viewModel.clearError()
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun locateOnceUsesLastKnownPosition() = runTest {
        val viewModel = viewModel(device = FakeSource("GPS", deviceUpdates, location(maidan)))
        viewModel.locateOnce()
        assertEquals(maidan, viewModel.state.value.location?.point)
        assertEquals(1L, viewModel.state.value.nearest?.station?.id)
    }

    @Test
    fun locateOnceWithoutLastKnownPositionExplainsWhat() = runTest {
        val viewModel = viewModel()
        viewModel.locateOnce()
        assertNull(viewModel.state.value.location)
        assertNotNull(viewModel.state.value.error)
    }

    @Test
    fun simulatorReplacesTheDeviceSource() = runTest {
        val viewModel = viewModel()
        viewModel.setSimulator(true)
        assertEquals("Симулятор", viewModel.state.value.sourceTitle)

        viewModel.startTracking()

        assertEquals(maidan, viewModel.state.value.location?.point)
        assertEquals(5L, viewModel.state.value.location?.timestamp)
    }

    @Test
    fun switchingSourceResetsPositionAndTrail() = runTest {
        val silentSimulator = FakeSource("Симулятор", MutableSharedFlow())
        val viewModel = viewModel(simulator = silentSimulator)
        viewModel.startTracking()
        deviceUpdates.emit(location(maidan))
        assertNotNull(viewModel.state.value.location)

        viewModel.setSimulator(true)
        assertNull(viewModel.state.value.location)
        assertTrue(viewModel.state.value.trail.isEmpty())
        assertTrue(viewModel.state.value.insideIds.isEmpty())
    }

    @Test
    fun eventsCanBeCleared() = runTest {
        val viewModel = viewModel()
        viewModel.startTracking()
        deviceUpdates.emit(location(maidan))
        assertEquals(1, viewModel.state.value.events.size)
        viewModel.clearEvents()
        assertTrue(viewModel.state.value.events.isEmpty())
    }
}
