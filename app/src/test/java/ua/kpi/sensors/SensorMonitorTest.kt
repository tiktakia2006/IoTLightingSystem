package ua.kpi.sensors

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.practical_example_9.domain.Outcome
import ua.kpi.sensors.model.SensorChannel
import ua.kpi.sensors.model.SensorChannels
import ua.kpi.sensors.model.SensorReading
import ua.kpi.sensors.model.ThresholdStatus
import ua.kpi.sensors.processing.SensorAlert
import ua.kpi.stations.data.SimulatedStationRepository
import ua.kpi.stations.data.StationRepository
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.model.NewStation
import ua.kpi.stations.model.StationStatus

class SensorMonitorTest {

    private val light = SensorChannels.PHONE_LIGHT
    private val temperature = SensorChannels.PHONE_TEMPERATURE
    private val repository = SimulatedStationRepository(latencyMs = 0)

    private fun script(vararg steps: Pair<Long, SensorReading>): Flow<SensorReading> = flow {
        var last = 0L
        for ((time, reading) in steps) {
            delay(time - last)
            last = time
            emit(reading)
        }
        awaitCancellation()
    }

    private fun lux(value: Double) = SensorReading(light.id, value, 0L)

    private fun TestScope.monitor(
        factory: FakeFactory,
        alerts: MutableList<Pair<SensorAlert, SensorChannel>> = ArrayList(),
        stationRepository: StationRepository = repository
    ) = SensorMonitor(
        scope = backgroundScope,
        repository = stationRepository,
        factory = factory,
        clock = { testScheduler.currentTime },
        onAlert = { alert, channel -> alerts.add(alert to channel) }
    )

    @Test
    fun startPublishesReadingsAndLightAdvice() = runTest {
        val source = FakeSource("Світло", listOf(light), script(100L to lux(500.0), 200L to lux(1_500.0), 300L to lux(10.0)))
        val monitor = monitor(FakeFactory(phoneSources = listOf(source)))

        monitor.start()
        runCurrent()
        assertTrue(monitor.state.value.running)

        advanceTimeBy(150L)
        runCurrent()
        assertEquals(500.0, monitor.state.value.board.value(light.id)!!, 1e-9)
        assertEquals(LightingMode.EVENING, monitor.state.value.advisedMode)

        advanceTimeBy(100L)
        runCurrent()
        assertEquals(LightingMode.DAY, monitor.state.value.advisedMode)

        advanceTimeBy(100L)
        runCurrent()
        assertEquals(LightingMode.NIGHT, monitor.state.value.advisedMode)
    }

    @Test
    fun alertsAreLoggedAndForwarded() = runTest {
        val source = FakeSource("Акумулятор", listOf(temperature), script(10L to SensorReading(temperature.id, 41.0, 0L), 20L to SensorReading(temperature.id, 46.0, 0L)))
        val alerts = ArrayList<Pair<SensorAlert, SensorChannel>>()
        val monitor = monitor(FakeFactory(phoneSources = listOf(source)), alerts)

        monitor.start()
        advanceTimeBy(30L)
        runCurrent()

        assertEquals(listOf(ThresholdStatus.WARNING, ThresholdStatus.CRITICAL), alerts.map { it.first.status })
        assertEquals(temperature.id, alerts.first().second.id)
        assertEquals(2, monitor.state.value.events.size)
        assertEquals(ThresholdStatus.CRITICAL, monitor.state.value.events.first().level)
    }

    @Test
    fun autoControlSwitchesStationMode() = runTest {
        val source = FakeSource("Світло", listOf(light), script(100L to lux(1_500.0)))
        val monitor = monitor(FakeFactory(phoneSources = listOf(source)))

        monitor.selectStation(1L)
        monitor.setAutoControl(true)
        monitor.start()
        advanceTimeBy(150L)
        runCurrent()

        val station = repository.stations.value.first { it.id == 1L }
        assertEquals(LightingMode.DAY, station.mode)
        assertEquals(LightingMode.DAY.brightness, station.loadPercent)
        assertTrue(monitor.state.value.events.any { it.text.contains("переведено в режим «День»") })
    }

    @Test
    fun failedAutoControlIsRetriedAfterTheDelay() = runTest {
        val source = FakeSource(
            "Світло",
            listOf(light),
            script(100L to lux(1_500.0), 200L to lux(1_500.0), 6_000L to lux(1_500.0))
        )
        val monitor = monitor(FakeFactory(phoneSources = listOf(source)))

        monitor.selectStation(99_999L)
        monitor.setAutoControl(true)
        monitor.start()
        advanceTimeBy(300L)
        runCurrent()
        val early = monitor.state.value.events.count { it.text.contains("Не вдалося змінити режим") }
        assertTrue(early <= 1)

        advanceTimeBy(6_000L)
        runCurrent()
        val late = monitor.state.value.events.count { it.text.contains("Не вдалося змінити режим") }
        assertEquals(2, late)
    }

