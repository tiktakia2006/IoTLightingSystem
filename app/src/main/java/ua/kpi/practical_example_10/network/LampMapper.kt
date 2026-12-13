package ua.kpi.practical_example_10.network

import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_9.domain.parseMode
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.Outcome
import ua.kpi.practical_example_10.network.dto.LampDto
import ua.kpi.practical_example_10.network.dto.LampListDto
import ua.kpi.practical_example_10.network.dto.LampRequestDto
import ua.kpi.practical_example_10.network.dto.TelemetryDto

fun LampDto.toLamp(): Outcome<Lamp> {
    val lampId = id
    val lampName = name
    val lampZone = zone
    val power = nominalPowerW
    val brightness = brightnessPercent
    if (lampId == null || lampName == null || lampZone == null || power == null || brightness == null) {
        return Outcome.Failure(AppError.Parsing("у відповіді бракує обов'язкових полів світильника"))
    }
    return Outcome.Success(
        Lamp(
            id = lampId,
            name = lampName,
            zone = lampZone,
            nominalPowerW = power,
            brightnessPercent = brightness.coerceIn(0, 100),
            isOn = isOn ?: true,
            hoursPerDay = hoursPerDay ?: 6.0,
            motionSensor = motionSensor ?: false,
            mode = parseMode(mode)
        )
    )
}

fun LampListDto.toLamps(): Outcome<List<Lamp>> {
    val items = lamps ?: return Outcome.Failure(AppError.Parsing("у відповіді немає поля lamps"))
    val result = ArrayList<Lamp>(items.size)
    for (item in items) {
        if (item == null) return Outcome.Failure(AppError.Parsing("у списку є порожній елемент"))
        when (val lamp = item.toLamp()) {
            is Outcome.Success -> result.add(lamp.value)
            is Outcome.Failure -> return lamp
        }
    }
    return Outcome.Success(result)
}

fun Lamp.toDto(): LampDto = LampDto(
    id = id,
    name = name,
    zone = zone,
    nominalPowerW = nominalPowerW,
    brightnessPercent = brightnessPercent,
    isOn = isOn,
    hoursPerDay = hoursPerDay,
    motionSensor = motionSensor,
    mode = mode.name
)

fun Lamp.toRequest(): LampRequestDto = LampRequestDto(
    name = name.trim(),
    zone = zone,
    nominalPowerW = nominalPowerW,
    brightnessPercent = brightnessPercent,
    isOn = isOn,
    hoursPerDay = hoursPerDay,
    motionSensor = motionSensor,
    mode = mode.name
)

data class TelemetryItem(val lampId: Long, val lampName: String, val powerW: Double, val brightnessPercent: Int)

data class Telemetry(val items: List<TelemetryItem>, val totalPowerW: Double, val generatedAt: Long)

fun TelemetryDto.toTelemetry(): Outcome<Telemetry> {
    val source = items ?: return Outcome.Failure(AppError.Parsing("у відповіді немає поля items"))
    val result = ArrayList<TelemetryItem>(source.size)
    for (item in source) {
        val lampId = item?.lampId
        val lampName = item?.lampName
        val power = item?.powerW
        if (item == null || lampId == null || lampName == null || power == null) {
            return Outcome.Failure(AppError.Parsing("некоректний запис телеметрії"))
        }
        result.add(TelemetryItem(lampId, lampName, power, item.brightnessPercent ?: 0))
    }
    return Outcome.Success(Telemetry(result, totalPowerW ?: result.sumOf { it.powerW }, generatedAt ?: 0L))
}
