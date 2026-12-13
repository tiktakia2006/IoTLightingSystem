package ua.kpi.practical_example_12

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.practical_example_12.error.ErrorPresenter
import ua.kpi.practical_example_12.error.Severity
import ua.kpi.practical_example_9.domain.AppError

class ErrorPresenterTest {

    private val every = listOf(
        AppError.NoConnection, AppError.Timeout, AppError.Unauthorized, AppError.Forbidden,
        AppError.NotFound("Світильник"), AppError.Validation("Назва закоротка"),
        AppError.Server(500), AppError.Server(429), AppError.Parsing("x"), AppError.Unknown()
    )

    @Test
    fun everyError_hasUserFacingTitleAndMessage() {
        every.forEach {
            val info = ErrorPresenter.present(it)
            assertTrue(info.title.isNotBlank())
            assertTrue(info.message.isNotBlank())
        }
    }

    @Test
    fun retryButton_isOnlyOfferedWhenRetryCanHelp() {
        assertTrue(ErrorPresenter.present(AppError.NoConnection).canRetry)
        assertTrue(ErrorPresenter.present(AppError.Timeout).canRetry)
        assertTrue(ErrorPresenter.present(AppError.Server(503)).canRetry)
        assertTrue(ErrorPresenter.present(AppError.Server(429)).canRetry)
        assertTrue(ErrorPresenter.present(AppError.Parsing()).canRetry)
        assertFalse(ErrorPresenter.present(AppError.Server(400)).canRetry)
        assertFalse(ErrorPresenter.present(AppError.Forbidden).canRetry)
        assertFalse(ErrorPresenter.present(AppError.Unauthorized).canRetry)
        assertFalse(ErrorPresenter.present(AppError.Validation("x")).canRetry)
        assertFalse(ErrorPresenter.present(AppError.NotFound()).canRetry)
    }

    @Test
    fun onlyUnauthorized_asksToLogInAgain() {
        assertEquals(listOf(AppError.Unauthorized), every.filter { ErrorPresenter.present(it).requiresLogin })
    }

    @Test
    fun texts_areSpecificToTheSituation() {
        assertEquals("Немає зв'язку", ErrorPresenter.present(AppError.NoConnection).title)
        assertEquals("Помилка сервера (502)", ErrorPresenter.present(AppError.Server(502)).title)
        assertEquals("Забагато запитів за короткий час.", ErrorPresenter.present(AppError.Server(429)).message)
        assertEquals("Назва закоротка", ErrorPresenter.present(AppError.Validation("Назва закоротка")).message)
        assertEquals("Світильник більше не існує на сервері.", ErrorPresenter.present(AppError.NotFound("Світильник")).message)
        assertEquals("Сталася непередбачена помилка.", ErrorPresenter.present(AppError.Unknown()).message)
        assertEquals("Дивна помилка", ErrorPresenter.present(AppError.Unknown("Дивна помилка")).message)
        assertNull(ErrorPresenter.present(AppError.Forbidden).hint)
    }

    @Test
    fun severity_separatesWarningsFromErrors() {
        assertEquals(Severity.WARNING, ErrorPresenter.present(AppError.NoConnection).severity)
        assertEquals(Severity.ERROR, ErrorPresenter.present(AppError.Server(500)).severity)
    }

    @Test
    fun snackbarText_includesOperationWhenKnown() {
        assertEquals(
            "Видалення «Люстра»: Недостатньо прав. Ця дія доступна лише адміністратору.",
            ErrorPresenter.snackbarText(AppError.Forbidden, "Видалення «Люстра»")
        )
        assertEquals(
            "Немає зв'язку. Не вдалося підключитися до сервера. Перевірте інтернет.",
            ErrorPresenter.snackbarText(AppError.NoConnection, null)
        )
    }
}
