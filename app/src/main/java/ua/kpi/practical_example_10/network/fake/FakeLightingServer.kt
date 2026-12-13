package ua.kpi.practical_example_10.network.fake

import com.google.gson.JsonParseException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import ua.kpi.practical_example_10.network.dto.ApplyModeDto
import ua.kpi.practical_example_10.network.dto.LampListDto
import ua.kpi.practical_example_10.network.dto.LampRequestDto
import ua.kpi.practical_example_10.network.dto.LampStatePatchDto
import ua.kpi.practical_example_10.network.dto.TelemetryDto
import ua.kpi.practical_example_10.network.dto.TelemetryItemDto
import ua.kpi.practical_example_10.network.toDto
import ua.kpi.practical_example_6.forms.Zones
import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.practical_example_7.repository.SampleLamps
import ua.kpi.practical_example_9.domain.parseMode

class FakeLightingServer(
    initial: List<Lamp> = SampleLamps.all,
    private val guard: RequestGuard = AllowAllGuard,
    private val handlers: List<FakeEndpointHandler> = emptyList(),
    private val baseLatencyMs: Long = 120,
    private val timeoutDelayMs: Long = 1_500,
    private val slowDelayMs: Long = 2_500,
    private val flakyBudget: Int = 2,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private var lamps: List<Lamp> = initial.mapIndexed { index, lamp -> lamp.copy(id = index + 1L) }
    private var nextId: Long = initial.size + 1L
    private val modeState = MutableStateFlow(NetworkMode.NORMAL)
    private val flakyState = MutableStateFlow(0)
    private var handled = 0

    val mode: StateFlow<NetworkMode> = modeState.asStateFlow()
    val flakyFailuresLeft: StateFlow<Int> = flakyState.asStateFlow()
    val requestCount: Int
        @Synchronized get() = handled

    fun setMode(value: NetworkMode) {
        modeState.value = value
        flakyState.value = if (value == NetworkMode.FLAKY) flakyBudget else 0
    }

    @Synchronized
    fun snapshot(): List<Lamp> = lamps

    @Synchronized
    fun handle(request: FakeRequest): FakeResponse {
        handled++
        val problem = networkProblem()
        if (problem != null) return problem
        return decorate(route(request))
    }

    private fun networkProblem(): FakeResponse? = when (modeState.value) {
        NetworkMode.OFFLINE -> FakeResponse(
            code = 0,
            failure = UnknownHostException("Unable to resolve host \"iot-hub.example\"")
        )
        NetworkMode.TIMEOUT -> FakeResponse(
            code = 0,
            delayMs = timeoutDelayMs,
            failure = SocketTimeoutException("timeout")
        )
        NetworkMode.SERVER_ERROR -> FakeJson.error(
            500, "internal_error", "Внутрішня помилка сервера"
        ).copy(delayMs = baseLatencyMs)
        NetworkMode.UNAVAILABLE -> FakeJson.error(
            503, "unavailable", "Сервіс тимчасово недоступний", headers = mapOf("Retry-After" to "5")
        ).copy(delayMs = baseLatencyMs)
        NetworkMode.FLAKY -> if (flakyState.value > 0) {
            flakyState.value = flakyState.value - 1
            FakeJson.error(503, "unavailable", "Сервіс тимчасово недоступний").copy(delayMs = baseLatencyMs)
        } else {
            null
        }
        else -> null
    }

    private fun decorate(response: FakeResponse): FakeResponse {
        val current = modeState.value
        val extraDelay = if (current == NetworkMode.SLOW) slowDelayMs else 0L
        var body = response.body
        if (current == NetworkMode.BAD_JSON && response.code in 200..299 && body.isNotEmpty()) {
            body = body.take(body.length * 2 / 3)
        }
        return response.copy(body = body, delayMs = response.delayMs + baseLatencyMs + extraDelay)
    }

    private fun route(request: FakeRequest): FakeResponse {
        for (handler in handlers) {
            val response = handler.handle(request)
            if (response != null) return response
        }
        val path = request.path.removePrefix(API_PREFIX).trim('/')
        val segments = if (path.isEmpty()) emptyList() else path.split('/')
        val method = request.method.uppercase()
        return when {
            segments == listOf("lamps") && method == "GET" ->
                secured(request, Access.USER) { listLamps(request) }
            segments == listOf("lamps") && method == "POST" ->
                secured(request, Access.USER) { createLamp(request) }
            segments == listOf("lamps", "telemetry") && method == "GET" ->
                secured(request, Access.USER) { telemetry() }
            segments == listOf("modes", "apply") && method == "POST" ->
                secured(request, Access.USER) { applyMode(request) }
            segments.size == 2 && segments[0] == "lamps" -> lampById(request, segments[1], method)
            segments.size == 3 && segments[0] == "lamps" && segments[2] == "state" && method == "PATCH" ->
                secured(request, Access.USER) { patchState(request, segments[1]) }
            else -> FakeJson.error(404, "not_found", "Маршрут ${request.method} ${request.path} не існує")
        }
    }

    private inline fun secured(request: FakeRequest, access: Access, action: () -> FakeResponse): FakeResponse =
        guard.authorize(request, access) ?: action()

    private fun lampById(request: FakeRequest, rawId: String, method: String): FakeResponse {
        val id = rawId.toLongOrNull()
            ?: return FakeJson.error(404, "not_found", "Світильник «$rawId» не знайдено")
        return when (method) {
            "GET" -> secured(request, Access.USER) { getLamp(id) }
            "PUT" -> secured(request, Access.USER) { updateLamp(request, id) }
            "DELETE" -> secured(request, Access.ADMIN) { deleteLamp(id) }
            else -> FakeJson.error(405, "method_not_allowed", "Метод $method не підтримується")
        }
    }

    private fun listLamps(request: FakeRequest): FakeResponse {
        val zone = request.query["zone"]
        val selected = if (zone.isNullOrBlank()) lamps else lamps.filter { it.zone == zone }
        return FakeJson.ok(
            LampListDto(
                lamps = selected.map { it.toDto() },
                total = selected.size,
                updatedAt = Instant.ofEpochMilli(clock()).toString()
            )
        )
    }

    private fun getLamp(id: Long): FakeResponse {
        val lamp = lamps.firstOrNull { it.id == id } ?: return notFound(id)
        return FakeJson.ok(lamp.toDto())
    }

    private fun createLamp(request: FakeRequest): FakeResponse {
        val dto = readBody(request, LampRequestDto::class.java) ?: return badRequest()
        val errors = validate(dto)
        if (errors.isNotEmpty()) return invalid(errors)
        val created = Lamp(
            id = nextId++,
            name = dto.name.orEmpty().trim(),
            zone = dto.zone.orEmpty(),
            nominalPowerW = dto.nominalPowerW ?: 0.0,
            brightnessPercent = dto.brightnessPercent ?: 0,
            isOn = dto.isOn ?: true,
            hoursPerDay = dto.hoursPerDay ?: 6.0,
            motionSensor = dto.motionSensor ?: false,
            mode = parseMode(dto.mode)
        )
        lamps = lamps + created
        return FakeJson.ok(created.toDto(), code = 201, headers = mapOf("Location" to "$API_PREFIX/lamps/${created.id}"))
    }

    private fun updateLamp(request: FakeRequest, id: Long): FakeResponse {
        val current = lamps.firstOrNull { it.id == id } ?: return notFound(id)
        val dto = readBody(request, LampRequestDto::class.java) ?: return badRequest()
        val errors = validate(dto)
        if (errors.isNotEmpty()) return invalid(errors)
        val updated = current.copy(
            name = dto.name.orEmpty().trim(),
            zone = dto.zone.orEmpty(),
            nominalPowerW = dto.nominalPowerW ?: current.nominalPowerW,
            brightnessPercent = dto.brightnessPercent ?: current.brightnessPercent,
            isOn = dto.isOn ?: current.isOn,
            hoursPerDay = dto.hoursPerDay ?: current.hoursPerDay,
            motionSensor = dto.motionSensor ?: current.motionSensor,
            mode = if (dto.mode == null) current.mode else parseMode(dto.mode)
        )
        lamps = lamps.map { if (it.id == id) updated else it }
        return FakeJson.ok(updated.toDto())
    }

    private fun patchState(request: FakeRequest, rawId: String): FakeResponse {
        val id = rawId.toLongOrNull() ?: return FakeJson.error(404, "not_found", "Світильник «$rawId» не знайдено")
        val current = lamps.firstOrNull { it.id == id } ?: return notFound(id)
        val dto = readBody(request, LampStatePatchDto::class.java) ?: return badRequest()
        val brightness = dto.brightnessPercent
        if (brightness != null && brightness !in 0..100) {
            return invalid(mapOf("brightness_percent" to "Яскравість: від 0 до 100"))
        }
        val updated = current.copy(
            isOn = dto.isOn ?: current.isOn,
            brightnessPercent = brightness ?: current.brightnessPercent
        )
        lamps = lamps.map { if (it.id == id) updated else it }
        return FakeJson.ok(updated.toDto())
    }

    private fun deleteLamp(id: Long): FakeResponse {
        if (lamps.none { it.id == id }) return notFound(id)
        lamps = lamps.filterNot { it.id == id }
        return FakeJson.empty()
    }

    private fun applyMode(request: FakeRequest): FakeResponse {
        val dto = readBody(request, ApplyModeDto::class.java) ?: return badRequest()
        val mode = LightingMode.values().firstOrNull { it.name == dto.mode }
            ?: return invalid(mapOf("mode" to "Допустимі режими: DAY, EVENING, NIGHT"))
        lamps = lamps.map { it.copy(mode = mode, brightnessPercent = mode.brightness, isOn = true) }
        return FakeJson.ok(
            LampListDto(
                lamps = lamps.map { it.toDto() },
                total = lamps.size,
                updatedAt = Instant.ofEpochMilli(clock()).toString()
            )
        )
    }

    private fun telemetry(): FakeResponse {
        val items = lamps.map {
            TelemetryItemDto(
                lampId = it.id,
                lampName = it.name,
                powerW = it.currentPowerW,
                brightnessPercent = it.brightnessPercent
            )
        }
        return FakeJson.ok(
            TelemetryDto(
                items = items,
                totalPowerW = lamps.sumOf { it.currentPowerW },
                generatedAt = clock()
            )
        )
    }

    private fun validate(dto: LampRequestDto): Map<String, String> {
        val errors = LinkedHashMap<String, String>()
        val name = dto.name?.trim().orEmpty()
        if (name.length < 2 || name.length > 30) errors["name"] = "Назва: від 2 до 30 символів"
        val zone = dto.zone
        if (zone == null || zone !in Zones.names) errors["zone"] = "Невідома зона"
        val power = dto.nominalPowerW
        if (power == null || power <= 0.0 || power > 1000.0) errors["nominal_power_w"] = "Потужність: від 1 до 1000 Вт"
        val brightness = dto.brightnessPercent
        if (brightness == null || brightness !in 0..100) errors["brightness_percent"] = "Яскравість: від 0 до 100"
        val hours = dto.hoursPerDay
        if (hours != null && (hours < 0.0 || hours > 24.0)) errors["hours_per_day"] = "Години: від 0 до 24"
        return errors
    }

    private fun <T> readBody(request: FakeRequest, type: Class<T>): T? {
        val text = request.body
        if (text.isNullOrBlank()) return null
        return try {
            FakeJson.gson.fromJson(text, type)
        } catch (e: JsonParseException) {
            null
        }
    }

    private fun notFound(id: Long): FakeResponse =
        FakeJson.error(404, "not_found", "Світильник №$id не знайдено")

    private fun badRequest(): FakeResponse =
        FakeJson.error(400, "bad_request", "Тіло запиту порожнє або має неправильний формат")

    private fun invalid(fields: Map<String, String>): FakeResponse =
        FakeJson.error(422, "validation_failed", fields.values.first(), fields)

    companion object {
        const val API_PREFIX = "/api/v1"
    }
}
