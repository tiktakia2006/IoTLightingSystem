package ua.kpi.charts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.stations.data.SampleStations
import ua.kpi.stations.model.StationStatus
import ua.kpi.stations.model.StationType

class ChartMathTest {

    @Test
    fun niceNumbersRoundToOneTwoFiveTen() {
        assertEquals(100.0, ChartMath.niceNumber(87.0, round = false), 1e-9)
        assertEquals(20.0, ChartMath.niceNumber(25.0, round = true), 1e-9)
        assertEquals(2.0, ChartMath.niceNumber(2.5, round = true), 1e-9)
        assertEquals(5.0, ChartMath.niceNumber(4.0, round = true), 1e-9)
        assertEquals(10.0, ChartMath.niceNumber(10.0, round = false), 1e-9)
    }

    @Test
    fun scaleCoversTheDataWithRoundTicks() {
        val scale = ChartMath.niceScale(0.0, 87.0)
        assertEquals(0.0, scale.min, 1e-9)
        assertEquals(100.0, scale.max, 1e-9)
        assertEquals(20.0, scale.step, 1e-9)
        assertEquals(listOf(0.0, 20.0, 40.0, 60.0, 80.0, 100.0), scale.ticks)
        assertEquals(listOf(0.0, 2.0, 4.0, 6.0, 8.0, 10.0), ChartMath.niceScale(0.0, 10.0).ticks)
    }

    @Test
    fun scaleHandlesNegativeAndDegenerateRanges() {
        val negative = ChartMath.niceScale(-3.0, 7.0)
        assertTrue(negative.min <= -3.0 && negative.max >= 7.0)
        val flat = ChartMath.niceScale(5.0, 5.0)
        assertTrue(flat.min < 5.0 && flat.max > 5.0)
        val zero = ChartMath.niceScale(0.0, 0.0)
        assertTrue(zero.max > zero.min)
    }

    @Test
    fun fractionIsClamped() {
        assertEquals(0.5, ChartMath.fraction(5.0, 0.0, 10.0), 1e-9)
        assertEquals(0.0, ChartMath.fraction(-5.0, 0.0, 10.0), 1e-9)
        assertEquals(1.0, ChartMath.fraction(15.0, 0.0, 10.0), 1e-9)
        assertEquals(0.0, ChartMath.fraction(5.0, 3.0, 3.0), 1e-9)
    }

    @Test
    fun nearestIndexFindsTheClosestPoint() {
        val xs = listOf(0.0, 10.0, 20.0, 30.0)
        assertEquals(0, ChartMath.nearestIndex(xs, -4.0))
        assertEquals(2, ChartMath.nearestIndex(xs, 18.0))
        assertEquals(3, ChartMath.nearestIndex(xs, 99.0))
        assertEquals(-1, ChartMath.nearestIndex(emptyList(), 1.0))
    }

    @Test
    fun sliceFractionsSumToOne() {
        assertEquals(listOf(0.25, 0.75), ChartMath.sliceFractions(listOf(1.0, 3.0)))
        assertEquals(listOf(0.0, 0.0), ChartMath.sliceFractions(listOf(0.0, 0.0)))
        assertEquals(listOf(0.0, 1.0), ChartMath.sliceFractions(listOf(-2.0, 4.0)))
    }

    @Test
    fun polarAngleStartsAtTwelveOClockAndGoesClockwise() {
        assertEquals(0.0, ChartMath.polarAngleDegrees(0.0, -1.0), 1e-9)
        assertEquals(90.0, ChartMath.polarAngleDegrees(1.0, 0.0), 1e-9)
        assertEquals(180.0, ChartMath.polarAngleDegrees(0.0, 1.0), 1e-9)
        assertEquals(270.0, ChartMath.polarAngleDegrees(-1.0, 0.0), 1e-9)
    }

    @Test
    fun sliceLookupSkipsEmptySlices() {
        val fractions = listOf(0.25, 0.75)
        assertEquals(0, ChartMath.sliceAt(10.0, fractions))
        assertEquals(1, ChartMath.sliceAt(100.0, fractions))
        assertEquals(1, ChartMath.sliceAt(359.9, fractions))
        assertEquals(1, ChartMath.sliceAt(0.0, listOf(0.0, 1.0)))
        assertNull(ChartMath.sliceAt(10.0, listOf(0.0, 0.0)))
    }
}