    @Test
    fun autoControlNeedsASelectedStation() = runTest {
        val monitor = monitor(FakeFactory())
        monitor.setAutoControl(true)
        assertFalse(monitor.state.value.autoControl)
        monitor.selectStation(1L)
        monitor.setAutoControl(true)
        assertTrue(monitor.state.value.autoControl)
        monitor.selectStation(null)
        assertFalse(monitor.state.value.autoControl)
    }

    @Test
    fun adviceIsGivenWithoutControllingStationWhenAutoIsOff() = runTest {
        val source = FakeSource("Світло", listOf(light), script(100L to lux(1_500.0)))
        val monitor = monitor(FakeFactory(phoneSources = listOf(source)))
        val before = repository.stations.value.first { it.id == 1L }.mode

        monitor.selectStation(1L)
        monitor.start()
        advanceTimeBy(150L)
        runCurrent()

        assertEquals(LightingMode.DAY, monitor.state.value.advisedMode)
        assertEquals(before, repository.stations.value.first { it.id == 1L }.mode)
    }

    @Test
    fun stopAndBackgroundHandling() = runTest {
        val source = FakeSource("Світло", listOf(light), script(10L to lux(300.0)))
        val monitor = monitor(FakeFactory(phoneSources = listOf(source)))

        monitor.start()
        advanceTimeBy(20L)
        runCurrent()
        assertEquals(1, monitor.state.value.board.state(light.id)!!.count)

        monitor.onBackground()
        runCurrent()
        assertFalse(monitor.state.value.running)

        monitor.onForeground()
        runCurrent()
        assertTrue(monitor.state.value.running)
        assertEquals(1, monitor.state.value.board.state(light.id)!!.count)

        monitor.stop()
        monitor.onForeground()
        runCurrent()
        assertFalse(monitor.state.value.running)
    }

    @Test
    fun intervalIsClampedAndPassedToStationSources() = runTest {
        val factory = FakeFactory()
        val monitor = monitor(factory)
        monitor.setInterval(1L)
        assertEquals(SensorMonitor.MIN_INTERVAL_MS, monitor.state.value.intervalMs)
        monitor.setInterval(60_000L)
        assertEquals(SensorMonitor.MAX_INTERVAL_MS, monitor.state.value.intervalMs)

        monitor.setInterval(500L)
        monitor.selectStation(1L)
        monitor.start()
        runCurrent()
        assertEquals(500L, factory.lastStationInterval)
    }

    @Test
    fun unavailableSourcesAreListed() = runTest {
        val missing = FakeSource("Датчик світла", listOf(light), isAvailable = false)
        val monitor = monitor(FakeFactory(phoneSources = listOf(missing)))
        monitor.start()
        runCurrent()
        assertEquals(listOf("Датчик світла"), monitor.state.value.unavailable)
    }

    @Test
    fun simulationSwitchUsesSimulatedSources() = runTest {
        val real = FakeSource("Реальний", listOf(light), script(10L to lux(100.0)))
        val simulated = FakeSource("Симуляція", listOf(light), script(10L to lux(900.0)))
        val monitor = monitor(FakeFactory(phoneSources = listOf(real), simulatedSources = listOf(simulated)))

        monitor.setSimulation(true)
        monitor.start()
        advanceTimeBy(20L)
        runCurrent()

        assertEquals(900.0, monitor.state.value.board.value(light.id)!!, 1e-9)
        assertTrue(monitor.state.value.useSimulation)
    }

    @Test
    fun sourceErrorsAreRecorded() = runTest {
        val failing = FakeSource("Збійний", listOf(light), flow { throw IllegalStateException("відмова") })
        val monitor = monitor(FakeFactory(phoneSources = listOf(failing)))
        monitor.start()
        runCurrent()
        assertEquals(listOf("Збійний: відмова"), monitor.state.value.errors)
    }

