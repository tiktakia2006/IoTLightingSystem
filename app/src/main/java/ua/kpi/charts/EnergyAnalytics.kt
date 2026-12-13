package ua.kpi.charts

import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.model.StationStatus
import ua.kpi.stations.model.StationType

object LightingSchedule {
    fun mode(hour: Int): LightingMode = when (hour) {
        in 0..5 -> LightingMode.NIGHT
        in 6..7 -> LightingMode.EVENING
        in 8..17 -> LightingMode.DAY
        in 18..22 -> LightingMode.EVENING
        else -> LightingMode.NIGHT
    }

    fun brightness(type: StationType, hour: Int): Int {
        val base = mode(hour).brightness
        return when (type) {
            StationType.FACADE -> if (hour in 18..23) LightingMode.EVENING.brightness else 0
            StationType.PARK, StationType.COURTYARD -> if (hour >= 22) LightingMode.NIGHT.brightness else base
            else -> base
        }
    }
}

data class HourlyPoint(val hour: Int, val powerKw: Double) {
    val energyKwh: Double
        get() = powerKw
}

data class DailyPoint(val dayIndex: Int, val label: String, val energyKwh: Double)

data class DaySummary(
    val energyKwh: Double,
    val peakKw: Double,
    val peakHour: Int,
    val baselineKwh: Double,
    val savingsKwh: Double,
    val savingsPercent: Double,
    val cost: Double,
    val tariff: Double
)

object EnergyAnalytics {
    const val TARIFF_UAH_PER_KWH = 4.32
    private val DAY_FACTORS = listOf(1.00, 1.00, 1.01, 0.99, 1.02, 1.06, 1.08)
    private val DAY_LABELS = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Нд")

    private fun working(stations: List<LightingStation>) = stations.filter { it.status == StationStatus.ONLINE }

    fun hourly(stations: List<LightingStation>): List<HourlyPoint> {
        val active = working(stations)
        return (0..23).map { hour ->
            HourlyPoint(hour, active.sumOf { it.ratedPowerKw * LightingSchedule.brightness(it.type, hour) / 100.0 })
        }
    }

    fun summary(stations: List<LightingStation>, tariff: Double = TARIFF_UAH_PER_KWH): DaySummary {
        val points = hourly(stations)
        val energy = points.sumOf { it.energyKwh }
        val peak = points.maxByOrNull { it.powerKw }
        val baseline = working(stations).sumOf { it.ratedPowerKw * LightingMode.EVENING.brightness / 100.0 * 24.0 }
        val savings = (baseline - energy).coerceAtLeast(0.0)
        return DaySummary(
            energyKwh = energy,
            peakKw = peak?.powerKw ?: 0.0,
            peakHour = peak?.hour ?: 0,
            baselineKwh = baseline,
            savingsKwh = savings,
            savingsPercent = if (baseline > 0.0) savings / baseline * 100.0 else 0.0,
            cost = energy * tariff,
            tariff = tariff
        )
    }

    fun weekly(stations: List<LightingStation>): List<DailyPoint> {
        val daily = hourly(stations).sumOf { it.energyKwh }
        return DAY_FACTORS.mapIndexed { index, factor -> DailyPoint(index, DAY_LABELS[index], daily * factor) }
    }

    fun byDistrict(stations: List<LightingStation>): List<Pair<String, Double>> =
        working(stations)
            .groupBy { it.district }
            .map { (district, list) ->
                district to (0..23).sumOf { hour ->
                    list.sumOf { it.ratedPowerKw * LightingSchedule.brightness(it.type, hour) / 100.0 }
                }
            }
            .sortedByDescending { it.second }
}
