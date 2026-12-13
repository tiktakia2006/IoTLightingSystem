package ua.kpi.sensors.model

import java.util.Locale
import ua.kpi.stations.model.LightingStation

private val UK_LOCALE: Locale = Locale.forLanguageTag("uk-UA")

enum class Quantity(val title: String, val unit: String, val decimals: Int) {
    TEMPERATURE("Температура", "°C", 1),
    VOLTAGE("Напруга", "В", 2),
    CURRENT("Струм", "А", 2),
    ILLUMINANCE("Освітленість", "лк", 0)
}

enum class SensorOrigin(val title: String) {
    PHONE("Телефон"),
    STATION("Станція"),
    SIMULATED("Симуляція")
}

enum class ThresholdStatus(val title: String, val severity: Int) {
    NORMAL("Норма", 0),
    WARNING("Попередження", 1),
    CRITICAL("Небезпека", 2)
}

data class SensorLimits(
    val criticalLow: Double? = null,
    val warningLow: Double? = null,
    val warningHigh: Double? = null,
    val criticalHigh: Double? = null
) {
    fun evaluate(value: Double): ThresholdStatus = when {
        criticalLow != null && value < criticalLow -> ThresholdStatus.CRITICAL
        criticalHigh != null && value > criticalHigh -> ThresholdStatus.CRITICAL
        warningLow != null && value < warningLow -> ThresholdStatus.WARNING
        warningHigh != null && value > warningHigh -> ThresholdStatus.WARNING
        else -> ThresholdStatus.NORMAL
    }
}

data class SensorChannel(
    val id: String,
    val quantity: Quantity,
    val title: String,
    val origin: SensorOrigin,
    val displayMin: Double,
    val displayMax: Double,
    val limits: SensorLimits? = null
) {
    init {
        require(displayMax > displayMin) { "Верхня межа шкали має бути більшою за нижню" }
    }

    val displayRange: ClosedFloatingPointRange<Double>
        get() = displayMin..displayMax

    fun format(value: Double): String =
        String.format(UK_LOCALE, "%.${quantity.decimals}f %s", value, quantity.unit)
}

data class SensorReading(
    val channelId: String,
    val value: Double,
    val timestamp: Long
)

object SensorChannels {
    const val NOMINAL_VOLTAGE = 230.0

    val PHONE_TEMPERATURE = SensorChannel(
        id = "phone.battery.temperature",
        quantity = Quantity.TEMPERATURE,
        title = "Температура акумулятора",
        origin = SensorOrigin.PHONE,
        displayMin = 0.0,
        displayMax = 60.0,
        limits = SensorLimits(warningHigh = 40.0, criticalHigh = 45.0)
    )

    val PHONE_VOLTAGE = SensorChannel(
        id = "phone.battery.voltage",
        quantity = Quantity.VOLTAGE,
        title = "Напруга акумулятора",
        origin = SensorOrigin.PHONE,
        displayMin = 3.0,
        displayMax = 4.6,
        limits = SensorLimits(criticalLow = 3.3, warningLow = 3.5, warningHigh = 4.4, criticalHigh = 4.5)
    )

    val PHONE_CURRENT = SensorChannel(
        id = "phone.battery.current",
        quantity = Quantity.CURRENT,
        title = "Струм акумулятора",
        origin = SensorOrigin.PHONE,
        displayMin = 0.0,
        displayMax = 4.0,
        limits = SensorLimits(warningHigh = 3.0, criticalHigh = 3.6)
    )

    val PHONE_LIGHT = SensorChannel(
        id = "phone.light",
        quantity = Quantity.ILLUMINANCE,
        title = "Освітленість навколо",
        origin = SensorOrigin.PHONE,
        displayMin = 0.0,
        displayMax = 2_000.0
    )

    val PHONE_AMBIENT_TEMPERATURE = SensorChannel(
        id = "phone.ambient.temperature",
        quantity = Quantity.TEMPERATURE,
        title = "Температура повітря",
        origin = SensorOrigin.PHONE,
        displayMin = -10.0,
        displayMax = 50.0,
        limits = SensorLimits(warningHigh = 35.0, criticalHigh = 40.0)
    )

    val PHONE_BATTERY_CHANNELS = listOf(PHONE_TEMPERATURE, PHONE_VOLTAGE, PHONE_CURRENT)

    fun ratedCurrentA(station: LightingStation): Double =
        station.ratedPowerKw * 1_000.0 / NOMINAL_VOLTAGE

    fun stationTemperatureId(stationId: Long) = "station.$stationId.temperature"
    fun stationVoltageId(stationId: Long) = "station.$stationId.voltage"
    fun stationCurrentId(stationId: Long) = "station.$stationId.current"

    fun forStation(station: LightingStation): List<SensorChannel> {
        val rated = ratedCurrentA(station)
        return listOf(
            SensorChannel(
                id = stationTemperatureId(station.id),
                quantity = Quantity.TEMPERATURE,
                title = "${station.code}: температура шафи",
                origin = SensorOrigin.STATION,
                displayMin = 0.0,
                displayMax = 90.0,
                limits = SensorLimits(warningHigh = 60.0, criticalHigh = 70.0)
            ),
            SensorChannel(
                id = stationVoltageId(station.id),
                quantity = Quantity.VOLTAGE,
                title = "${station.code}: напруга мережі",
                origin = SensorOrigin.STATION,
                displayMin = 190.0,
                displayMax = 270.0,
                limits = SensorLimits(criticalLow = 207.0, warningLow = 215.0, warningHigh = 245.0, criticalHigh = 253.0)
            ),
            SensorChannel(
                id = stationCurrentId(station.id),
                quantity = Quantity.CURRENT,
                title = "${station.code}: струм навантаження",
                origin = SensorOrigin.STATION,
                displayMin = 0.0,
                displayMax = rated * 1.2,
                limits = SensorLimits(warningHigh = rated * 0.9, criticalHigh = rated * 0.95)
            )
        )
    }
}
