package ua.kpi.practical_example_8

import org.junit.Assert.assertEquals
import org.junit.Test
import ua.kpi.practical_example_8.data.MeasurementEnergy
import ua.kpi.practical_example_8.data.MeasurementSample

class MeasurementEnergyTest {

    private val minute = 60_000L

    @Test
    fun emptyListGivesZero() {
        assertEquals(0.0, MeasurementEnergy.kwh(emptyList()), 1e-9)
        assertEquals(0, MeasurementEnergy.stats(emptyList()).records)
    }

    @Test
    fun singleSampleCountsOneTrailingInterval() {
        val kwh = MeasurementEnergy.kwh(listOf(MeasurementSample(1, 0, 1000.0)))
        assertEquals(0.25, kwh, 1e-9)
    }

    @Test
    fun unevenIntervalsFollowTheTimestamps() {
        val samples = listOf(
            MeasurementSample(1, 0, 100.0),
            MeasurementSample(1, 10 * minute, 100.0),
            MeasurementSample(1, 40 * minute, 200.0)
        )
        val expectedWh = 100.0 * (10.0 / 60) + 100.0 * (30.0 / 60) + 200.0 * 0.25
        assertEquals(expectedWh / 1000.0, MeasurementEnergy.kwh(samples), 1e-9)
    }

    @Test
    fun longGapsAreCapped() {
        val samples = listOf(
            MeasurementSample(1, 0, 600.0),
            MeasurementSample(1, 10 * 60 * minute, 600.0)
        )
        val expectedWh = 600.0 * 1.0 + 600.0 * 0.25
        assertEquals(expectedWh / 1000.0, MeasurementEnergy.kwh(samples), 1e-9)
    }

    @Test
    fun lampsAreIntegratedSeparately() {
        val samples = listOf(
            MeasurementSample(1, 0, 100.0),
            MeasurementSample(2, 5 * minute, 100.0),
            MeasurementSample(1, 30 * minute, 100.0),
            MeasurementSample(2, 35 * minute, 100.0)
        )
        val expectedWh = 2 * (100.0 * 0.5 + 100.0 * 0.25)
        assertEquals(expectedWh / 1000.0, MeasurementEnergy.kwh(samples), 1e-9)
    }

    @Test
    fun statsReportAverageAndMaximum() {
        val stats = MeasurementEnergy.stats(
            listOf(MeasurementSample(1, 0, 10.0), MeasurementSample(2, 0, 30.0))
        )
        assertEquals(2, stats.records)
        assertEquals(20.0, stats.avgPowerW, 1e-9)
        assertEquals(30.0, stats.maxPowerW, 1e-9)
    }
}
