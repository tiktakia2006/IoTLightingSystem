package ua.kpi.practical_example_5.data

data class ZoneInfo(
    val id: Int,
    val name: String,
    val lamps: Int,
    val powerW: Int,
    val mode: String
)

object SampleZones {
    val all: List<ZoneInfo> = listOf(
        ZoneInfo(1, "Вітальня", 4, 48, "Вечір"),
        ZoneInfo(2, "Кухня", 3, 36, "День"),
        ZoneInfo(3, "Спальня", 2, 14, "Ніч"),
        ZoneInfo(4, "Коридор", 2, 18, "День"),
        ZoneInfo(5, "Двір", 3, 60, "Ніч")
    )

    fun find(id: Int): ZoneInfo? = all.firstOrNull { it.id == id }

    fun totalPowerW(): Int = all.sumOf { it.powerW }
}
