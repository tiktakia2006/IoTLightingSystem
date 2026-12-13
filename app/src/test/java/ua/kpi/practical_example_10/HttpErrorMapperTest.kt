package ua.kpi.practical_example_10

import com.google.gson.JsonSyntaxException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.practical_example_10.network.HttpErrorMapper
import ua.kpi.practical_example_10.network.ThrowableMapper
import ua.kpi.practical_example_9.domain.AppError

class HttpErrorMapperTest {

    private val envelope =
        """{"error":{"code":"validation_failed","message":"Назва: від 2 до 30 символів","fields":{"name":"Назва: від 2 до 30 символів"}}}"""

    @Test
    fun statusCodes_mapToDomainErrors() {
        assertEquals(AppError.Unauthorized, HttpErrorMapper.map(401, null))
        assertEquals(AppError.Forbidden, HttpErrorMapper.map(403, null))
        assertEquals(AppError.NotFound("Ресурс"), HttpErrorMapper.map(404, null))
        assertEquals(AppError.Timeout, HttpErrorMapper.map(408, null))
        assertEquals(AppError.Server(500), HttpErrorMapper.map(500, null))
        assertEquals(AppError.Server(503), HttpErrorMapper.map(503, ""))
        assertEquals(AppError.Server(429, "Забагато запитів"), HttpErrorMapper.map(429, null))
        assertEquals(AppError.Unknown("HTTP 418"), HttpErrorMapper.map(418, null))
    }

    @Test
    fun validationErrors_carryMessageAndFields() {
        val error = HttpErrorMapper.map(422, envelope) as AppError.Validation
        assertEquals("Назва: від 2 до 30 символів", error.details)
        assertEquals(mapOf("name" to "Назва: від 2 до 30 символів"), error.fields)
    }

    @Test
    fun badRequest_withoutBody_hasDefaultText() {
        val error = HttpErrorMapper.map(400, null) as AppError.Validation
        assertEquals("Некоректний запит", error.details)
        assertTrue(error.fields.isEmpty())
    }

    @Test
    fun serverError_keepsServerMessage() {
        val body = """{"error":{"code":"internal_error","message":"База даних недоступна"}}"""
        assertEquals(AppError.Server(500, "База даних недоступна"), HttpErrorMapper.map(500, body))
    }

    @Test
    fun brokenErrorBody_isIgnored() {
        assertEquals(AppError.Server(502), HttpErrorMapper.map(502, "<html>Bad gateway</html>"))
        assertEquals(AppError.Unauthorized, HttpErrorMapper.map(401, "{"))
    }

    @Test
    fun throwables_mapToNetworkErrors() {
        assertEquals(AppError.Timeout, ThrowableMapper.map(SocketTimeoutException("t")))
        assertEquals(AppError.NoConnection, ThrowableMapper.map(UnknownHostException("host")))
        assertEquals(AppError.NoConnection, ThrowableMapper.map(ConnectException("refused")))
        assertEquals(AppError.NoConnection, ThrowableMapper.map(IOException("reset")))
        assertTrue(ThrowableMapper.map(JsonSyntaxException("bad")) is AppError.Parsing)
        assertEquals(AppError.Unknown("boom"), ThrowableMapper.map(IllegalStateException("boom")))
    }
}
