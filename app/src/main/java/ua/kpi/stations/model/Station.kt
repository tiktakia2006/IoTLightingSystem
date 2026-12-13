package ua.kpi.stations.model

import java.util.Locale
import ua.kpi.practical_example_7.model.LightingMode

enum class StationStatus(val title: String, val severity: Int) {
    ONLINE("Працює", 0),
    MAINTENANCE("Обслуговування", 1),
    OFFLINE("Немає зв'язку", 2),
    FAULT("Несправність", 3);

    val isProblem: Boolean
        get() = this == OFFLINE || this == FAULT
}

enum class StationType(val title: String) {
    STREET("Вулиця"),
    PARK("Парк"),
    COURTYARD("Двір"),
    SQUARE("Площа"),
    TRANSPORT("Транспорт"),
    FACADE("Фасад")
}

data class LightingStation(
    val id: Long,
    val code: String,
    val name: String,
    val district: String,
    val address: String,
    val type: StationType,
    val status: StationStatus,
    val location: GeoPoint,
    val lampCount: Int,
    val ratedPowerKw: Double,
    val loadPercent: Int,
    val mode: LightingMode = LightingMode.EVENING,
    val lastSeenMinutesAgo: Int = 0
) {
    val currentPowerKw: Double
        get() = if (status == StationStatus.ONLINE) ratedPowerKw * loadPercent.coerceIn(0, 100) / 100.0 else 0.0

    val isProblem: Boolean
        get() = status.isProblem
}

data class NewStation(
    val name: String,
    val district: String,
    val type: StationType,
    val lampCount: Int,
    val ratedPowerKw: Double,
    val location: GeoPoint
)

fun stationCode(id: Long): String = String.format(Locale.ROOT, "ШК-%02d", id)
