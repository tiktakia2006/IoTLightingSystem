package ua.kpi.sensors

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.sensors.model.Quantity
import ua.kpi.sensors.model.SensorChannel
import ua.kpi.sensors.model.SensorLimits
import ua.kpi.sensors.model.SensorOrigin
import ua.kpi.sensors.model.SensorReading
import ua.kpi.sensors.model.ThresholdStatus
import ua.kpi.sensors.processing.ChannelState
import ua.kpi.sensors.processing.SensorBoard
import ua.kpi.sensors.processing.SensorMath
import ua.kpi.sensors.processing.Trend
import ua.kpi.sensors.processing.accept

class SensorTrackerTest {

    private val channel = SensorChannel(
        id = "c",
        quantity = Quantity.TEMPERATURE,
        title = "Температура",
        origin = SensorOrigin.PHONE,
        displayMin = 0.0,
        displayMax = 100.0,
        limits = SensorLimits(warningHigh = 50.0, criticalHigh = 80.0)
    )

    private fun reading(value: Double, at: Long = 0L) = SensorReading("c", value, at)

    @Test
    fun freshStateHasNoData() {
        val state = ChannelState(channel)
        assertTrue(!state.hasData)
        assertNull(state.latest)
        assertEquals(ThresholdStatus.NORMAL, state.status)
    }

    @Test
    fun statisticsTrackMinMaxAverageAndCount() {
        var state = ChannelState(channel)
        listOf(10.0, 20.0, 30.0).forEach { state = state.accept(reading(it)) }
        assertEquals(30.0, state.latest!!, 1e-9)
        assertEquals(10.0, state.min!!, 1e-9)
        assertEquals(30.0, state.max!!, 1e-9)
        assertEquals(20.0, state.average!!, 1e-9)
        assertEquals(3, state.count)
    }

    @Test
    fun smoothingUsesTheLastWindowValues() {
        var state = ChannelState(channel)
        listOf(10.0, 20.0, 30.0).forEach { state = state.accept(reading(it), capacity = 120, window = 2) }
        assertEquals(25.0, state.smoothed!!, 1e-9)
    }

    @Test
    fun historyIsLimitedByCapacity() {
        var state = ChannelState(channel)
        (1..10).forEach { state = state.accept(reading(it.toDouble()), capacity = 3) }
        assertEquals(listOf(8.0, 9.0, 10.0), state.history.map { it.value })
        assertEquals(10, state.count)
    }

    @Test
    fun statusFollowsChannelLimits() {
        val state = ChannelState(channel)
        assertEquals(ThresholdStatus.NORMAL, state.accept(reading(10.0)).status)
        assertEquals(ThresholdStatus.WARNING, state.accept(reading(60.0)).status)
        assertEquals(ThresholdStatus.CRITICAL, state.accept(reading(90.0)).status)
    }

    @Test
    fun trendDetectsGrowthDeclineAndStability() {
        val rising = listOf(1.0, 2.0, 3.0, 4.0, 5.0, 6.0)
        assertEquals(Trend.RISING, SensorMath.trend(rising, 3, 1.0))
        assertEquals(Trend.FALLING, SensorMath.trend(rising.reversed(), 3, 1.0))
        assertEquals(Trend.STABLE, SensorMath.trend(List(6) { 5.0 }, 3, 1.0))
        assertEquals(Trend.STABLE, SensorMath.trend(listOf(1.0, 9.0), 3, 1.0))
    }

    @Test
    fun movingAverageHandlesEmptyAndShortInput() {
        assertNull(SensorMath.movingAverage(emptyList(), 3))
        assertEquals(2.0, SensorMath.movingAverage(listOf(1.0, 3.0), 5)!!, 1e-9)
    }

    @Test
    fun boardRaisesAlertOnlyWhenSeverityRises() {
        var board = SensorBoard.of(listOf(channel))
        board = board.accept(reading(10.0))
        assertTrue(board.lastAlerts.isEmpty())

        board = board.accept(reading(60.0))
        assertEquals(listOf(ThresholdStatus.WARNING), board.lastAlerts.map { it.status })
        assertEquals(60.0, board.lastAlerts.single().value, 1e-9)

        board = board.accept(reading(65.0))
        assertTrue(board.lastAlerts.isEmpty())

        board = board.accept(reading(90.0))
        assertEquals(listOf(ThresholdStatus.CRITICAL), board.lastAlerts.map { it.status })

        board = board.accept(reading(20.0))
        assertTrue(board.lastAlerts.isEmpty())

        board = board.accept(reading(60.0))
        assertEquals(listOf(ThresholdStatus.WARNING), board.lastAlerts.map { it.status })
    }

    @Test
    fun boardIgnoresUnknownChannels() {
        val board = SensorBoard.of(listOf(channel))
        val after = board.accept(SensorReading("other", 1.0, 0L))
        assertEquals(board.states, after.states)
        assertEquals(0L, after.readingsCount)
    }

    @Test
    fun boardReportsWorstStatus() {
        var board = SensorBoard.of(listOf(channel))
        assertEquals(ThresholdStatus.NORMAL, board.worstStatus)
        board = board.accept(reading(90.0))
        assertEquals(ThresholdStatus.CRITICAL, board.worstStatus)
        assertEquals(90.0, board.value("c")!!, 1e-9)
        assertEquals(1L, board.readingsCount)
    }
}
