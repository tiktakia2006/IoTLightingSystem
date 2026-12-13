package ua.kpi.practical_example_17

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ua.kpi.practical_example_17.viewmodel.SensorMonitorViewModel
import ua.kpi.sensors.FakeFactory
import ua.kpi.sensors.FakeSource
import ua.kpi.sensors.model.SensorChannels
import ua.kpi.sensors.model.SensorReading
import ua.kpi.stations.data.SimulatedStationRepository
import ua.kpi.stations.model.StationStatus

@OptIn(ExperimentalCoroutinesApi::class)
class SensorMonitorViewModelTest {

    private val repository = SimulatedStationRepository(latencyMs = 0)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun lightSource(value: Double) = FakeSource(
        "Світло",
        listOf(SensorChannels.PHONE_LIGHT),
        flow {
            emit(SensorReading(SensorChannels.PHONE_LIGHT.id, value, 0L))
            awaitCancellation()
        }
    )

    @Test
    fun startPublishesReadingsFromTheFactory() = runTest {
        val viewModel = SensorMonitorViewModel(repository, FakeFactory(phoneSources = listOf(lightSource(250.0))))
        viewModel.start()
        assertTrue(viewModel.state.value.running)
        assertEquals(250.0, viewModel.state.value.board.value(SensorChannels.PHONE_LIGHT.id)!!, 1e-9)
        viewModel.stop()
        assertFalse(viewModel.state.value.running)
    }

    @Test
    fun deviceSummaryComesFromTheFactory() {
        val viewModel = SensorMonitorViewModel(repository, FakeFactory())
        assertEquals(3, viewModel.summary.total)
        assertTrue(viewModel.summary.light)
    }

    @Test
    fun stationChoicesSkipSilentStations() {
        val viewModel = SensorMonitorViewModel(repository, FakeFactory())
        val choices = viewModel.stationChoices
        assertEquals(10, choices.size)
        assertTrue(choices.all { it.status == StationStatus.ONLINE || it.status == StationStatus.MAINTENANCE })
    }

    @Test
    fun settingsAreForwardedToTheMonitor() = runTest {
        val viewModel = SensorMonitorViewModel(repository, FakeFactory())
        viewModel.setSimulation(true)
        viewModel.setInterval(500L)
        viewModel.selectStation(1L)
        viewModel.setAutoControl(true)
        val state = viewModel.state.value
        assertTrue(state.useSimulation)
        assertEquals(500L, state.intervalMs)
        assertEquals(1L, state.stationId)
        assertTrue(state.autoControl)
    }

    @Test
    fun backgroundPausesAndForegroundResumes() = runTest {
        val viewModel = SensorMonitorViewModel(repository, FakeFactory(phoneSources = listOf(lightSource(100.0))))
        viewModel.start()
        viewModel.onBackground()
        assertFalse(viewModel.state.value.running)
        viewModel.onForeground()
        assertTrue(viewModel.state.value.running)
        viewModel.stop()
    }
}
