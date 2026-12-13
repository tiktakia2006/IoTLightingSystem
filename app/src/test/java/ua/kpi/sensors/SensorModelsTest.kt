package ua.kpi.sensors

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.sensors.model.Quantity
import ua.kpi.sensors.model.SensorChannel
import ua.kpi.sensors.model.SensorChannels
import ua.kpi.sensors.model.SensorLimits
import ua.kpi.sensors.model.SensorOrigin
import ua.kpi.sensors.model.ThresholdStatus
import ua.kpi.stations.data.SampleStations

class SensorModelsTest {

    @Test
    fun highLimitsUseStrictComparison() {
        val limits = SensorLimits(warningHigh = 40.0, criticalHigh = 45.0)
        assertEquals(ThresholdStatus.NORMAL, limits.evaluate(40.0))
        assertEquals(ThresholdStatus.WARNING, limits.evaluate(40.1))
        assertEquals(ThresholdStatus.WARNING, limits.evaluate(45.0))
        assertEquals(ThresholdStatus.CRITICAL, limits.evaluate(45.1))
    }

    @Test
    fun lowLimitsUseStrictComparison() {
        val limits = SensorLimits(criticalLow = 3.3, warningLow = 3.5)
        assertEquals(ThresholdStatus.NORMAL, limits.evaluate(3.5))
        assertEquals(ThresholdStatus.WARNING, limits.evaluate(3.49))
        assertEquals(ThresholdStatus.WARNING, limits.evaluate(3.3))
        assertEquals(ThresholdStatus.CRITICAL, limits.evaluate(3.29))
    }

    @Test
    fun emptyLimitsAreAlwaysNormal() {
        assertEquals(ThresholdStatus.NORMAL, SensorLimits().evaluate(1e9))
    }

    @Test
    fun displayRangeMustBePositive() {
        var rejected = false
        try {
            SensorChannel("x", Quantity.CURRENT, "x", SensorOrigin.PHONE, 5.0, 5.0)
        } catch (e: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }

    @Test
    fun stationChannelsCoverTemperatureVoltageAndCurrent() {
        val station = SampleStations.all.first { it.id == 1L }
        val channels = SensorChannels.forStation(station)
        assertEquals(
            listOf("station.1.temperature", "station.1.voltage", "station.1.current"),
            channels.map { it.id }
        )
        assertEquals(listOf(Quantity.TEMPERATURE, Quantity.VOLTAGE, Quantity.CURRENT), channels.map { it.quantity })
        assertTrue(channels.all { it.origin == SensorOrigin.STATION })
    }

    @Test
    fun stationCurrentLimitsFollowRatedPower() {
        val station = SampleStations.all.first { it.id == 1L }
        val rated = SensorChannels.ratedCurrentA(station)
        assertEquals(12.8 * 1000.0 / 230.0, rated, 1e-9)
        val limits = SensorChannels.forStation(station)[2].limits!!
        assertEquals(rated * 0.9, limits.warningHigh!!, 1e-9)
        assertEquals(rated * 0.95, limits.criticalHigh!!, 1e-9)
    }

    @Test
    fun stationVoltageLimitsMatchTelemetryThresholds() {
        val limits = SensorChannels.forStation(SampleStations.all.first())[1].limits!!
        assertEquals(207.0, limits.criticalLow!!, 1e-9)
        assertEquals(253.0, limits.criticalHigh!!, 1e-9)
        assertEquals(ThresholdStatus.CRITICAL, limits.evaluate(200.0))
        assertEquals(ThresholdStatus.NORMAL, limits.evaluate(230.0))
    }

    @Test
    fun phoneChannelsHaveUniqueIdsAndOrigins() {
        val all = SensorChannels.PHONE_BATTERY_CHANNELS +
            SensorChannels.PHONE_LIGHT + SensorChannels.PHONE_AMBIENT_TEMPERATURE
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertTrue(all.all { it.origin == SensorOrigin.PHONE })
    }

    @Test
    fun channelFormatsValuesWithUkrainianDecimalComma() {
        assertEquals("36,6 °C", SensorChannels.PHONE_TEMPERATURE.format(36.6))
        assertEquals("3,85 В", SensorChannels.PHONE_VOLTAGE.format(3.85))
    }
}
