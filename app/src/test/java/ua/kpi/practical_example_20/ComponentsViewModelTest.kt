package ua.kpi.practical_example_20

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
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
import ua.kpi.practical_example_20.viewmodel.ComponentsViewModel
import ua.kpi.sensors.FakeFactory
import ua.kpi.sensors.FakeSource
import ua.kpi.sensors.model.SensorChannels
import ua.kpi.sensors.processing.Orientation
import ua.kpi.sensors.processing.OrientationMath
import ua.kpi.sensors.processing.Vector3
import ua.kpi.sensors.source.BatteryInfo
import ua.kpi.sensors.source.MotionSource
import ua.kpi.stations.data.SimulatedStationRepository

private class FakeMotion(
    override val title: String,
    override val accelerometerAvailable: Boolean = true,
    override val orientationAvailable: Boolean = true,
    private val acceleration: Flow<Vector3> = emptyFlow(),
    private val orientation: Flow<Orientation> = emptyFlow()
) : MotionSource {
    override fun acceleration(intervalMs: Long): Flow<Vector3> = acceleration

    override fun orientation(intervalMs: Long): Flow<Orientation> = orientation
}

@OptIn(ExperimentalCoroutinesApi::class)
class ComponentsViewModelTest {

    private val repository = SimulatedStationRepository(latencyMs = 0)
    private val g = OrientationMath.GRAVITY

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.components(real: MotionSource, simulated: MotionSource = FakeMotion("Симуляція")): ComponentsViewModel {
        val viewModel = ComponentsViewModel(
            repository = repository,
            factory = FakeFactory(
                phoneSources = listOf(
                    FakeSource("Спокій", listOf(SensorChannels.PHONE_LIGHT), flow { awaitCancellation() })
                )
            ),
            realMotion = real,
            simulatedMotion = simulated,
            readBattery = { BatteryInfo(55, true) },
            motionIntervalMs = 10L,
            batteryPollMs = 1_000L
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect { } }
        return viewModel
    }

    @Test
    fun orientationAndBatteryArePublished() = runTest {
        val real = FakeMotion("Реальний", orientation = flowOf(Orientation(90.0, 0.0, 0.0)))
        val viewModel = components(real)
        viewModel.start()
        assertEquals(90.0, viewModel.state.value.motion.orientation!!.azimuthDeg, 1e-9)
        assertEquals(55, viewModel.state.value.battery!!.levelPercent)
        assertTrue(viewModel.state.value.battery!!.charging)
        assertTrue(viewModel.state.value.running)
        viewModel.stop()
        assertFalse(viewModel.state.value.running)
    }

    @Test
    fun bubbleFollowsAccelerationAndCanBeCalibrated() = runTest {
        val acceleration = MutableSharedFlow<Vector3>()
        val viewModel = components(FakeMotion("Реальний", acceleration = acceleration))
        viewModel.start()

        acceleration.emit(Vector3(0.0, 0.0, g))
        assertTrue(viewModel.state.value.motion.isLevel)
        assertEquals(0.0, viewModel.state.value.motion.tilt!!.pitchDeg, 1e-9)

        acceleration.emit(Vector3(g * 0.5, 0.0, g))
        val tilted = viewModel.state.value.motion
        assertEquals(0.5, tilted.bubble.x, 1e-9)
        assertFalse(tilted.isLevel)

        viewModel.calibrateLevel()
        assertTrue(viewModel.state.value.motion.calibrated)
        assertEquals(0.0, viewModel.state.value.motion.bubble.x, 1e-9)
        assertTrue(viewModel.state.value.motion.isLevel)

        viewModel.resetCalibration()
        assertFalse(viewModel.state.value.motion.calibrated)
        assertEquals(0.5, viewModel.state.value.motion.bubble.x, 1e-9)
        viewModel.stop()
    }

    @Test
    fun calibrationNeedsAnAccelerationSample() = runTest {
        val viewModel = components(FakeMotion("Реальний"))
        viewModel.calibrateLevel()
        assertFalse(viewModel.state.value.motion.calibrated)
    }

    @Test
    fun missingSensorsAreReported() = runTest {
        val viewModel = components(FakeMotion("Порожній", accelerometerAvailable = false, orientationAvailable = false))
        viewModel.start()
        val motion = viewModel.state.value.motion
        assertFalse(motion.accelerometerAvailable)
        assertFalse(motion.orientationAvailable)
        assertNull(motion.acceleration)
        viewModel.stop()
    }

    @Test
    fun simulationSwitchChangesTheMotionSource() = runTest {
        val real = FakeMotion("Реальний", orientation = flowOf(Orientation(10.0, 0.0, 0.0)))
        val simulated = FakeMotion("Симуляція", orientation = flowOf(Orientation(200.0, 0.0, 0.0)))
        val viewModel = components(real, simulated)
        viewModel.start()
        assertEquals(10.0, viewModel.state.value.motion.orientation!!.azimuthDeg, 1e-9)
        viewModel.setSimulation(true)
        assertEquals(200.0, viewModel.state.value.motion.orientation!!.azimuthDeg, 1e-9)
        assertTrue(viewModel.state.value.monitor.useSimulation)
        viewModel.stop()
    }

    @Test
    fun backgroundStopsAndForegroundRestarts() = runTest {
        val viewModel = components(FakeMotion("Реальний", orientation = flowOf(Orientation(45.0, 0.0, 0.0))))
        viewModel.start()
        viewModel.onBackground()
        assertFalse(viewModel.state.value.running)
        viewModel.onForeground()
        assertTrue(viewModel.state.value.running)
        assertNotNull(viewModel.state.value.motion.orientation)
        viewModel.stop()
    }

    @Test
    fun stationChoicesAreLimited() {
        val viewModel = ComponentsViewModel(
            repository, FakeFactory(), FakeMotion("a"), FakeMotion("b"), { null }
        )
        assertEquals(10, viewModel.stationChoices.size)
    }
}
