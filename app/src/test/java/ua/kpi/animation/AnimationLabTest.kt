package ua.kpi.animation

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.sensors.model.ThresholdStatus
import ua.kpi.stations.data.SampleStations

class AnimationLabTest {

    @Test
    fun linearCurveIsTheDiagonal() {
        val curve = EasingCurve.curve(LinearEasing, 4)
        assertEquals(5, curve.size)
        curve.forEach { (t, value) -> assertEquals(t, value, 1e-6f) }
    }

    @Test
    fun smoothCurveStartsAtZeroEndsAtOneAndNeverDecreases() {
        val curve = EasingCurve.curve(FastOutSlowInEasing, 20)
        assertEquals(0f, curve.first().second, 1e-4f)
        assertEquals(1f, curve.last().second, 1e-4f)
        curve.zipWithNext().forEach { (a, b) -> assertTrue(b.second >= a.second - 1e-4f) }
    }

    @Test
    fun sampleNeedsAtLeastOneStep() {
        val failed = try {
            EasingCurve.curve(LinearEasing, 0)
            false
        } catch (e: IllegalArgumentException) {
            true
        }
        assertTrue(failed)
    }

    @Test
    fun durationFollowsTheSpeedAndStaysInsideTheLimits() {
        assertEquals(600, AnimationSettings(durationMs = 600, speed = 1f).effectiveDurationMs)
        assertEquals(300, AnimationSettings(durationMs = 600, speed = 2f).effectiveDurationMs)
        assertEquals(2400, AnimationSettings(durationMs = 600, speed = 0f).effectiveDurationMs)
        assertEquals(150, AnimationSettings(durationMs = 600, speed = 100f).effectiveDurationMs)
        assertEquals(1, AnimationSettings(durationMs = 1, speed = 4f).effectiveDurationMs)
    }

    @Test
    fun onlyTweenKindsHaveAnEasing() {
        assertNotNull(AnimationKind.LINEAR.easing)
        assertNotNull(AnimationKind.EASE_IN_OUT.easing)
        assertNull(AnimationKind.SPRING_SOFT.easing)
        assertNull(AnimationKind.SNAP.easing)
        assertTrue(AnimationKind.SPRING_BOUNCY.isSpring)
        assertTrue(!AnimationKind.EASE_OUT.isSpring)
    }

    @Test
    fun disabledAnimationsUseTheSameSnapSpecForEveryKind() {
        val disabled = AnimationSettings(kind = AnimationKind.SPRING_BOUNCY, enabled = false)
        val snap = AnimationSettings(kind = AnimationKind.SNAP)
        assertEquals(snap.spec<Float>()::class, disabled.spec<Float>()::class)
    }

    @Test
    fun raceRanksByValueAndBreaksTiesById() {
        val rows = BarRace.rank(
            listOf(
                RaceItem(3, "C", 10.0),
                RaceItem(1, "A", 30.0),
                RaceItem(2, "B", 30.0),
                RaceItem(4, "D", 5.0)
            )
        )
        assertEquals(listOf(1L, 2L, 3L, 4L), rows.map { it.item.id })
        assertEquals(listOf(0, 1, 2, 3), rows.map { it.rank })
        assertEquals(1f, rows[0].fraction, 1e-6f)
        assertEquals(10f / 30f, rows[2].fraction, 1e-6f)
    }

    @Test
    fun raceLimitKeepsTheLeaders() {
        val rows = BarRace.rank((1L..10L).map { RaceItem(it, "S$it", it.toDouble()) }, limit = 3)
        assertEquals(listOf(10L, 9L, 8L), rows.map { it.item.id })
    }

    @Test
    fun raceWithoutPositiveValuesHasEmptyBars() {
        val rows = BarRace.rank(listOf(RaceItem(1, "A", 0.0), RaceItem(2, "B", 0.0)))
        assertTrue(rows.all { it.fraction == 0f })
        assertTrue(BarRace.rank(emptyList()).isEmpty())
    }

    @Test
    fun loadBandsMatchTheThresholds() {
        assertEquals(ThresholdStatus.NORMAL, LoadBands.status(0))
        assertEquals(ThresholdStatus.NORMAL, LoadBands.status(60))
        assertEquals(ThresholdStatus.WARNING, LoadBands.status(61))
        assertEquals(ThresholdStatus.WARNING, LoadBands.status(85))
        assertEquals(ThresholdStatus.CRITICAL, LoadBands.status(86))
        assertEquals(ThresholdStatus.CRITICAL, LoadBands.status(100))
    }

    @Test
    fun stationSortOrdersAreStable() {
        val stations = SampleStations.all
        val byLoad = sortStations(stations, ListSort.LOAD)
        assertTrue(byLoad.zipWithNext().all { (a, b) -> a.loadPercent >= b.loadPercent })
        val byName = sortStations(stations, ListSort.NAME)
        assertTrue(byName.zipWithNext().all { (a, b) -> a.name.lowercase() <= b.name.lowercase() })
        val byPower = sortStations(stations, ListSort.POWER)
        assertTrue(byPower.zipWithNext().all { (a, b) -> a.ratedPowerKw >= b.ratedPowerKw })
        assertEquals(stations.size, byPower.size)
    }

    @Test
    fun kpiUsesTheUkrainianDecimalComma() {
        assertEquals("12,5", formatKpi(12.5))
        assertEquals("3", formatKpi(3.0, 0))
        assertEquals("0,25", formatKpi(0.25, 2))
    }
}
