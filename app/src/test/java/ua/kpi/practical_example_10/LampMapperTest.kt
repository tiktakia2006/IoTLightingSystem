package ua.kpi.practical_example_10

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.practical_example_10.network.dto.LampDto
import ua.kpi.practical_example_10.network.dto.LampListDto
import ua.kpi.practical_example_10.network.dto.LampRequestDto
import ua.kpi.practical_example_10.network.dto.TelemetryDto
import ua.kpi.practical_example_10.network.dto.TelemetryItemDto
import ua.kpi.practical_example_10.network.toDto
import ua.kpi.practical_example_10.network.toLamp
import ua.kpi.practical_example_10.network.toLamps
import ua.kpi.practical_example_10.network.toRequest
import ua.kpi.practical_example_10.network.toTelemetry
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.Outcome
import ua.kpi.practical_example_9.domain.errorOrNull

class LampMapperTest {

    private val gson = Gson()

    private val full = LampDto(
        id = 3, name = "Торшер", zone = "Вітальня", nominalPowerW = 15.0, brightnessPercent = 50,
        isOn = false, hoursPerDay = 5.0, motionSensor = true, mode = "EVENING"
    )

    @Test
    fun dto_becomesDomainLamp() {
        val lamp = (full.toLamp() as Outcome.Success).value
        assertEquals(
            Lamp(3, "Торшер", "Вітальня", 15.0, 50, false, 5.0, true, LightingMode.EVENING),
            lamp
        )
    }

    @Test
    fun dto_withMissingRequiredFields_isParsingError() {
        assertTrue(full.copy(name = null).toLamp().errorOrNull() is AppError.Parsing)
        assertTrue(full.copy(id = null).toLamp().errorOrNull() is AppError.Parsing)
        assertTrue(full.copy(nominalPowerW = null).toLamp().errorOrNull() is AppError.Parsing)
    }

    @Test
    fun dto_withMissingOptionalFields_usesDefaults() {
        val minimal = LampDto(id = 1, name = "А", zone = "Кухня", nominalPowerW = 9.0, brightnessPercent = 140)
        val lamp = (minimal.toLamp() as Outcome.Success).value
        assertEquals(100, lamp.brightnessPercent)
        assertEquals(true, lamp.isOn)
        assertEquals(6.0, lamp.hoursPerDay, 0.0)
        assertEquals(false, lamp.motionSensor)
        assertEquals(LightingMode.DAY, lamp.mode)
    }

    @Test
    fun unknownMode_fallsBackToDay() {
        val lamp = (full.copy(mode = "DISCO").toLamp() as Outcome.Success).value
        assertEquals(LightingMode.DAY, lamp.mode)
    }

    @Test
    fun list_failsAsAWholeWhenOneItemIsBroken() {
        val ok = LampListDto(lamps = listOf(full, full.copy(id = 4)))
        assertEquals(2, (ok.toLamps() as Outcome.Success).value.size)
        assertTrue(LampListDto(lamps = listOf(full, null)).toLamps().errorOrNull() is AppError.Parsing)
        assertTrue(LampListDto(lamps = listOf(full.copy(zone = null))).toLamps().errorOrNull() is AppError.Parsing)
        assertTrue(LampListDto(lamps = null).toLamps().errorOrNull() is AppError.Parsing)
    }

    @Test
    fun json_usesSnakeCaseNames() {
        val json = gson.toJson(full)
        assertTrue(json.contains("\"nominal_power_w\":15.0"))
        assertTrue(json.contains("\"brightness_percent\":50"))
        assertTrue(json.contains("\"is_on\":false"))
        val back = gson.fromJson(json, LampDto::class.java)
        assertEquals(full, back)
    }

    @Test
    fun json_missingFieldsBecomeNullInsteadOfCrashing() {
        val parsed = gson.fromJson("""{"id":7,"name":"Нічник"}""", LampDto::class.java)
        assertEquals(7L, parsed.id)
        assertEquals(null, parsed.zone)
        assertTrue(parsed.toLamp().errorOrNull() is AppError.Parsing)
    }

    @Test
    fun request_trimsNameAndSendsEnumName() {
        val lamp = Lamp(name = "  Бра  ", zone = "Спальня", nominalPowerW = 8.0, brightnessPercent = 40, mode = LightingMode.NIGHT)
        val request: LampRequestDto = lamp.toRequest()
        assertEquals("Бра", request.name)
        assertEquals("NIGHT", request.mode)
        assertEquals(lamp.copy(id = 5).toDto().id, 5L)
    }

    @Test
    fun telemetry_isMappedAndValidated() {
        val dto = TelemetryDto(
            items = listOf(TelemetryItemDto(1, "Люстра", 48.0, 80), TelemetryItemDto(2, "Торшер", 7.5, 50)),
            totalPowerW = 55.5,
            generatedAt = 10L
        )
        val telemetry = (dto.toTelemetry() as Outcome.Success).value
        assertEquals(2, telemetry.items.size)
        assertEquals(55.5, telemetry.totalPowerW, 0.0001)
        assertTrue(dto.copy(items = listOf(TelemetryItemDto(1, null, 1.0, 1))).toTelemetry().errorOrNull() is AppError.Parsing)
        assertTrue(dto.copy(items = null).toTelemetry().errorOrNull() is AppError.Parsing)
    }
}
