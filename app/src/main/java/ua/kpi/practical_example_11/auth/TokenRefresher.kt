package ua.kpi.practical_example_11.auth

import retrofit2.Response
import ua.kpi.practical_example_10.network.HttpErrorMapper
import ua.kpi.practical_example_10.network.ThrowableMapper
import ua.kpi.practical_example_11.auth.dto.TokenResponseDto
import ua.kpi.practical_example_11.auth.dto.toTokenPair
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.OperationLog
import ua.kpi.practical_example_9.domain.Outcome

interface TokenRefresher {
    fun refresh(failedAccessToken: String?): Outcome<Unit>
}

class AuthApiTokenRefresher(
    private val session: SessionManager,
    private val callRefresh: (String) -> Response<TokenResponseDto>,
    private val log: OperationLog? = null
) : TokenRefresher {

    private val lock = Any()

    override fun refresh(failedAccessToken: String?): Outcome<Unit> = synchronized(lock) {
        val current = session.accessToken()
        if (failedAccessToken != null && current != null && current != failedAccessToken) {
            return@synchronized Outcome.Success(Unit)
        }
        val refreshToken = session.refreshToken()
            ?: return@synchronized Outcome.Failure(AppError.Unauthorized)
        try {
            val response = callRefresh(refreshToken)
            if (response.isSuccessful) {
                val pair = response.body()?.toTokenPair()
                if (pair != null && session.setTokens(pair)) {
                    log?.add("AUTH", "токени оновлено")
                    Outcome.Success(Unit)
                } else {
                    session.signOut()
                    Outcome.Failure(AppError.Parsing("некоректна відповідь сервера авторизації"))
                }
            } else if (response.code() == 401 || response.code() == 403) {
                session.signOut()
                log?.add("AUTH", "сесію завершено: токен оновлення недійсний")
                Outcome.Failure(AppError.Unauthorized)
            } else {
                Outcome.Failure(HttpErrorMapper.map(response.code(), null))
            }
        } catch (e: Exception) {
            Outcome.Failure(ThrowableMapper.map(e))
        }
    }
}