class EnergyAnalyticsTest {

    private val station = SampleStations.all.first { it.id == 1L }
        .copy(type = StationType.STREET, status = StationStatus.ONLINE, ratedPowerKw = 10.0)

    @Test
    fun scheduleFollowsTheDay() {
        assertEquals(LightingMode.NIGHT, LightingSchedule.mode(3))
        assertEquals(LightingMode.EVENING, LightingSchedule.mode(7))
        assertEquals(LightingMode.DAY, LightingSchedule.mode(12))
        assertEquals(LightingMode.EVENING, LightingSchedule.mode(20))
        assertEquals(LightingMode.NIGHT, LightingSchedule.mode(23))
    }

    @Test
    fun facadesBurnOnlyInTheEvening() {
        assertEquals(0, LightingSchedule.brightness(StationType.FACADE, 12))
        assertEquals(0, LightingSchedule.brightness(StationType.FACADE, 3))
        assertEquals(80, LightingSchedule.brightness(StationType.FACADE, 20))
        assertEquals(80, LightingSchedule.brightness(StationType.FACADE, 23))
    }

    @Test
    fun parksDimDownAfterTen() {
        assertEquals(80, LightingSchedule.brightness(StationType.PARK, 21))
        assertEquals(15, LightingSchedule.brightness(StationType.PARK, 22))
        assertEquals(80, LightingSchedule.brightness(StationType.STREET, 22))
    }

    @Test
    fun hourlyPowerFollowsBrightness() {
        val hours = EnergyAnalytics.hourly(listOf(station))
        assertEquals(24, hours.size)
        assertEquals(1.5, hours[0].powerKw, 1e-9)
        assertEquals(8.0, hours[6].powerKw, 1e-9)
        assertEquals(3.0, hours[12].powerKw, 1e-9)
        assertEquals(8.0, hours[19].powerKw, 1e-9)
        assertEquals(1.5, hours[23].powerKw, 1e-9)
    }

    @Test
    fun daySummaryComparesWithTheUncontrolledBaseline() {
        val summary = EnergyAnalytics.summary(listOf(station))
        assertEquals(96.5, summary.energyKwh, 1e-9)
        assertEquals(192.0, summary.baselineKwh, 1e-9)
        assertEquals(95.5, summary.savingsKwh, 1e-9)
        assertEquals(95.5 / 192.0 * 100.0, summary.savingsPercent, 1e-9)
        assertEquals(96.5 * 4.32, summary.cost, 1e-9)
        assertEquals(8.0, summary.peakKw, 1e-9)
        assertEquals(6, summary.peakHour)
    }

    @Test
    fun stationsThatAreNotOnlineConsumeNothing() {
        val maintenance = station.copy(id = 2L, status = StationStatus.MAINTENANCE)
        assertEquals(96.5, EnergyAnalytics.summary(listOf(station, maintenance)).energyKwh, 1e-9)
        val empty = EnergyAnalytics.summary(emptyList())
        assertEquals(0.0, empty.energyKwh, 1e-9)
        assertEquals(0.0, empty.savingsPercent, 1e-9)
    }

    @Test
    fun weekIsBuiltFromTheDailyTotal() {
        val week = EnergyAnalytics.weekly(listOf(station))
        assertEquals(listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Нд"), week.map { it.label })
        assertEquals(96.5, week[0].energyKwh, 1e-9)
        assertTrue(week[6].energyKwh > week[0].energyKwh)
    }

    @Test
    fun districtsAreSortedByConsumptionAndAddUpToTheTotal() {
        val stations = SampleStations.all
        val districts = EnergyAnalytics.byDistrict(stations)
        assertEquals(districts.sortedByDescending { it.second }, districts)
        assertEquals(EnergyAnalytics.summary(stations).energyKwh, districts.sumOf { it.second }, 1e-6)
        assertEquals(10, districts.size)
    }
}
