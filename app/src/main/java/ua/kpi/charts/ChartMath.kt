package ua.kpi.charts

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

data class NiceScale(val min: Double, val max: Double, val step: Double) {
    val ticks: List<Double>
        get() {
            val count = ((max - min) / step).roundToInt().coerceIn(0, MAX_TICKS)
            return (0..count).map { min + it * step }
        }

    private companion object {
        const val MAX_TICKS = 50
    }
}

object ChartMath {

    fun niceNumber(range: Double, round: Boolean): Double {
        val exponent = floor(log10(range))
        val fraction = range / 10.0.pow(exponent)
        val nice = if (round) {
            when {
                fraction < 1.5 -> 1.0
                fraction < 3.0 -> 2.0
                fraction < 7.0 -> 5.0
                else -> 10.0
            }
        } else {
            when {
                fraction <= 1.0 -> 1.0
                fraction <= 2.0 -> 2.0
                fraction <= 5.0 -> 5.0
                else -> 10.0
            }
        }
        return nice * 10.0.pow(exponent)
    }

    fun niceScale(min: Double, max: Double, maxTicks: Int = 5): NiceScale {
        if (max - min < EPSILON) {
            val pad = if (abs(min) < EPSILON) 1.0 else abs(min) * 0.1
            return niceScale(min - pad, max + pad, maxTicks)
        }
        val range = niceNumber(max - min, false)
        val step = niceNumber(range / (maxTicks.coerceAtLeast(2) - 1), true)
        return NiceScale(floor(min / step) * step, ceil(max / step) * step, step)
    }

    fun fraction(value: Double, min: Double, max: Double): Double =
        if (max - min < EPSILON) 0.0 else ((value - min) / (max - min)).coerceIn(0.0, 1.0)

    fun nearestIndex(xs: List<Double>, x: Double): Int {
        if (xs.isEmpty()) return -1
        var best = 0
        var bestDistance = abs(xs[0] - x)
        for (i in 1 until xs.size) {
            val distance = abs(xs[i] - x)
            if (distance < bestDistance) {
                best = i
                bestDistance = distance
            }
        }
        return best
    }

    fun sliceFractions(values: List<Double>): List<Double> {
        val total = values.sumOf { it.coerceAtLeast(0.0) }
        if (total <= 0.0) return values.map { 0.0 }
        return values.map { it.coerceAtLeast(0.0) / total }
    }

    fun polarAngleDegrees(dx: Double, dy: Double): Double {
        val degrees = Math.toDegrees(atan2(dx, -dy))
        return ((degrees % 360.0) + 360.0) % 360.0
    }

    fun sliceAt(angleDegrees: Double, fractions: List<Double>): Int? {
        var end = 0.0
        for ((index, fraction) in fractions.withIndex()) {
            end += fraction * 360.0
            if (angleDegrees < end - EPSILON && fraction > 0.0) return index
        }
        return null
    }

    private const val EPSILON = 1e-9
}
