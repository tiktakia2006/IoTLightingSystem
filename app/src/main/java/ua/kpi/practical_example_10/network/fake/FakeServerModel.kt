package ua.kpi.practical_example_10.network.fake

import com.google.gson.Gson
import ua.kpi.practical_example_10.network.dto.ErrorBodyDto
import ua.kpi.practical_example_10.network.dto.ErrorEnvelopeDto

data class FakeRequest(
    val method: String,
    val path: String,
    val query: Map<String, String> = emptyMap(),
    val headers: Map<String, String> = emptyMap(),
    val body: String? = null
) {
    fun header(name: String): String? = headers[name.lowercase()]
}

data class FakeResponse(
    val code: Int,
    val body: String = "",
    val headers: Map<String, String> = emptyMap(),
    val delayMs: Long = 0,
    val failure: Throwable? = null
)

enum class NetworkMode(val title: String) {
    NORMAL("Норма"),
    OFFLINE("Немає мережі"),
    TIMEOUT("Таймаут"),
    SLOW("Повільна мережа"),
    SERVER_ERROR("Помилка 500"),
    UNAVAILABLE("Сервіс 503"),
    FLAKY("Нестабільна"),
    BAD_JSON("Пошкоджений JSON")
}

enum class Access { PUBLIC, USER, ADMIN }

fun interface RequestGuard {
    fun authorize(request: FakeRequest, required: Access): FakeResponse?
}

fun interface FakeEndpointHandler {
    fun handle(request: FakeRequest): FakeResponse?
}

object AllowAllGuard : RequestGuard {
    override fun authorize(request: FakeRequest, required: Access): FakeResponse? = null
}

object FakeJson {
    val gson: Gson = Gson()

    fun ok(payload: Any, code: Int = 200, headers: Map<String, String> = emptyMap()): FakeResponse =
        FakeResponse(code = code, body = gson.toJson(payload), headers = headers)

    fun empty(code: Int = 204): FakeResponse = FakeResponse(code = code)

    fun error(
        code: Int,
        errorCode: String,
        message: String,
        fields: Map<String, String>? = null,
        headers: Map<String, String> = emptyMap()
    ): FakeResponse = FakeResponse(
        code = code,
        body = gson.toJson(ErrorEnvelopeDto(ErrorBodyDto(errorCode, message, fields))),
        headers = headers
    )
}

fun reasonPhrase(code: Int): String = when (code) {
    200 -> "OK"
    201 -> "Created"
    204 -> "No Content"
    400 -> "Bad Request"
    401 -> "Unauthorized"
    403 -> "Forbidden"
    404 -> "Not Found"
    405 -> "Method Not Allowed"
    408 -> "Request Timeout"
    409 -> "Conflict"
    422 -> "Unprocessable Entity"
    429 -> "Too Many Requests"
    500 -> "Internal Server Error"
    502 -> "Bad Gateway"
    503 -> "Service Unavailable"
    else -> "Status $code"
}
