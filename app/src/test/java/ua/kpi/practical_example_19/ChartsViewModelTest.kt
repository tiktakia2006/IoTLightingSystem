package ua.kpi.practical_example_19

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ua.kpi.charts.EnergyAnalytics
import ua.kpi.practical_example_13.telemetry.TelemetryEnvironment
import ua.kpi.practical_example_19.composables.slicesFor
import ua.kpi.practical_example_19.viewmodel.ChartPeriod
import ua.kpi.practical_example_19.viewmodel.ChartsViewModel
import ua.kpi.practical_example_19.viewmodel.Distribution
import ua.kpi.stations.data.SampleStations
import ua.kpi.stations.data.SimulatedStationRepository
import ua.kpi.stations.model.StationStatus

@OptIn(ExperimentalCoroutinesApi::class)
class ChartsViewModelTest {

    private val repository = SimulatedStationRepository(latencyMs = 0)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.charts(): ChartsViewModel {
        val viewModel = ChartsViewModel(repository, TelemetryEnvironment(initialIntervalMs = 100L), liveSampleMs = 500L)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect { } }
        return viewModel
    }

    @Test
    fun stateContainsAnalyticsForAllStations() = runTest {
        val state = charts().state.value
        assertEquals(24, state.hourly.size)
        assertEquals(7, state.weekly.size)
        assertEquals(EnergyAnalytics.summary(SampleStations.all).energyKwh, state.summary.energyKwh, 1e-9)
        assertEquals(10, state.byDistrict.size)
        assertEquals(27, state.statusCounts.values.sum())
        assertEquals(21, state.statusCounts[StationStatus.ONLINE])
        assertEquals(6, state.typeCounts.size)
    }

    @Test
    fun periodAndDistributionAreSelectable() = runTest {
        val viewModel = charts()
        assertEquals(ChartPeriod.DAY, viewModel.state.value.period)
        viewModel.setPeriod(ChartPeriod.WEEK)
        assertEquals(ChartPeriod.WEEK, viewModel.state.value.period)
        viewModel.setDistribution(Distribution.TYPE)
        assertEquals(Distribution.TYPE, viewModel.state.value.distribution)
        assertEquals(6, slicesFor(viewModel.state.value).size)
        viewModel.setDistribution(Distribution.STATUS)
        assertEquals(4, slicesFor(viewModel.state.value).size)
    }

    @Test
    fun analyticsFollowStationChanges() = runTest {
        val viewModel = charts()
        val before = viewModel.state.value.summary.energyKwh
        repository.setStatus(1L, StationStatus.MAINTENANCE)
        assertTrue(viewModel.state.value.summary.energyKwh < before)
        assertEquals(2 + 1, viewModel.state.value.statusCounts[StationStatus.MAINTENANCE])
    }

    @Test
    fun liveChartCollectsSamplesUntilStopped() = runTest {
        val viewModel = charts()
        viewModel.startLive()
        assertTrue(viewModel.state.value.liveRunning)
        advanceTimeBy(1_700L)
        runCurrent()
        assertTrue(viewModel.state.value.live.size >= 2)
        assertTrue(viewModel.state.value.live.all { it.powerKw > 0.0 })

        viewModel.stopLive()
        assertFalse(viewModel.state.value.liveRunning)
        val size = viewModel.state.value.live.size
        advanceTimeBy(2_000L)
        runCurrent()
        assertEquals(size, viewModel.state.value.live.size)
    }

    @Test
    fun backgroundPausesLiveAndForegroundResumesIt() = runTest {
        val viewModel = charts()
        viewModel.startLive()
        advanceTimeBy(1_700L)
        runCurrent()

        viewModel.onBackground()
        assertFalse(viewModel.state.value.liveRunning)
        val size = viewModel.state.value.live.size
        advanceTimeBy(2_000L)
        runCurrent()
        assertEquals(size, viewModel.state.value.live.size)

        viewModel.onForeground()
        assertTrue(viewModel.state.value.liveRunning)

        viewModel.stopLive()
        viewModel.onForeground()
        assertFalse(viewModel.state.value.liveRunning)
    }

    @Test
    fun stoppedLiveStaysStoppedInTheForeground() = runTest {
        val viewModel = charts()
        viewModel.onForeground()
        assertFalse(viewModel.state.value.liveRunning)
    }

    @Test
    fun liveDoesNotStartWithoutOnlineStations() = runTest {
        SampleStations.all
            .filter { it.status == StationStatus.ONLINE }
            .forEach { repository.setStatus(it.id, StationStatus.OFFLINE) }
        val viewModel = charts()
        viewModel.startLive()
        assertFalse(viewModel.state.value.liveRunning)
    }
}
