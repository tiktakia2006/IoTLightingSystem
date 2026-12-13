package ua.kpi.practical_example_9

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.Outcome
import ua.kpi.practical_example_9.domain.asUnit
import ua.kpi.practical_example_9.domain.brief
import ua.kpi.practical_example_9.domain.errorOrNull
import ua.kpi.practical_example_9.domain.isRetryable
import ua.kpi.practical_example_9.domain.isSuccess
import ua.kpi.practical_example_9.domain.map
import ua.kpi.practical_example_9.domain.onFailure
import ua.kpi.practical_example_9.domain.onSuccess
import ua.kpi.practical_example_9.domain.valueOrNull

class OutcomeTest {

    @Test
    fun map_transformsOnlySuccess() {
        val ok: Outcome<Int> = Outcome.Success(2)
        val bad: Outcome<Int> = Outcome.Failure(AppError.Timeout)
        assertEquals(Outcome.Success(4), ok.map { it * 2 })
        assertEquals(Outcome.Failure(AppError.Timeout), bad.map { it * 2 })
    }

    @Test
    fun accessors_exposeValueOrError() {
        val ok: Outcome<String> = Outcome.Success("a")
        val bad: Outcome<String> = Outcome.Failure(AppError.Forbidden)
        assertTrue(ok.isSuccess)
        assertFalse(bad.isSuccess)
        assertEquals("a", ok.valueOrNull())
        assertNull(bad.valueOrNull())
        assertNull(ok.errorOrNull())
        assertEquals(AppError.Forbidden, bad.errorOrNull())
        assertEquals(Outcome.Success(Unit), ok.asUnit())
    }

    @Test
    fun callbacks_runForMatchingBranchOnly() {
        var successCalls = 0
        var failureCalls = 0
        Outcome.Success(1).onSuccess { successCalls++ }.onFailure { failureCalls++ }
        Outcome.Failure(AppError.NoConnection).onSuccess { successCalls++ }.onFailure { failureCalls++ }
        assertEquals(1, successCalls)
        assertEquals(1, failureCalls)
    }

    @Test
    fun retryable_onlyForTransientProblems() {
        assertTrue(AppError.NoConnection.isRetryable)
        assertTrue(AppError.Timeout.isRetryable)
        assertTrue(AppError.Server(503).isRetryable)
        assertFalse(AppError.Server(400).isRetryable)
        assertFalse(AppError.Unauthorized.isRetryable)
        assertFalse(AppError.Forbidden.isRetryable)
        assertFalse(AppError.NotFound().isRetryable)
        assertFalse(AppError.Validation("x").isRetryable)
        assertFalse(AppError.Parsing().isRetryable)
    }

    @Test
    fun brief_hasTextForEveryError() {
        val all = listOf(
            AppError.NoConnection, AppError.Timeout, AppError.Unauthorized, AppError.Forbidden,
            AppError.NotFound("Світильник"), AppError.Validation("Некоректна назва"),
            AppError.Server(500), AppError.Parsing(), AppError.Unknown()
        )
        assertTrue(all.all { it.brief().isNotBlank() })
        assertEquals("Світильник не знайдено", AppError.NotFound("Світильник").brief())
        assertEquals("помилка сервера (502)", AppError.Server(502).brief())
        assertEquals("Некоректна назва", AppError.Validation("Некоректна назва").brief())
    }
}
