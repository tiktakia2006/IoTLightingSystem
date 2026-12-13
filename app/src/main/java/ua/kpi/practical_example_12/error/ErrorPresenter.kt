package ua.kpi.practical_example_12.error

import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.isRetryable

enum class Severity { INFO, WARNING, ERROR }

data class ErrorInfo(
    val title: String,
    val message: String,
    val hint: String?,
    val severity: Severity,
    val canRetry: Boolean,
    val requiresLogin: Boolean
)

object ErrorPresenter {

    fun present(error: AppError): ErrorInfo = when (error) {
        AppError.NoConnection -> ErrorInfo(
            title = "Немає зв'язку",
            message = "Не вдалося підключитися до сервера. Перевірте інтернет.",
            hint = "Поки зв'язку немає, показано збережені дані.",
            severity = Severity.WARNING,
            canRetry = true,
            requiresLogin = false
        )
        AppError.Timeout -> ErrorInfo(
            title = "Сервер не відповідає",
            message = "Запит виконувався занадто довго.",
            hint = "Спробуйте ще раз за кілька секунд.",
            severity = Severity.WARNING,
            canRetry = true,
            requiresLogin = false
        )
        AppError.Unauthorized -> ErrorInfo(
            title = "Потрібен вхід",
            message = "Сесія завершилась або токен недійсний.",
            hint = "Увійдіть у систему знову.",
            severity = Severity.WARNING,
            canRetry = false,
            requiresLogin = true
        )
        AppError.Forbidden -> ErrorInfo(
            title = "Недостатньо прав",
            message = "Ця дія доступна лише адміністратору.",
            hint = null,
            severity = Severity.ERROR,
            canRetry = false,
            requiresLogin = false
        )
        is AppError.NotFound -> ErrorInfo(
            title = "Не знайдено",
            message = "${error.what} більше не існує на сервері.",
            hint = "Оновіть список.",
            severity = Severity.WARNING,
            canRetry = false,
            requiresLogin = false
        )
        is AppError.Validation -> ErrorInfo(
            title = "Некоректні дані",
            message = error.details,
            hint = "Виправте значення й повторіть.",
            severity = Severity.WARNING,
            canRetry = false,
            requiresLogin = false
        )
        is AppError.Server -> ErrorInfo(
            title = "Помилка сервера (${error.code})",
            message = if (error.code == 429) {
                "Забагато запитів за короткий час."
            } else {
                "Сервер тимчасово не може виконати запит."
            },
            hint = "Це не помилка застосунку. Спробуйте трохи пізніше.",
            severity = Severity.ERROR,
            canRetry = error.isRetryable,
            requiresLogin = false
        )
        is AppError.Parsing -> ErrorInfo(
            title = "Некоректна відповідь",
            message = "Сервер надіслав дані у незрозумілому форматі.",
            hint = "Якщо помилка повторюється, повідомте розробників.",
            severity = Severity.ERROR,
            canRetry = true,
            requiresLogin = false
        )
        is AppError.Unknown -> ErrorInfo(
            title = "Щось пішло не так",
            message = error.details.ifBlank { "Сталася непередбачена помилка." },
            hint = null,
            severity = Severity.ERROR,
            canRetry = false,
            requiresLogin = false
        )
    }

    fun snackbarText(error: AppError, operation: String?): String {
        val info = present(error)
        val prefix = if (operation.isNullOrBlank()) "" else "$operation: "
        return "$prefix${info.title}. ${info.message}"
    }
}
