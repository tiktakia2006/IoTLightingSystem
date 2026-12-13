package ua.kpi.practical_example_9.domain

sealed interface AppError {
    data object NoConnection : AppError
    data object Timeout : AppError
    data object Unauthorized : AppError
    data object Forbidden : AppError
    data class NotFound(val what: String = "Ресурс") : AppError
    data class Validation(val details: String, val fields: Map<String, String> = emptyMap()) : AppError
    data class Server(val code: Int, val details: String = "") : AppError
    data class Parsing(val details: String = "") : AppError
    data class Unknown(val details: String = "") : AppError
}

val AppError.isRetryable: Boolean
    get() = when (this) {
        AppError.NoConnection -> true
        AppError.Timeout -> true
        is AppError.Server -> code >= 500 || code == 429
        else -> false
    }

fun AppError.brief(): String = when (this) {
    AppError.NoConnection -> "немає зв'язку з хабом"
    AppError.Timeout -> "хаб не відповів вчасно"
    AppError.Unauthorized -> "потрібен вхід у систему"
    AppError.Forbidden -> "недостатньо прав"
    is AppError.NotFound -> "$what не знайдено"
    is AppError.Validation -> details
    is AppError.Server -> "помилка сервера ($code)"
    is AppError.Parsing -> "некоректна відповідь сервера"
    is AppError.Unknown -> if (details.isBlank()) "невідома помилка" else details
}

sealed interface Outcome<out T> {
    data class Success<out T>(val value: T) : Outcome<T>
    data class Failure(val error: AppError) : Outcome<Nothing>
}

val Outcome<*>.isSuccess: Boolean
    get() = this is Outcome.Success

fun <T> Outcome<T>.valueOrNull(): T? = (this as? Outcome.Success)?.value

fun Outcome<*>.errorOrNull(): AppError? = (this as? Outcome.Failure)?.error

inline fun <T, R> Outcome<T>.map(transform: (T) -> R): Outcome<R> = when (this) {
    is Outcome.Success -> Outcome.Success(transform(value))
    is Outcome.Failure -> this
}

inline fun <T, R> Outcome<T>.flatMap(transform: (T) -> Outcome<R>): Outcome<R> = when (this) {
    is Outcome.Success -> transform(value)
    is Outcome.Failure -> this
}

inline fun <T> Outcome<T>.onSuccess(action: (T) -> Unit): Outcome<T> {
    if (this is Outcome.Success) action(value)
    return this
}

inline fun <T> Outcome<T>.onFailure(action: (AppError) -> Unit): Outcome<T> {
    if (this is Outcome.Failure) action(error)
    return this
}

fun <T> Outcome<T>.asUnit(): Outcome<Unit> = map { }
