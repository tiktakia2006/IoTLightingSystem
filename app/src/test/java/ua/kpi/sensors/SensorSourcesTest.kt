package ua.kpi.sensors

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.practical_example_13.telemetry.TelemetrySample
import ua.kpi.practical_example_13.telemetry.TelemetrySource
import ua.kpi.sensors.model.SensorChannels
import ua.kpi.sensors.model.SensorReading
import ua.kpi.sensors.model.ThresholdStatus
import ua.kpi.sensors.source.SensorHub
import ua.kpi.sensors.source.SimulatedSensorSource
import ua.kpi.sensors.source.StationSensorSource
import ua.kpi.stations.data.SampleStations
import ua.kpi.stations.model.LightingStation

class SensorSourcesTest {

    private val phoneAll = SensorChannels.PHONE_BATTERY_CHANNELS +
        SensorChannels.PHONE_LIGHT + SensorChannels.PHONE_AMBIENT_TEMPERATURE

    @Test
    fun simulatedValuesStayInsideDisplayRange() {
        for (channel in phoneAll + SensorChannels.forStation(SampleStations.all.first())) {
            for (tick in 0..300) {
                val value = SimulatedSensorSource.value(channel, tick)
                assertTrue("${channel.id} @ $tick = $value", value in channel.displayMin..channel.displayMax)
            }
        }
    }

    @Test
    fun simulatedValuesAreNormalBeforeTheFirstSpike() {
        val limited = phoneAll.filter { it.limits != null }
        for (channel in limited) {
            for (tick in 0..39) {
                val value = SimulatedSensorSource.value(channel, tick)
                assertEquals("${channel.id} @ $tick", ThresholdStatus.NORMAL, channel.limits!!.evaluate(value))
            }
        }
    }

    @Test
    fun simulatedSpikesTriggerWarningThenCritical() {
        for (channel in SensorChannels.PHONE_BATTERY_CHANNELS) {
            for (tick in 40..43) {
                assertEquals(ThresholdStatus.WARNING, channel.limits!!.evaluate(SimulatedSensorSource.value(channel, tick)))
            }
            for (tick in 72..74) {
                assertEquals(ThresholdStatus.CRITICAL, channel.limits!!.evaluate(SimulatedSensorSource.value(channel, tick)))
            }
        }
    }

    @Test
    fun spikesCanBeDisabled() {
        val channel = SensorChannels.PHONE_TEMPERATURE
        assertEquals(
            ThresholdStatus.NORMAL,
            channel.limits!!.evaluate(SimulatedSensorSource.value(channel, 73, spikes = false))
        )
    }

    @Test
    fun simulatedLightSweepsFromDarkToBright() {
        val values = (0..400).map { SimulatedSensorSource.value(SensorChannels.PHONE_LIGHT, it) }
        assertTrue(values.any { it < 40.0 })
        assertTrue(values.any { it >= 1_000.0 })
    }

    @Test
    fun simulatedSourceEmitsEveryChannelPerTick() = runTest {
        val source = SimulatedSensorSource(listOf(SensorChannels.PHONE_TEMPERATURE, SensorChannels.PHONE_LIGHT), clock = { testScheduler.currentTime })
        val readings = source.readings(100L).take(4).toList()
        assertEquals(
            listOf("phone.battery.temperature", "phone.light", "phone.battery.temperature", "phone.light"),
            readings.map { it.channelId }
        )
        assertEquals(listOf(0L, 0L, 100L, 100L), readings.map { it.timestamp })
        assertEquals(SimulatedSensorSource.value(SensorChannels.PHONE_TEMPERATURE, 1), readings[2].value, 1e-9)
    }

