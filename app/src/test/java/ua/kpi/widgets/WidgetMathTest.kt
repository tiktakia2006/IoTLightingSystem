package ua.kpi.widgets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.sensors.model.SensorChannels
import ua.kpi.sensors.model.SensorLimits
import ua.kpi.sensors.model.ThresholdStatus

class WidgetMathTest {

    @Test
    fun gaugeWithoutLimitsIsOneNormalZone() {
        val zones = GaugeZones.build(null, 0.0, 100.0)
        assertEquals(listOf(GaugeZone(0.0, 100.0, ThresholdStatus.NORMAL)), zones)
    }

    @Test
    fun temperatureGaugeHasThreeZones() {
        val channel = SensorChannels.PHONE_TEMPERATURE
        val zones = GaugeZones.build(channel.limits, channel.displayMin, channel.displayMax)
        assertEquals(
            listOf(
                GaugeZone(0.0, 40.0, ThresholdStatus.NORMAL),
                GaugeZone(40.0, 45.0, ThresholdStatus.WARNING),
                GaugeZone(45.0, 60.0, ThresholdStatus.CRITICAL)
            ),
            zones
        )
    }

    @Test
    fun voltageGaugeHasFiveZones() {
        val channel = SensorChannels.PHONE_VOLTAGE
        val zones = GaugeZones.build(channel.limits, channel.displayMin, channel.displayMax)
        assertEquals(
            listOf(
                ThresholdStatus.CRITICAL, ThresholdStatus.WARNING, ThresholdStatus.NORMAL,
                ThresholdStatus.WARNING, ThresholdStatus.CRITICAL
            ),
            zones.map { it.status }
        )
        assertEquals(3.0, zones.first().from, 1e-9)
        assertEquals(4.6, zones.last().to, 1e-9)
        assertTrue(zones.zipWithNext().all { (a, b) -> a.to == b.from })
    }

    @Test
    fun limitsOutsideTheRangeAreIgnoredAndNeighboursMerged() {
        val outside = GaugeZones.build(SensorLimits(warningHigh = 500.0), 0.0, 100.0)
        assertEquals(1, outside.size)
        val merged = GaugeZones.build(SensorLimits(warningHigh = 40.0, criticalHigh = 40.0), 0.0, 60.0)
        assertEquals(listOf(ThresholdStatus.NORMAL, ThresholdStatus.CRITICAL), merged.map { it.status })
    }

    @Test
    fun gaugeRangeMustBePositive() {
        var rejected = false
        try {
            GaugeZones.build(null, 5.0, 5.0)
        } catch (e: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }

    @Test
    fun luxScaleIsLogarithmic() {
        assertEquals(0.0, LuxScale.fraction(1.0), 1e-9)
        assertEquals(0.6, LuxScale.fraction(1_000.0), 1e-9)
        assertEquals(1.0, LuxScale.fraction(100_000.0), 1e-9)
        assertEquals(0.0, LuxScale.fraction(0.0), 1e-9)
        assertEquals(1.0, LuxScale.fraction(1e9), 1e-9)
    }

    @Test
    fun luxDescriptionsHaveClearBoundaries() {
        assertEquals("Майже темно", LuxScale.describe(4.9))
        assertEquals("Сутінки", LuxScale.describe(5.0))
        assertEquals("Освітлене приміщення", LuxScale.describe(50.0))
        assertEquals("Яскраве приміщення", LuxScale.describe(300.0))
        assertEquals("Пасмурний день", LuxScale.describe(1_000.0))
        assertEquals("Сонячний день", LuxScale.describe(10_000.0))
        assertEquals("1к", LuxScale.label(1_000.0))
        assertEquals("100к", LuxScale.label(100_000.0))
        assertEquals("10", LuxScale.label(10.0))
    }

    @Test
    fun batteryLevelsMapToStatuses() {
        assertEquals(ThresholdStatus.CRITICAL, BatteryLevels.status(15))
        assertEquals(ThresholdStatus.WARNING, BatteryLevels.status(16))
        assertEquals(ThresholdStatus.WARNING, BatteryLevels.status(30))
        assertEquals(ThresholdStatus.NORMAL, BatteryLevels.status(31))
    }
}
