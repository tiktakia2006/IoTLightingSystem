package ua.kpi.practical_example_13

import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.practical_example_13.telemetry.AlertKind
import ua.kpi.practical_example_13.telemetry.NetworkSnapshot
import ua.kpi.practical_example_13.telemetry.SimulatedTelemetrySource
import ua.kpi.practical_example_13.telemetry.TelemetrySample
import ua.kpi.practical_example_13.telemetry.alertsFor
import ua.kpi.practical_example_13.telemetry.accept
import ua.kpi.stations.data.SampleStations

class TelemetryTest {

    private val station = SampleStations.all.first { it.id == 1L }.copy(ratedPowerKw = 10.0)

    private fun sample(
        power: Double = 5.0,
        voltage: Double = 230.0,
        temperature: Double = 35.0,
        id: Long = station.id,
        at: Long = 0L
    ) = TelemetrySample(id, at, power, voltage, temperature)

    @Test
    fun normalReadingRaisesNoAlerts() {
        assertTrue(sample().alertsFor(station).isEmpty())
    }

    @Test
    fun overloadStartsAboveNinetyFivePercentOfRatedPower() {
        assertTrue(sample(power = 9.5).alertsFor(station).isEmpty())
        assertEquals(listOf(AlertKind.OVERLOAD), sample(power = 9.6).alertsFor(station).map { it.kind })
    }

    @Test
    fun voltageOutsideTheAllowedBandRaisesAlerts() {
        assertEquals(listOf(AlertKind.LOW_VOLTAGE), sample(voltage = 200.0).alertsFor(station).map { it.kind })
        assertEquals(listOf(AlertKind.HIGH_VOLTAGE), sample(voltage = 260.0).alertsFor(station).map { it.kind })
        assertTrue(sample(voltage = 0.0).alertsFor(station).isEmpty())
    }

    @Test
    fun overheatingRaisesAlert() {
        assertEquals(listOf(AlertKind.OVERHEAT), sample(temperature = 71.0).alertsFor(station).map { it.kind })
    }

    @Test
    fun severalProblemsProduceSeveralAlerts() {
        val kinds = sample(power = 9.9, voltage = 262.0, temperature = 80.0).alertsFor(station).map { it.kind }
        assertEquals(setOf(AlertKind.OVERLOAD, AlertKind.HIGH_VOLTAGE, AlertKind.OVERHEAT), kinds.toSet())
    }

    @Test
    fun alertIsRaisedOnlyOnTheRisingEdge() {
        var snapshot = NetworkSnapshot()
        snapshot = snapshot.accept(station, sample(power = 9.9))
        assertEquals(1, snapshot.newAlerts.size)
        assertEquals(1, snapshot.activeAlerts.size)

        snapshot = snapshot.accept(station, sample(power = 9.8))
        assertTrue(snapshot.newAlerts.isEmpty())
        assertEquals(1, snapshot.activeAlerts.size)

        snapshot = snapshot.accept(station, sample(power = 4.0))
        assertTrue(snapshot.activeAlerts.isEmpty())

        snapshot = snapshot.accept(station, sample(power = 9.9))
        assertEquals(1, snapshot.newAlerts.size)
    }

    @Test
    fun snapshotSumsLatestPowerOfEveryStation() {
        val other = SampleStations.all.first { it.id == 2L }
        var snapshot = NetworkSnapshot()
        snapshot = snapshot.accept(station, sample(power = 3.0))
        snapshot = snapshot.accept(other, sample(power = 2.0, id = other.id))
        assertEquals(5.0, snapshot.totalPowerKw, 1e-9)
        assertEquals(2, snapshot.stationsReporting)
        snapshot = snapshot.accept(station, sample(power = 4.0))
        assertEquals(6.0, snapshot.totalPowerKw, 1e-9)
        assertEquals(3L, snapshot.samplesCount)
    }

    @Test
    fun alertsOfDifferentStationsAreIndependent() {
        val other = SampleStations.all.first { it.id == 2L }.copy(ratedPowerKw = 10.0)
        var snapshot = NetworkSnapshot()
        snapshot = snapshot.accept(station, sample(power = 9.9))
        snapshot = snapshot.accept(other, sample(power = 9.9, id = other.id))
        assertEquals(1, snapshot.newAlerts.size)
        assertEquals(2, snapshot.activeAlerts.size)
        snapshot = snapshot.accept(station, sample(power = 1.0))
        assertEquals(1, snapshot.activeAlerts.size)
    }

    @Test
    fun simulatedSampleProducesPlannedSpikes() {
        val online = SampleStations.all.first { it.id == 1L }
        val overload = SimulatedTelemetrySource.sampleAt(online, tick = 19, noise = 0.0, timestamp = 0L)
        assertTrue(overload.alertsFor(online).any { it.kind == AlertKind.OVERLOAD })
        val high = SimulatedTelemetrySource.sampleAt(online, tick = 29, noise = 0.0, timestamp = 0L)
        assertTrue(high.alertsFor(online).any { it.kind == AlertKind.HIGH_VOLTAGE })
        val low = SimulatedTelemetrySource.sampleAt(online, tick = 39, noise = 0.0, timestamp = 0L)
        assertTrue(low.alertsFor(online).any { it.kind == AlertKind.LOW_VOLTAGE })
        val hot = SimulatedTelemetrySource.sampleAt(online, tick = 49, noise = 0.0, timestamp = 0L)
        assertTrue(hot.alertsFor(online).any { it.kind == AlertKind.OVERHEAT })
        val calm = SimulatedTelemetrySource.sampleAt(online, tick = 0, noise = 0.0, timestamp = 0L)
        assertFalse(calm.alertsFor(online).isNotEmpty())
    }

    @Test
    fun streamEmitsOnTheConfiguredIntervalInVirtualTime() = runTest {
        val source = SimulatedTelemetrySource(intervalMs = { 100L }, clock = { testScheduler.currentTime })
        val samples = source.stream(station).take(3).toList()
        assertEquals(listOf(0L, 100L, 200L), samples.map { it.timestamp })
        assertTrue(samples.all { it.stationId == station.id })
    }

    @Test
    fun streamIsDeterministicForTheSameSeed() = runTest {
        val first = SimulatedTelemetrySource(intervalMs = { 10L }, clock = { 0L }).stream(station).take(5).toList()
        val second = SimulatedTelemetrySource(intervalMs = { 10L }, clock = { 0L }).stream(station).take(5).toList()
        assertEquals(first, second)
    }

    @Test
    fun silentStationsFailTheStream() = runTest {
        val offline = SampleStations.all.first { it.id == 15L }
        var failure: Throwable? = null
        try {
            SimulatedTelemetrySource().stream(offline).first()
        } catch (e: IOException) {
            failure = e
        }
        assertNotNull(failure)
    }
}
