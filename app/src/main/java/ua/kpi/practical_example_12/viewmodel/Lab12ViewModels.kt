package ua.kpi.practical_example_12.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ua.kpi.practical_example_10.network.LightingApi
import ua.kpi.practical_example_10.network.fake.FakeLightingServer
import ua.kpi.practical_example_10.network.fake.NetworkMode
import ua.kpi.practical_example_10.network.log.CallLog
import ua.kpi.practical_example_10.network.safeApiCall
import ua.kpi.practical_example_10.network.toLamps
import ua.kpi.practical_example_12.error.ErrorLabApis
import ua.kpi.practical_example_12.error.ErrorScenario
import ua.kpi.practical_example_12.error.RetryPolicy
import ua.kpi.practical_example_12.error.withRetry
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.Outcome
import ua.kpi.practical_example_9.domain.brief
import ua.kpi.practical_example_9.domain.flatMap
import ua.kpi.practical_example_9.domain.map

data class ScenarioResult(
    val scenario: ErrorScenario,
    val error: AppError?,
    val code: Int?,
    val millis: Long
)

data class ErrorLabState(
    val runningId: String? = null,
    val result: ScenarioResult? = null
)

class ErrorLabViewModel(
    private val server: FakeLightingServer,
    private val apis: ErrorLabApis,
    val callLog: CallLog
) : ViewModel() {

    private val stateFlow = MutableStateFlow(ErrorLabState())
    val state: StateFlow<ErrorLabState> = stateFlow.asStateFlow()

    fun run(scenario: ErrorScenario) {
        if (stateFlow.value.runningId != null) return
        viewModelScope.launch {
            stateFlow.value = ErrorLabState(runningId = scenario.id, result = stateFlow.value.result)
            server.setMode(scenario.mode ?: NetworkMode.NORMAL)
            val startedAt = System.nanoTime()
            try {
                val outcome = scenario.run(apis)
                val millis = (System.nanoTime() - startedAt) / 1_000_000
                val code = callLog.records.value.firstOrNull()?.code
                stateFlow.value = ErrorLabState(
                    result = ScenarioResult(scenario, (outcome as? Outcome.Failure)?.error, code, millis)
                )
            } finally {
                server.setMode(NetworkMode.NORMAL)
                if (stateFlow.value.runningId != null) {
                    stateFlow.value = stateFlow.value.copy(runningId = null)
                }
            }
        }
    }
}

data class RetryDemoState(
    val running: Boolean = false,
    val useRetry: Boolean = false,
    val lines: List<String> = emptyList(),
    val finalError: AppError? = null,
    val finalText: String? = null
)

class RetryDemoViewModel(
    private val server: FakeLightingServer,
    private val api: LightingApi
) : ViewModel() {

    private val stateFlow = MutableStateFlow(RetryDemoState())
    val state: StateFlow<RetryDemoState> = stateFlow.asStateFlow()

    private var job: Job? = null

    fun run(mode: NetworkMode, useRetry: Boolean) {
        job?.cancel()
        job = viewModelScope.launch {
            stateFlow.value = RetryDemoState(running = true, useRetry = useRetry)
            server.setMode(mode)
            val policy = if (useRetry) RetryPolicy(maxAttempts = 3, initialDelayMs = 700) else RetryPolicy(maxAttempts = 1)
            var attempt = 0
            try {
                val result = withRetry(
                    policy = policy,
                    onRetry = { event ->
                        addLine("Спроба ${event.attempt - 1} не вдалася: ${event.error.brief()}. Чекаємо ${event.waitMs} мс")
                    }
                ) {
                    attempt++
                    addLine("Спроба $attempt з ${policy.maxAttempts}: GET /lamps")
                    safeApiCall { api.getLamps(null) }.flatMap { it.toLamps() }.map { it.size }
                }
                stateFlow.value = when (result) {
                    is Outcome.Success -> stateFlow.value.copy(
                        running = false,
                        finalText = "Успіх з ${attempt}-ї спроби: отримано світильників ${result.value}"
                    )
                    is Outcome.Failure -> stateFlow.value.copy(running = false, finalError = result.error)
                }
            } finally {
                server.setMode(NetworkMode.NORMAL)
                if (stateFlow.value.running) stateFlow.value = stateFlow.value.copy(running = false)
            }
        }
    }

    fun cancel() {
        job?.cancel()
        addLine("Скасовано користувачем")
    }

    private fun addLine(text: String) {
        stateFlow.value = stateFlow.value.copy(lines = stateFlow.value.lines + text)
    }
}

class ErrorLabViewModelFactory(private val builder: () -> ErrorLabViewModel) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = builder() as T
}

class RetryDemoViewModelFactory(private val builder: () -> RetryDemoViewModel) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = builder() as T
}
