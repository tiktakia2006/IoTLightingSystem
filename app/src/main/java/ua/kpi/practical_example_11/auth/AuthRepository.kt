package ua.kpi.practical_example_11.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import ua.kpi.practical_example_10.network.safeApiCall
import ua.kpi.practical_example_10.network.safeUnitCall
import ua.kpi.practical_example_11.auth.dto.LoginRequestDto
import ua.kpi.practical_example_11.auth.dto.RefreshRequestDto
import ua.kpi.practical_example_11.auth.dto.toTokenPair
import ua.kpi.practical_example_11.auth.dto.toUserInfo
import ua.kpi.practical_example_4.forms.AuthValidator
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.OperationLog
import ua.kpi.practical_example_9.domain.Outcome
import ua.kpi.practical_example_9.domain.flatMap

class AuthRepository(
    private val api: AuthApi,
    private val session: SessionManager,
    private val refresher: TokenRefresher,
    private val log: OperationLog? = null
) {
    val sessionState: StateFlow<SessionState> = session.sessionState

    suspend fun login(username: String, password: String): Outcome<UserInfo> {
        if (!AuthValidator.validateLogin(username, password).isSuccess) {
            return Outcome.Failure(AppError.Validation("Введіть логін і пароль"))
        }
        return when (val result = safeApiCall { api.login(LoginRequestDto(username.trim(), password)) }) {
            is Outcome.Success -> {
                val pair = result.value.toTokenPair()
                val user = if (pair != null && session.setTokens(pair)) session.currentUser() else null
                if (user == null) {
                    Outcome.Failure(AppError.Parsing("сервер не повернув токени"))
                } else {
                    log?.add("AUTH", "вхід: ${user.username} (${user.role.name})")
                    Outcome.Success(user)
                }
            }
            is Outcome.Failure ->
                if (result.error == AppError.Unauthorized) {
                    Outcome.Failure(AppError.Validation("Невірний логін або пароль"))
                } else {
                    result
                }
        }
    }

    suspend fun logout() {
        val token = session.refreshToken()
        if (token != null) safeUnitCall { api.logout(RefreshRequestDto(token)) }
        session.signOut()
        log?.add("AUTH", "вихід із системи")
    }

    suspend fun me(): Outcome<UserInfo> =
        safeApiCall { api.me() }.flatMap { dto ->
            val user = dto.toUserInfo()
            if (user != null) Outcome.Success(user) else Outcome.Failure(AppError.Parsing("некоректний профіль"))
        }

    suspend fun refreshNow(): Outcome<Unit> = withContext(Dispatchers.IO) { refresher.refresh(null) }
}
