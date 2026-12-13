package ua.kpi.practical_example_10.network

import com.google.gson.Gson
import com.google.gson.JsonParseException
import java.io.IOException
import java.net.SocketTimeoutException
import ua.kpi.practical_example_10.network.dto.ErrorEnvelopeDto
import ua.kpi.practical_example_9.domain.AppError

object HttpErrorMapper {
    private val gson = Gson()

    fun map(code: Int, body: String?): AppError {
        val parsed = parseBody(body)
        val message = parsed?.message?.takeIf { it.isNotBlank() }
        return when (code) {
            400 -> AppError.Validation(message ?: "Некоректний запит", parsed?.fields.orEmpty())
            401 -> AppError.Unauthorized
            403 -> AppError.Forbidden
            404 -> AppError.NotFound("Ресурс")
            408 -> AppError.Timeout
            409 -> AppError.Validation(message ?: "Конфлікт даних", parsed?.fields.orEmpty())
            422 -> AppError.Validation(message ?: "Дані не пройшли перевірку", parsed?.fields.orEmpty())
            429 -> AppError.Server(code, message ?: "Забагато запитів")
            in 500..599 -> AppError.Server(code, message.orEmpty())
            else -> AppError.Unknown(message ?: "HTTP $code")
        }
    }

    private fun parseBody(body: String?): ParsedError? {
        if (body.isNullOrBlank()) return null
        return try {
            gson.fromJson(body, ErrorEnvelopeDto::class.java)?.error?.let { ParsedError(it.message, it.fields) }
        } catch (e: JsonParseException) {
            null
        }
    }

    private class ParsedError(val message: String?, val fields: Map<String, String>?)
}

object ThrowableMapper {
    fun map(error: Throwable): AppError = when (error) {
        is SocketTimeoutException -> AppError.Timeout
        is JsonParseException -> AppError.Parsing(error.message.orEmpty())
        is IOException -> AppError.NoConnection
        else -> AppError.Unknown(error.message ?: error.javaClass.simpleName)
    }
}
