package ua.kpi.common

import java.util.Locale

object SeriesDescription {
    fun of(values: List<Double>, unit: String = ""): String {
        if (values.isEmpty()) return "Графік без даних"
        val suffix = if (unit.isBlank()) "" else " $unit"
        fun text(value: Double): String = String.format(Locale.ROOT, "%.1f", value) + suffix
        return "Графік із ${values.size} точок. Мінімум ${text(values.min())}, " +
            "максимум ${text(values.max())}, останнє значення ${text(values.last())}"
    }
}
