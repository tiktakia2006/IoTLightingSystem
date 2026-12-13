package ua.kpi.widgets

import androidx.compose.ui.graphics.Color
import kotlin.math.log10
import ua.kpi.sensors.model.SensorLimits
import ua.kpi.sensors.model.ThresholdStatus

data class GaugeZone(val from: Double, val to: Double, val status: ThresholdStatus)

object StatusColors {
    val normal = Color(0xFF2E7D32)
    val warning = Color(0xFFF9A825)
    val critical = Color(0xFFC62828)

    fun of(status: ThresholdStatus): Color = when (status) {
        ThresholdStatus.NORMAL -> normal
        ThresholdStatus.WARNING -> warning
        ThresholdStatus.CRITICAL -> critical
    }
}

object GaugeZones {
    fun build(limits: SensorLimits?, min: Double, max: Double): List<GaugeZone> {
        require(max > min) { "Верхня межа шкали має бути більшою за нижню" }
        if (limits == null) return listOf(GaugeZone(min, max, ThresholdStatus.NORMAL))
        val points = listOfNotNull(limits.criticalLow, limits.warningLow, limits.warningHigh, limits.criticalHigh)
            .filter { it > min && it < max }
            .distinct()
            .sorted()
        val edges = listOf(min) + points + listOf(max)
        val zones = ArrayList<GaugeZone>()
        for (i in 0 until edges.size - 1) {
            val from = edges[i]
            val to = edges[i + 1]
            val status = limits.evaluate((from + to) / 2.0)
            val last = zones.lastOrNull()
            if (last != null && last.status == status) {
                zones[zones.lastIndex] = last.copy(to = to)
            } else {
                zones.add(GaugeZone(from, to, status))
            }
        }
        return zones
    }
}

object LuxScale {
    const val MIN_LUX = 1.0
    const val MAX_LUX = 100_000.0
    val decades = listOf(1.0, 10.0, 100.0, 1_000.0, 10_000.0, 100_000.0)

    fun fraction(lux: Double): Double {
        val clamped = lux.coerceIn(MIN_LUX, MAX_LUX)
        return (log10(clamped) - log10(MIN_LUX)) / (log10(MAX_LUX) - log10(MIN_LUX))
    }

    fun describe(lux: Double): String = when {
        lux < 5.0 -> "Майже темно"
        lux < 50.0 -> "Сутінки"
        lux < 300.0 -> "Освітлене приміщення"
        lux < 1_000.0 -> "Яскраве приміщення"
        lux < 10_000.0 -> "Пасмурний день"
        else -> "Сонячний день"
    }

    fun label(lux: Double): String = if (lux >= 1_000.0) "${(lux / 1_000.0).toInt()}к" else lux.toInt().toString()
}

object BatteryLevels {
    fun status(percent: Int): ThresholdStatus = when {
        percent <= 15 -> ThresholdStatus.CRITICAL
        percent <= 30 -> ThresholdStatus.WARNING
        else -> ThresholdStatus.NORMAL
    }
}
