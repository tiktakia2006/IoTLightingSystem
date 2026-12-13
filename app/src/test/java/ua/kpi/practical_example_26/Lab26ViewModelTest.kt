package ua.kpi.practical_example_26

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import ua.kpi.practical_example_26.viewmodel.ResourceViewModel
import ua.kpi.resources.FrameStats
import ua.kpi.resources.LoadScenario
import ua.kpi.resources.NetworkKind
import ua.kpi.resources.ResourceSnapshot
import ua.kpi.resources.ResourceSource
import ua.kpi.resources.UiProfile

@OptIn(ExperimentalCoroutinesApi::class)
class Lab26ViewModelTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FixedSource(private val cpu: Double = 20.0) : ResourceSource {
        var calls = 0
        override fun sample(nowMs: Long): ResourceSnapshot {
            calls++
            return ResourceSnapshot(nowMs, cpu, 100.0, 256.0, 50.0, false, 80, false, NetworkKind.WIFI, 10.0, 2.0)
        }
    }

    private fun viewModel(source: FixedSource = FixedSource()) = ResourceViewModel(realSource = { source }, sampler = Dispatchers.Main)

    @Test
    fun startCollectsSamplesAtTheProfileInterval() = runTest {
        val source = FixedSource()
        val vm = viewModel(source)
        vm.start()
        advanceTimeBy(3_500L)
        runCurrent()
        assertTrue(vm.state.value.running)
        assertEquals(4, source.calls)
        assertEquals(4, vm.state.value.history.size)
        assertEquals(20.0, vm.state.value.averageCpu, 1e-9)
        assertEquals(UiProfile.FULL, vm.state.value.profile)
        vm.stop()
        assertFalse(vm.state.value.running)
    }

    @Test
    fun aHeavyScenarioSwitchesToTheEconomyProfileAndSlowsDown() = runTest {
        val vm = viewModel()
        vm.setSimulation(true)
        vm.setScenario(LoadScenario.HIGH_LOAD)
        vm.start()
        advanceTimeBy(1_500L)
        runCurrent()
        assertEquals(UiProfile.ECONOMY, vm.state.value.profile)
        assertEquals(2, vm.state.value.history.size)
        advanceTimeBy(4_000L)
        runCurrent()
        assertEquals(2, vm.state.value.history.size)
        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(3, vm.state.value.history.size)
        assertTrue(vm.state.value.peakCpu >= 84.0)
        vm.stop()
    }

    @Test
    fun aManualProfileOverridesTheAdaptiveChoice() = runTest {
        val vm = viewModel()
        vm.setManualProfile(UiProfile.ECONOMY)
        assertEquals(UiProfile.ECONOMY, vm.state.value.profile)
        vm.start()
        advanceTimeBy(100L)
        runCurrent()
        assertEquals(UiProfile.ECONOMY, vm.state.value.profile)
        vm.setManualProfile(null)
        assertEquals(UiProfile.ECONOMY, vm.state.value.profile)
        vm.stop()
    }

    @Test
    fun switchingTheSourceRestartsACollectionInProgress() = runTest {
        val vm = viewModel()
        vm.start()
        advanceTimeBy(1_500L)
        runCurrent()
        vm.setSimulation(true)
        assertTrue(vm.state.value.running)
        assertEquals(1, vm.state.value.history.size)
        vm.stop()
    }

    @Test
    fun theHistoryIsCappedAtTheLimit() = runTest {
        val vm = viewModel()
        vm.start()
        advanceTimeBy(130_000L)
        runCurrent()
        assertEquals(ResourceViewModel.MAX_HISTORY, vm.state.value.history.size)
        vm.stop()
    }

    @Test
    fun backgroundPausesAndForegroundResumes() = runTest {
        val vm = viewModel()
        vm.start()
        advanceTimeBy(500L)
        runCurrent()
        val before = vm.state.value.history.size
        assertTrue(before >= 1)
        vm.onBackground()
        assertFalse(vm.state.value.running)
        vm.onForeground()
        assertTrue(vm.state.value.running)
        assertTrue(vm.state.value.history.size > before)
        vm.stop()
        vm.onForeground()
        assertFalse(vm.state.value.running)
    }

    @Test
    fun framesAndCsvAreExposed() = runTest {
        val vm = viewModel()
        vm.onFrameStats(FrameStats(58.0, 3.0, 30))
        assertEquals(58.0, vm.state.value.frames!!.fps, 1e-9)
        assertTrue(vm.csv().startsWith("timestamp_ms,cpu_percent"))
        vm.start()
        advanceTimeBy(200L)
        runCurrent()
        assertEquals(2, vm.csv().trim().lines().size)
        vm.stop()
    }
    @Test
    fun samplingFailureStopsMonitoringAndExposesAnError() = runTest {
        val failing = object : ResourceSource {
            override fun sample(nowMs: Long): ResourceSnapshot {
                throw IllegalStateException("Джерело недоступне")
            }
        }
        val vm = ResourceViewModel(realSource = { failing }, sampler = Dispatchers.Main)

        vm.start()
        runCurrent()

        assertFalse(vm.state.value.running)
        assertEquals("Джерело недоступне", vm.state.value.error)
        vm.stop()
        assertFalse(vm.state.value.running)
    }

    @Test
    fun sourceInitializationFailureIsReportedWithoutStarting() = runTest {
        val vm = ResourceViewModel(
            realSource = { throw IllegalStateException("Не вдалося створити джерело") },
            sampler = Dispatchers.Main
        )

        vm.start()

        assertFalse(vm.state.value.running)
        assertEquals("Не вдалося створити джерело", vm.state.value.error)
    }

}
