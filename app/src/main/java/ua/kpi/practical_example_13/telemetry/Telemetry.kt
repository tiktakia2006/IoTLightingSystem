package ua.kpi.practical_example_13.telemetry

import ua.kpi.stations.model.LightingStation

data class TelemetrySample(
    val stationId: Long,
    val timestamp: Long,
    val powerKw: Double,
    val voltageV: Double,
    val temperatureC: Double
)

enum class AlertKind(val title: String) {
    OVERLOAD("Перевантаження"),
    LOW_VOLTAGE("Занижена напруга"),
    HIGH_VOLTAGE("Завищена напруга"),
    OVERHEAT("Перегрів")
}

data class AlertKey(val stationId: Long, val kind: AlertKind)

data class TelemetryAlert(
    val stationId: Long,
    val kind: AlertKind,
    val value: Double,
    val timestamp: Long
) {
    val key: AlertKey
        get() = AlertKey(stationId, kind)
}

data class Thresholds(
    val overloadFraction: Double = 0.95,
    val minVoltageV: Double = 207.0,
    val maxVoltageV: Double = 253.0,
    val maxTemperatureC: Double = 70.0
)

fun TelemetrySample.alertsFor(
    station: LightingStation,
    thresholds: Thresholds = Thresholds()
): List<TelemetryAlert> {
    val alerts = ArrayList<TelemetryAlert>(2)
    if (powerKw > station.ratedPowerKw * thresholds.overloadFraction) {
        alerts.add(TelemetryAlert(stationId, AlertKind.OVERLOAD, powerKw, timestamp))
    }
    if (voltageV > 0.0 && voltageV < thresholds.minVoltageV) {
        alerts.add(TelemetryAlert(stationId, AlertKind.LOW_VOLTAGE, voltageV, timestamp))
    }
    if (voltageV > thresholds.maxVoltageV) {
        alerts.add(TelemetryAlert(stationId, AlertKind.HIGH_VOLTAGE, voltageV, timestamp))
    }
    if (temperatureC > thresholds.maxTemperatureC) {
        alerts.add(TelemetryAlert(stationId, AlertKind.OVERHEAT, temperatureC, timestamp))
    }
    return alerts
}

data class NetworkSnapshot(
    val latest: Map<Long, TelemetrySample> = emptyMap(),
    val totalPowerKw: Double = 0.0,
    val activeAlerts: Set<AlertKey> = emptySet(),
    val newAlerts: List<TelemetryAlert> = emptyList(),
    val samplesCount: Long = 0
) {
    val stationsReporting: Int
        get() = latest.size
}

fun NetworkSnapshot.accept(
    station: LightingStation,
    sample: TelemetrySample,
    thresholds: Thresholds = Thresholds()
): NetworkSnapshot {
    val updated = latest + (sample.stationId to sample)
    val current = sample.alertsFor(station, thresholds)
    val currentKeys = current.map { it.key }.toSet()
    val ownKeys = activeAlerts.filter { it.stationId == sample.stationId }.toSet()
    return NetworkSnapshot(
        latest = updated,
        totalPowerKw = updated.values.sumOf { it.powerKw },
        activeAlerts = (activeAlerts - ownKeys) + currentKeys,
        newAlerts = current.filter { it.key !in activeAlerts },
        samplesCount = samplesCount + 1
    )
}
