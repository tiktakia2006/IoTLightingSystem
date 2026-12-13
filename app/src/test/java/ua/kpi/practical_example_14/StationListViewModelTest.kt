package ua.kpi.practical_example_14

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ua.kpi.practical_example_14.viewmodel.StationListViewModel
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.stations.data.SimulatedStationRepository
import ua.kpi.stations.model.GeoPoint
import ua.kpi.stations.model.StationStatus
import ua.kpi.stations.model.StationType

@OptIn(ExperimentalCoroutinesApi::class)
class StationListViewModelTest {

    private val repository = SimulatedStationRepository(latencyMs = 0)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(): StationListViewModel {
        val viewModel = StationListViewModel(repository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect { } }
        return viewModel
    }

    @Test
    fun stateExposesGroupedStationsAndSummary() = runTest {
        val viewModel = viewModel()
        val state = viewModel.state.value
        assertEquals(27, state.stations.size)
        assertEquals(10, state.grouped.size)
        assertEquals(27, state.summary.total)
        assertEquals(27, state.grouped.values.sumOf { it.size })
    }

    @Test
    fun addedStationAppearsSelectedAndAnnounced() = runTest {
        val viewModel = viewModel()
        viewModel.addStation("Нова станція", "Подільський", StationType.PARK, 12, 3.0)

        val state = viewModel.state.value
        assertEquals(28, state.stations.size)
        assertEquals(28L, state.selectedId)
        assertEquals("Нова станція", state.selected?.name)
        assertTrue(state.event!!.text.contains("додано"))
        assertTrue(state.grouped.getValue("Подільський").any { it.id == 28L })
    }

    @Test
    fun explicitCoordinatesAreUsedForTheNewStation() = runTest {
        val viewModel = viewModel()
        val chosen = GeoPoint(50.4501, 30.5234)
        viewModel.addStation("Нова станція", "Подільський", StationType.PARK, 12, 3.0, chosen)

        assertEquals(chosen, viewModel.state.value.selected?.location)
    }

    @Test
    fun invalidStationProducesValidationEvent() = runTest {
        val viewModel = viewModel()
        viewModel.addStation(" ", "Подільський", StationType.PARK, 12, 3.0)

        val event = viewModel.state.value.event
        assertNotNull(event)
        assertTrue(event!!.error is AppError.Validation)
        assertEquals(27, viewModel.state.value.stations.size)
    }

    @Test
    fun removingSelectedStationClearsSelection() = runTest {
        val viewModel = viewModel()
        viewModel.select(1L)
        assertEquals(1L, viewModel.state.value.selectedId)

        viewModel.remove(viewModel.state.value.stations.first { it.id == 1L })

        assertNull(viewModel.state.value.selectedId)
        assertEquals(26, viewModel.state.value.stations.size)
    }

    @Test
    fun expandedStateIsToggled() = runTest {
        val viewModel = viewModel()
        viewModel.toggleExpanded(3L)
        assertEquals(setOf(3L), viewModel.state.value.expandedIds)
        viewModel.toggleExpanded(3L)
        assertTrue(viewModel.state.value.expandedIds.isEmpty())
    }

    @Test
    fun maintenanceToggleSwitchesStatusBackAndForth() = runTest {
        val viewModel = viewModel()
        val station = viewModel.state.value.stations.first { it.id == 1L }

        viewModel.toggleMaintenance(station)
        assertEquals(StationStatus.MAINTENANCE, viewModel.state.value.stations.first { it.id == 1L }.status)

        viewModel.toggleMaintenance(viewModel.state.value.stations.first { it.id == 1L })
        assertEquals(StationStatus.ONLINE, viewModel.state.value.stations.first { it.id == 1L }.status)
    }

    @Test
    fun modeChangeUpdatesLoad() = runTest {
        val viewModel = viewModel()
        viewModel.setMode(viewModel.state.value.stations.first { it.id == 1L }, LightingMode.DAY)
        assertEquals(LightingMode.DAY.brightness, viewModel.state.value.stations.first { it.id == 1L }.loadPercent)
    }

    @Test
    fun unavailableHubIsReportedAsConnectionError() = runTest {
        val viewModel = viewModel()
        repository.setAvailable(false)
        viewModel.refresh()
        assertEquals(AppError.NoConnection, viewModel.state.value.event?.error)
    }

    @Test
    fun shownEventIsCleared() = runTest {
        val viewModel = viewModel()
        viewModel.refresh()
        val event = viewModel.state.value.event
        assertNotNull(event)
        viewModel.eventShown(event!!.id)
        assertNull(viewModel.state.value.event)
    }
}
