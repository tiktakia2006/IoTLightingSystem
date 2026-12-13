package ua.kpi.sensors

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.sensors.processing.BatteryUnits
import ua.kpi.sensors.processing.LightModeAdvisor
import ua.kpi.sensors.processing.OrientationMath
import ua.kpi.sensors.processing.Vector3

class LightAndOrientationTest {

    @Test
    fun advisorFollowsLightWithHysteresis() {
        val advisor = LightModeAdvisor()
        assertEquals(LightingMode.EVENING, advisor.advise(500.0))
        assertEquals(LightingMode.DAY, advisor.advise(1_000.0))
        assertEquals(LightingMode.DAY, advisor.advise(900.0))
        assertEquals(LightingMode.EVENING, advisor.advise(799.0))
        assertEquals(LightingMode.NIGHT, advisor.advise(30.0))
        assertEquals(LightingMode.NIGHT, advisor.advise(50.0))
        assertEquals(LightingMode.EVENING, advisor.advise(61.0))
    }

    @Test
    fun advisorCanJumpStraightBetweenDayAndNight() {
        val advisor = LightModeAdvisor(initial = LightingMode.DAY)
        assertEquals(LightingMode.NIGHT, advisor.advise(10.0))
        assertEquals(LightingMode.DAY, advisor.advise(1_500.0))
    }

    @Test
    fun advisorRejectsInconsistentThresholds() {
        var rejected = 0
        try {
            LightModeAdvisor(dayEnterLux = 100.0, dayExitLux = 200.0)
        } catch (e: IllegalArgumentException) {
            rejected++
        }
        try {
            LightModeAdvisor(nightEnterLux = 80.0, nightExitLux = 60.0)
        } catch (e: IllegalArgumentException) {
            rejected++
        }
        assertEquals(2, rejected)
    }

    @Test
    fun advisorCanBeReset() {
        val advisor = LightModeAdvisor()
        advisor.advise(2_000.0)
        advisor.reset()
        assertEquals(LightingMode.EVENING, advisor.mode)
    }

    @Test
    fun identityRotationPointsNorthAndLevel() {
        val orientation = OrientationMath.fromRotationVector(doubleArrayOf(0.0, 0.0, 0.0, 1.0))
        assertEquals(0.0, orientation.azimuthDeg, 1e-9)
        assertEquals(0.0, orientation.pitchDeg, 1e-9)
        assertEquals(0.0, orientation.rollDeg, 1e-9)
        val threeValues = OrientationMath.fromRotationVector(doubleArrayOf(0.0, 0.0, 0.0))
        assertEquals(0.0, threeValues.azimuthDeg, 1e-9)
    }

    @Test
    fun quarterTurnAroundVerticalAxisPointsWest() {
        val s = sin(Math.PI / 4)
        val orientation = OrientationMath.fromRotationVector(doubleArrayOf(0.0, 0.0, s, s))
        assertEquals(270.0, orientation.azimuthDeg, 1e-6)
        assertEquals(0.0, orientation.pitchDeg, 1e-6)
        assertEquals(0.0, orientation.rollDeg, 1e-6)
    }

    @Test
    fun quarterTurnAroundXAxisGivesMinusNinetyPitch() {
        val s = sin(Math.PI / 4)
        val orientation = OrientationMath.fromRotationVector(doubleArrayOf(s, 0.0, 0.0, s))
        assertEquals(-90.0, orientation.pitchDeg, 1e-6)
    }

    @Test
    fun rotationVectorNeedsThreeValues() {
        var rejected = false
        try {
            OrientationMath.fromRotationVector(doubleArrayOf(0.0, 0.0))
        } catch (e: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }

    @Test
    fun tiltFromGravityMatchesRotation() {
        val g = OrientationMath.GRAVITY
        val flat = OrientationMath.tiltFromGravity(0.0, 0.0, g)
        assertEquals(0.0, flat.pitchDeg, 1e-9)
        assertEquals(0.0, flat.rollDeg, 1e-9)
        val angle = Math.toRadians(30.0)
        val pitched = OrientationMath.tiltFromGravity(-g * sin(angle), 0.0, g * kotlin.math.cos(angle))
        assertEquals(30.0, pitched.pitchDeg, 1e-6)
        val rolled = OrientationMath.tiltFromGravity(0.0, g * sin(Math.toRadians(20.0)), g * kotlin.math.cos(Math.toRadians(20.0)))
        assertEquals(20.0, rolled.rollDeg, 1e-6)
    }

    @Test
    fun bubbleMovesTowardTheHigherSideAndIsClamped() {
        val g = OrientationMath.GRAVITY
        val right = OrientationMath.bubbleOffset(g * 0.5, 0.0)
        assertEquals(0.5, right.x, 1e-9)
        assertEquals(0.0, right.y, 1e-9)
        val up = OrientationMath.bubbleOffset(0.0, g * 0.5)
        assertEquals(-0.5, up.y, 1e-9)
        assertEquals(1.0, OrientationMath.bubbleOffset(3 * g, 0.0).x, 1e-9)
        assertEquals(0.0, OrientationMath.bubbleOffset(g * 0.5, 0.0, calibrationX = 0.5).x, 1e-9)
    }

    @Test
    fun levelToleranceIsOneDegree() {
        assertTrue(OrientationMath.isLevelOffset(ua.kpi.sensors.processing.BubbleOffset(0.01, 0.0)))
        assertFalse(OrientationMath.isLevelOffset(ua.kpi.sensors.processing.BubbleOffset(0.02, 0.0)))
        assertTrue(OrientationMath.isLevel(OrientationMath.tiltFromGravity(0.0, 0.0, OrientationMath.GRAVITY)))
        assertEquals(10.0, Vector3(6.0, 8.0, 0.0).magnitude, 1e-9)
    }

    @Test
    fun anglesAreNormalizedAndWrapped() {
        assertEquals(270.0, OrientationMath.normalizeDegrees(-90.0), 1e-9)
        assertEquals(0.0, OrientationMath.normalizeDegrees(720.0), 1e-9)
        assertEquals(20.0, OrientationMath.shortestDelta(350.0, 10.0), 1e-9)
        assertEquals(-20.0, OrientationMath.shortestDelta(10.0, 350.0), 1e-9)
        assertEquals(20.0, OrientationMath.shortestDelta(720.0 + 350.0, 10.0), 1e-9)
    }

    @Test
    fun batteryUnitsHandleVendorQuirks() {
        assertEquals(0.45, BatteryUnits.currentToAmperes(-450_000)!!, 1e-9)
        assertEquals(0.45, BatteryUnits.currentToAmperes(450)!!, 1e-9)
        assertEquals(null, BatteryUnits.currentToAmperes(0))
        assertEquals(null, BatteryUnits.currentToAmperes(Int.MIN_VALUE))
        assertEquals(4.2, BatteryUnits.voltageToVolts(4_200)!!, 1e-9)
        assertEquals(null, BatteryUnits.voltageToVolts(0))
        assertEquals(null, BatteryUnits.voltageToVolts(25_000))
        assertEquals(30.5, BatteryUnits.temperatureToCelsius(305)!!, 1e-9)
        assertEquals(null, BatteryUnits.temperatureToCelsius(Int.MIN_VALUE))
    }
}
