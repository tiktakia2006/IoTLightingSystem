package ua.kpi.practical_example_11.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ua.kpi.practical_example_10.network.log.CallLog
import ua.kpi.practical_example_10.network.LightingApi
import ua.kpi.practical_example_10.network.safeApiCall
import ua.kpi.practical_example_10.network.safeUnitCall
import ua.kpi.practical_example_10.network.toLamps
import ua.kpi.practical_example_11.auth.AuthRepository
import ua.kpi.practical_example_11.auth.JwtCodec
import ua.kpi.practical_example_11.auth.ProbeApi
import ua.kpi.practical_example_11.auth.SessionManager
import ua.kpi.practical_example_11.auth.SessionState
import ua.kpi.practical_example_11.auth.fake.FakeAuthService
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.OperationLog
import ua.kpi.practical_example_9.domain.Outcome
import ua.kpi.practical_example_9.domain.brief
import ua.kpi.practical_example_9.domain.flatMap
import ua.kpi.practical_example_9.domain.map
import kotlinx.coroutines.flow.collect

data class LoginUiState(
    val loading: Boolean = false,
    val error: String? = null
)

fun AppError.sentence(): String = brief().replaceFirstChar { it.uppercase() }

class AuthViewModel(
    private val repository: AuthRepository,
    private val session: SessionManager,
    private val auth: FakeAuthService?,
    val log: OperationLog
) : ViewModel() {

    val sessionState: StateFlow<SessionState> = repository.sessionState

    private val loginFlow = MutableStateFlow(LoginUiState())
    val loginState: StateFlow<LoginUiState> = loginFlow.asStateFlow()

    private val messageFlow = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = messageFlow.asStateFlow()

    private val noticeFlow = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = noticeFlow.asStateFlow()

    val timeShift: StateFlow<Long> = auth?.timeShiftSec ?: MutableStateFlow(0L)

    private var explicitLogout = false

    init {
        viewModelScope.launch {
            var wasSignedIn = sessionState.value is SessionState.SignedIn
            sessionState.collect { state ->
                if (state is SessionState.SignedIn) {
                    wasSignedIn = true
                    noticeFlow.value = null
                } else {
                    if (wasSignedIn && !explicitLogout) noticeFlow.value = "Сесію завершено. Увійдіть знову."
                    wasSignedIn = false
                    explicitLogout = false
                }
            }
        }
    }

    fun login(username: String, password: String) {
        viewModelScope.launch {
            loginFlow.value = LoginUiState(loading = true)
            loginFlow.value = when (val result = repository.login(username, password)) {
                is Outcome.Success -> LoginUiState()
                is Outcome.Failure -> LoginUiState(error = result.error.sentence())
            }
        }
    }

    fun logout() {
        explicitLogout = true
        viewModelScope.launch {
            repository.logout()
            messageFlow.value = null
        }
    }

    fun refreshNow() {
        viewModelScope.launch {
            messageFlow.value = when (val result = repository.refreshNow()) {
                is Outcome.Success -> "Токени оновлено"
                is Outcome.Failure -> "Не вдалося оновити токен: ${result.error.brief()}"
            }
        }
    }

    fun advanceTime(seconds: Long) {
        auth?.advanceTime(seconds)
    }

    fun resetTime() {
        auth?.resetTime()
    }

    fun secondsLeft(): Long? = session.secondsLeft()

    fun accessToken(): String? = session.accessToken()

    fun prettyPayload(): String? = session.accessToken()?.let { JwtCodec.prettyPayload(it) }

    fun messageShown() {
        messageFlow.value = null
    }
}

data class ProbeResult(
    val id: Long,
    val title: String,
    val code: Int?,
    val summary: String,
    val success: Boolean
)

class ProbeViewModel(
    private val lightingApi: LightingApi,
    private val probeApi: ProbeApi,
    private val session: SessionManager,
    private val auth: FakeAuthService?,
    val callLog: CallLog
) : ViewModel() {

    private val historyFlow = MutableStateFlow<List<ProbeResult>>(emptyList())
    val history: StateFlow<List<ProbeResult>> = historyFlow.asStateFlow()

    private val runningFlow = MutableStateFlow(false)
    val running: StateFlow<Boolean> = runningFlow.asStateFlow()

    private var counter = 0L

    fun withToken() {
        probe("GET /lamps · із токеном") {
            safeApiCall { lightingApi.getLamps(null) }
                .flatMap { it.toLamps() }
                .map { "отримано світильників: ${it.size}" }
        }
    }

    fun withoutToken() {
        probe("GET /lamps · без токена") {
            safeApiCall { probeApi.lampsWithoutToken() }.map { "сервер віддав дані без перевірки" }
        }
    }

    fun forgedToken() {
        probe("GET /lamps · підроблений токен") {
            val forged = forge(session.accessToken())
            safeApiCall { probeApi.lampsWithToken("Bearer $forged") }.map { "сервер прийняв підробку" }
        }
    }

    fun adminOnly() {
        probe("DELETE /lamps/999 · потрібні права admin") {
            when (val result = safeUnitCall { probeApi.deleteLamp(MISSING_LAMP_ID) }) {
                is Outcome.Failure ->
                    if (result.error is AppError.NotFound) {
                        Outcome.Success("доступ дозволено, світильника №$MISSING_LAMP_ID немає")
                    } else {
                        result
                    }
                is Outcome.Success -> Outcome.Success("видалено")
            }
        }
    }

    fun expiredToken() {
        probe("GET /lamps · термін токена минув") {
            auth?.advanceTime(EXPIRY_JUMP_SEC)
            safeApiCall { lightingApi.getLamps(null) }
                .flatMap { it.toLamps() }
                .map { "токен оновлено автоматично, світильників: ${it.size}" }
        }
    }

    fun resetServerTime() {
        auth?.resetTime()
    }

    private fun probe(title: String, action: suspend () -> Outcome<String>) {
        viewModelScope.launch {
            runningFlow.value = true
            val outcome = action()
            val code = callLog.records.value.firstOrNull()?.code
            val result = when (outcome) {
                is Outcome.Success -> ProbeResult(++counter, title, code, outcome.value, true)
                is Outcome.Failure -> ProbeResult(++counter, title, code, outcome.error.sentence(), false)
            }
            historyFlow.value = (listOf(result) + historyFlow.value).take(6)
            runningFlow.value = false
        }
    }

    private fun forge(token: String?): String =
        if (token == null || token.length < 8) "a.b.c" else token.dropLast(3) + "xyz"

    private companion object {
        const val MISSING_LAMP_ID = 999L
        const val EXPIRY_JUMP_SEC = 600L
    }
}

class AuthViewModelFactory(private val builder: () -> AuthViewModel) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = builder() as T
}

class ProbeViewModelFactory(private val builder: () -> ProbeViewModel) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = builder() as T
}
