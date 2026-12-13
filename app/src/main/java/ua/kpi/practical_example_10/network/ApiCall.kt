package ua.kpi.practical_example_10.network

import kotlin.coroutines.cancellation.CancellationException
import retrofit2.Response
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.Outcome

private fun failureOf(response: Response<*>): AppError {
    val body = try {
        response.errorBody()?.string()
    } catch (e: Exception) {
        null
    }
    return HttpErrorMapper.map(response.code(), body)
}

private inline fun <T> guarded(block: () -> Outcome<T>): Outcome<T> =
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Outcome.Failure(ThrowableMapper.map(e))
    }

suspend fun <T : Any> safeApiCall(call: suspend () -> Response<T>): Outcome<T> = guarded {
    val response = call()
    if (response.isSuccessful) {
        val body = response.body()
        if (body != null) {
            Outcome.Success(body)
        } else {
            Outcome.Failure(AppError.Parsing("порожня відповідь сервера"))
        }
    } else {
        Outcome.Failure(failureOf(response))
    }
}

suspend fun safeUnitCall(call: suspend () -> Response<*>): Outcome<Unit> = guarded {
    val response = call()
    if (response.isSuccessful) Outcome.Success(Unit) else Outcome.Failure(failureOf(response))
}
