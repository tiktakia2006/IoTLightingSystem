package ua.kpi.practical_example_21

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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ua.kpi.animation.AnimationKind
import ua.kpi.animation.AnimationSettings
import ua.kpi.animation.ListSort
import ua.kpi.practical_example_13.telemetry.SimulatedTelemetrySource
import ua.kpi.practical_example_21.viewmodel.AnimatedListViewModel
import ua.kpi.practical_example_21.viewmodel.LiveLabViewModel
import ua.kpi.stations.data.SampleStations
import ua.kpi.stations.data.SimulatedStationRepository
import ua.kpi.stations.model.StationStatus

@OptIn(ExperimentalCoroutinesApi::class)
class Lab21ViewModelsTest {

    private val repository = SimulatedStationRepository(latencyMs = 0)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.list(): AnimatedListViewModel {
        val viewModel = AnimatedListViewModel(repository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect { } }
        return viewModel
    }

    private fun lab(): LiveLabViewModel = LiveLabViewModel(
        repository = repository,
        telemetry = SimulatedTelemetrySource(intervalMs = { 100L }),
        sampleMs = 200L
    )

    @Test
    fun listStartsSortedByLoad() = runTest {
        val state = list().state.value
        assertEquals(SampleStations.all.size, state.stations.size)
        assertEquals(ListSort.LOAD, state.sort)
        assertTrue(state.stations.zipWithNext().all { (a, b) -> a.loadPercent >= b.loadPercent })
    }

    @Test
    fun changingTheSortReordersTheList() = runTest {
        val viewModel = list()
        viewModel.setSort(ListSort.NAME)
        val names = viewModel.state.value.stations.map { it.name.lowercase() }
        assertEquals(names.sorted(), names)
    }

    @Test
    fun onlyOneCardIsExpandedAtATime() = runTest {
        val viewModel = list()
        viewModel.toggleExpanded(1L)
        assertEquals(1L, viewModel.state.value.expandedId)
        viewModel.toggleExpanded(2L)
        assertEquals(2L, viewModel.state.value.expandedId)
        viewModel.toggleExpanded(2L)
        assertNull(viewModel.state.value.expandedId)
    }

    @Test
    fun refreshFinishesAndClearsTheFlag() = runTest {
        val viewModel = list()
        viewModel.refresh()
        runCurrent()
        assertFalse(viewModel.state.value.refreshing)
    }

    @Test
    fun settingsAreClampedAndKeepTheRest() = runTest {
        val viewModel = lab()
        viewModel.setDuration(10)
        assertEquals(LiveLabViewModel.MIN_DURATION_MS, viewModel.state.value.settings.durationMs)
        viewModel.setDuration(99_999)
        assertEquals(LiveLabViewModel.MAX_DURATION_MS, viewModel.state.value.settings.durationMs)
        viewModel.setSpeed(100f)
        assertEquals(AnimationSettings.MAX_SPEED, viewModel.state.value.settings.speed, 0f)
        viewModel.setKind(AnimationKind.SPRING_BOUNCY)
        viewModel.setEnabled(false)
        val settings = viewModel.state.value.settings
        assertEquals(AnimationKind.SPRING_BOUNCY, settings.kind)
        assertFalse(settings.enabled)
        assertEquals(AnimationSettings.MAX_SPEED, settings.speed, 0f)
    }

    @Test
    fun liveLabCollectsRankedStationsAndStops() = runTest {
        val viewModel = lab()
        viewModel.start()
        advanceTimeBy(1_500L)
        runCurrent()
        val running = viewModel.state.value
        assertTrue(running.running)
        assertTrue(running.ratedKw > 0.0)
        assertTrue(running.totalKw > 0.0)
        assertTrue(running.race.isNotEmpty())
        assertTrue(running.race.size <= LiveLabViewModel.RACE_SIZE)
        assertTrue(running.history.isNotEmpty())
        assertEquals(listOf(0, 1, 2, 3, 4, 5).take(running.race.size), running.race.map { it.rank })

        viewModel.stop()
        assertFalse(viewModel.state.value.running)
    }

    @Test
    fun backgroundPausesAndForegroundResumesTheLiveLab() = runTest {
        val viewModel = lab()
        viewModel.start()
        advanceTimeBy(500L)
        runCurrent()
        viewModel.onBackground()
        assertFalse(viewModel.state.value.running)
        viewModel.onForeground()
        assertTrue(viewModel.state.value.running)
        viewModel.stop()
        viewModel.onForeground()
        assertFalse(viewModel.state.value.running)
    }

    @Test
    fun liveLabDoesNotStartWithoutOnlineStations() = runTest {
        SampleStations.all
            .filter { it.status == StationStatus.ONLINE }
            .forEach { repository.setStatus(it.id, StationStatus.OFFLINE) }
        val viewModel = lab()
        viewModel.start()
        assertFalse(viewModel.state.value.running)
    }
}