    @Test
    fun eventsCanBeCleared() = runTest {
        val source = FakeSource("Акумулятор", listOf(temperature), script(10L to SensorReading(temperature.id, 50.0, 0L)))
        val monitor = monitor(FakeFactory(phoneSources = listOf(source)))
        monitor.start()
        advanceTimeBy(20L)
        runCurrent()
        assertTrue(monitor.state.value.events.isNotEmpty())
        monitor.clearEvents()
        assertTrue(monitor.state.value.events.isEmpty())
    }
    @Test
    fun unexpectedAutoControlFailureIsLoggedAndCanBeRetried() = runTest {
        val source = FakeSource(
            "Світло",
            listOf(light),
            script(100L to lux(1_500.0), 200L to lux(1_500.0), 6_000L to lux(1_500.0))
        )
        var calls = 0
        val flakyRepository = object : StationRepository {
            override val stations = repository.stations
            override suspend fun refresh() = repository.refresh()
            override suspend fun add(draft: NewStation) = repository.add(draft)
            override suspend fun remove(id: Long) = repository.remove(id)
            override suspend fun setStatus(id: Long, status: StationStatus) = repository.setStatus(id, status)
            override suspend fun setMode(id: Long, mode: LightingMode): Outcome<LightingStation> {
                calls++
                if (calls == 1) throw IllegalStateException("тимчасовий збій")
                return repository.setMode(id, mode)
            }
        }
        val monitor = monitor(FakeFactory(phoneSources = listOf(source)), stationRepository = flakyRepository)

        monitor.selectStation(1L)
        monitor.setAutoControl(true)
        monitor.start()
        advanceTimeBy(6_200L)
        runCurrent()

        assertEquals(2, calls)
        assertEquals(LightingMode.DAY, repository.stations.value.first { it.id == 1L }.mode)
        assertTrue(monitor.state.value.events.any { it.text.contains("тимчасовий збій") })
        assertTrue(monitor.state.value.events.any { it.text.contains("переведено в режим «День»") })
        monitor.stop()
    }

    @Test
    fun sensorSourceInitializationFailureDoesNotCrashTheMonitor() = runTest {
        val failingFactory = object : ua.kpi.sensors.source.SensorSourceFactory {
            override fun phone(): List<ua.kpi.sensors.source.SensorSource> = throw IllegalStateException("датчик недоступний")
            override fun simulatedPhone(): List<ua.kpi.sensors.source.SensorSource> = emptyList()
            override fun station(station: LightingStation, intervalMs: Long): ua.kpi.sensors.source.SensorSource =
                FakeSource("Станція ${station.code}", emptyList())
            override fun summary() = ua.kpi.sensors.source.DeviceSensorSummary(total = 0, light = false)
        }
        val monitor = monitor(failingFactory)

        monitor.start()

        assertFalse(monitor.state.value.running)
        assertTrue(monitor.state.value.errors.any { it.contains("датчик недоступний") })
        assertFalse(monitor.isRunning)
    }

    @Test
    fun autoControlCorrectsAModeChangedOutsideTheMonitor() = runTest {
        val source = FakeSource(
            "Світло",
            listOf(light),
            script(100L to lux(1_500.0), 500L to lux(1_500.0))
        )
        val monitor = monitor(FakeFactory(phoneSources = listOf(source)))
        monitor.selectStation(1L)
        monitor.setAutoControl(true)
        monitor.start()
        advanceTimeBy(200L)
        runCurrent()
        assertEquals(LightingMode.DAY, repository.stations.value.first { it.id == 1L }.mode)

        repository.setMode(1L, LightingMode.EVENING)
        advanceTimeBy(400L)
        runCurrent()

        assertEquals(LightingMode.DAY, repository.stations.value.first { it.id == 1L }.mode)
        monitor.stop()
    }

    @Test
    fun disablingAutoControlCancelsAnInFlightModeChange() = runTest {
        val source = FakeSource("Світло", listOf(light), script(100L to lux(1_500.0)))
        val requestStarted = CompletableDeferred<Unit>()
        val blockingRepository = object : StationRepository {
            override val stations = repository.stations
            override suspend fun refresh() = repository.refresh()
            override suspend fun add(draft: NewStation) = repository.add(draft)
            override suspend fun remove(id: Long) = repository.remove(id)
            override suspend fun setStatus(id: Long, status: StationStatus) = repository.setStatus(id, status)
            override suspend fun setMode(id: Long, mode: LightingMode): Outcome<LightingStation> {
                requestStarted.complete(Unit)
                awaitCancellation()
            }
        }
        val monitor = monitor(FakeFactory(phoneSources = listOf(source)), stationRepository = blockingRepository)
        val originalMode = repository.stations.value.first { it.id == 1L }.mode

        monitor.selectStation(1L)
        monitor.setAutoControl(true)
        monitor.start()
        advanceTimeBy(150L)
        runCurrent()
        assertTrue(requestStarted.isCompleted)

        monitor.setAutoControl(false)
        runCurrent()

        assertFalse(monitor.state.value.autoControl)
        assertEquals(originalMode, repository.stations.value.first { it.id == 1L }.mode)
        assertFalse(monitor.state.value.events.any { it.text.contains("переведено в режим") })
        monitor.stop()
    }

}