    @Test
    fun stationSourceConvertsPowerToCurrent() = runTest {
        val station = SampleStations.all.first { it.id == 1L }
        val telemetry = object : TelemetrySource {
            override fun stream(station: LightingStation) =
                flowOf(TelemetrySample(station.id, 5L, powerKw = 4.6, voltageV = 230.0, temperatureC = 41.0))
        }
        val source = StationSensorSource(station, telemetry)
        val readings = source.readings(100L).toList()
        assertEquals(
            listOf("station.1.temperature", "station.1.voltage", "station.1.current"),
            readings.map { it.channelId }
        )
        assertEquals(listOf(41.0, 230.0, 20.0), readings.map { it.value })
        assertTrue(source.isAvailable)
    }

    @Test
    fun stationSourceSkipsCurrentWithoutVoltage() = runTest {
        val station = SampleStations.all.first()
        val telemetry = object : TelemetrySource {
            override fun stream(station: LightingStation) =
                flowOf(TelemetrySample(station.id, 5L, powerKw = 4.6, voltageV = 0.0, temperatureC = 41.0))
        }
        val readings = StationSensorSource(station, telemetry).readings(100L).toList()
        assertEquals(2, readings.size)
    }

    @Test
    fun silentStationsAreUnavailable() {
        val offline = SampleStations.all.first { it.id == 15L }
        val fault = SampleStations.all.first { it.id == 12L }
        val telemetry = object : TelemetrySource {
            override fun stream(station: LightingStation) = flowOf<TelemetrySample>()
        }
        assertFalse(StationSensorSource(offline, telemetry).isAvailable)
        assertFalse(StationSensorSource(fault, telemetry).isAvailable)
        assertTrue(StationSensorSource(SampleStations.all.first { it.id == 6L }, telemetry).isAvailable)
    }

    @Test
    fun hubMergesSourcesAndBuildsBoards() = runTest {
        val a = SensorChannels.PHONE_TEMPERATURE
        val b = SensorChannels.PHONE_LIGHT
        val first = FakeSource("A", listOf(a), flow {
            emit(SensorReading(a.id, 30.0, 0L))
            delay(10)
            emit(SensorReading(a.id, 31.0, 10L))
        })
        val second = FakeSource("B", listOf(b), flow {
            delay(5)
            emit(SensorReading(b.id, 400.0, 5L))
        })
        val hub = SensorHub(listOf(first, second))
        val boards = hub.boards(100L).toList()

        assertEquals(4, boards.size)
        assertFalse(boards[0].states.getValue(a.id).hasData)
        assertEquals(30.0, boards[1].value(a.id)!!, 1e-9)
        assertEquals(400.0, boards[2].value(b.id)!!, 1e-9)
        assertEquals(31.0, boards[3].value(a.id)!!, 1e-9)
        assertEquals(listOf(a.id, b.id), hub.channels.map { it.id })
    }

    @Test
    fun hubSkipsUnavailableSources() = runTest {
        val a = SensorChannels.PHONE_TEMPERATURE
        val broken = FakeSource("Немає", listOf(SensorChannels.PHONE_LIGHT), isAvailable = false)
        val working = FakeSource("Є", listOf(a), flowOf(SensorReading(a.id, 1.0, 0L)))
        val hub = SensorHub(listOf(broken, working))
        assertEquals(listOf("Немає"), hub.unavailableSources.map { it.title })
        assertEquals(listOf("Є"), hub.availableSources.map { it.title })
        assertEquals(2, hub.boards(100L).toList().size)
    }

    @Test
    fun hubReportsSourceErrorsAndKeepsOthersAlive() = runTest {
        val a = SensorChannels.PHONE_TEMPERATURE
        val failing = FakeSource("Збій", listOf(SensorChannels.PHONE_LIGHT), flow {
            throw IllegalStateException("датчик відключено")
        })
        val working = FakeSource("Є", listOf(a), flowOf(SensorReading(a.id, 7.0, 0L)))
        val errors = ArrayList<String>()
        val hub = SensorHub(listOf(failing, working), onSourceError = { source, error -> errors.add("${source.title}: ${error.message}") })

        val boards = hub.boards(100L).toList()

        assertEquals(listOf("Збій: датчик відключено"), errors)
        assertEquals(7.0, boards.last().value(a.id)!!, 1e-9)
    }
}
