package ua.kpi.sensors.processing

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class Vector3(val x: Double, val y: Double, val z: Double) {
    val magnitude: Double
        get() = sqrt(x * x + y * y + z * z)
}

data class Orientation(val azimuthDeg: Double, val pitchDeg: Double, val rollDeg: Double)

data class Tilt(val pitchDeg: Double, val rollDeg: Double)

data class BubbleOffset(val x: Double, val y: Double)

object OrientationMath {
    const val GRAVITY = 9.80665

    fun normalizeDegrees(degrees: Double): Double = ((degrees % 360.0) + 360.0) % 360.0

    fun shortestDelta(fromDeg: Double, toDeg: Double): Double =
        (((toDeg - fromDeg + 180.0) % 360.0) + 360.0) % 360.0 - 180.0

    fun fromRotationVector(values: DoubleArray): Orientation {
        require(values.size >= 3) { "Вектор обертання має містити щонайменше три значення" }
        val q1 = values[0]
        val q2 = values[1]
        val q3 = values[2]
        val q0 = if (values.size >= 4) values[3] else sqrt(max(0.0, 1.0 - q1 * q1 - q2 * q2 - q3 * q3))

        val sq1 = 2.0 * q1 * q1
        val sq2 = 2.0 * q2 * q2
        val sq3 = 2.0 * q3 * q3
        val q1q2 = 2.0 * q1 * q2
        val q3q0 = 2.0 * q3 * q0
        val q1q3 = 2.0 * q1 * q3
        val q2q0 = 2.0 * q2 * q0
        val q2q3 = 2.0 * q2 * q3
        val q1q0 = 2.0 * q1 * q0

        val r1 = q1q2 - q3q0
        val r4 = 1.0 - sq1 - sq3
        val r6 = q1q3 - q2q0
        val r7 = q2q3 + q1q0
        val r8 = 1.0 - sq1 - sq2

        val azimuth = Math.toDegrees(atan2(r1, r4))
        val pitch = Math.toDegrees(asin(min(1.0, max(-1.0, -r7))))
        val roll = Math.toDegrees(atan2(-r6, r8))
        return Orientation(normalizeDegrees(azimuth), pitch, roll)
    }

    fun tiltFromGravity(ax: Double, ay: Double, az: Double): Tilt {
        val pitch = Math.toDegrees(atan2(-ax, sqrt(ay * ay + az * az)))
        val roll = Math.toDegrees(atan2(ay, az))
        return Tilt(pitch, roll)
    }

    fun bubbleOffset(ax: Double, ay: Double, calibrationX: Double = 0.0, calibrationY: Double = 0.0): BubbleOffset {
        val x = (ax / GRAVITY - calibrationX).coerceIn(-1.0, 1.0)
        val y = (-ay / GRAVITY - calibrationY).coerceIn(-1.0, 1.0)
        return BubbleOffset(x, y)
    }

    fun isLevelOffset(offset: BubbleOffset, toleranceDeg: Double = 1.0): Boolean =
        kotlin.math.hypot(offset.x, offset.y) <= kotlin.math.sin(Math.toRadians(toleranceDeg))

    fun isLevel(tilt: Tilt, toleranceDeg: Double = 1.0): Boolean =
        kotlin.math.abs(tilt.pitchDeg) <= toleranceDeg && kotlin.math.abs(tilt.rollDeg) <= toleranceDeg
}
