package ua.kpi.practical_example_10

import com.google.gson.JsonSyntaxException
import java.io.IOException
import java.net.SocketTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import retrofit2.Response
import ua.kpi.practical_example_10.network.safeApiCall
import ua.kpi.practical_example_10.network.safeUnitCall
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.Outcome
import ua.kpi.practical_example_9.domain.errorOrNull

class ApiCallTest {

    private fun errorBody(text: String) = text.toResponseBody("application/json".toMediaType())

    @Test
    fun successfulResponse_becomesSuccess(): Unit = runBlocking<Unit> {
        val result = safeApiCall { Response.success("ok") }
        assertEquals(Outcome.Success("ok"), result)
    }

    @Test
    fun emptyBodyOnDataCall_isParsingError(): Unit = runBlocking<Unit> {
        val result = safeApiCall<String> { Response.success(null) }
        assertTrue(result.errorOrNull() is AppError.Parsing)
    }

    @Test
    fun unitCall_ignoresMissingBody(): Unit = runBlocking<Unit> {
        val result = safeUnitCall { Response.success<Unit>(null) }
        assertEquals(Outcome.Success(Unit), result)
    }

    @Test
    fun httpErrors_areMappedByStatusCode(): Unit = runBlocking<Unit> {
        val notFound = safeApiCall<String> { Response.error(404, errorBody("{}")) }
        assertTrue(notFound.errorOrNull() is AppError.NotFound)

        val body = """{"error":{"message":"Помилка даних","fields":{"zone":"Невідома зона"}}}"""
        val invalid = safeApiCall<String> { Response.error(422, errorBody(body)) }
        val error = invalid.errorOrNull() as AppError.Validation
        assertEquals("Помилка даних", error.details)
        assertEquals("Невідома зона", error.fields["zone"])

        val unit = safeUnitCall { Response.error<Unit>(403, errorBody("")) }
        assertEquals(AppError.Forbidden, unit.errorOrNull())
    }

    @Test
    fun exceptions_areTranslatedNotThrown(): Unit = runBlocking<Unit> {
        assertEquals(AppError.Timeout, safeApiCall<String> { throw SocketTimeoutException() }.errorOrNull())
        assertEquals(AppError.NoConnection, safeApiCall<String> { throw IOException("down") }.errorOrNull())
        assertTrue(safeApiCall<String> { throw JsonSyntaxException("bad") }.errorOrNull() is AppError.Parsing)
        assertTrue(safeUnitCall { throw IllegalStateException("x") }.errorOrNull() is AppError.Unknown)
    }

    @Test
    fun cancellation_isNeverSwallowed(): Unit = runBlocking<Unit> {
        try {
            safeApiCall<String> { throw CancellationException("stop") }
            fail("CancellationException must propagate")
        } catch (expected: CancellationException) {
            assertEquals("stop", expected.message)
        }
    }
}
