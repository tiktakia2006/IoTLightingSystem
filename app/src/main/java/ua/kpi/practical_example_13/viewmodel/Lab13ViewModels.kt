package ua.kpi.practical_example_13.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.kpi.practical_example_12.error.RetryPolicy
import ua.kpi.practical_example_13.loading.LoadReport
import ua.kpi.practical_example_13.loading.LoadStrategy
import ua.kpi.practical_example_13.loading.StationLoader
import ua.kpi.practical_example_13.loading.StationReadingApi
import ua.kpi.practical_example_13.telemetry.LabOperator
import ua.kpi.practical_example_13.telemetry.LabResult
import ua.kpi.practical_example_13.telemetry.NetworkSnapshot
import ua.kpi.practical_example_13.telemetry.StreamRetry
import ua.kpi.practical_example_13.telemetry.StreamStats
import ua.kpi.practical_example_13.telemetry.TelemetryAlert
import ua.kpi.practical_example_13.telemetry.TelemetryEnvironment
import ua.kpi.practical_example_13.telemetry.TelemetrySample
import ua.kpi.practical_example_13.telemetry.TelemetrySource
import ua.kpi.practical_example_13.telemetry.accept
import ua.kpi.practical_example_13.telemetry.aggregate
import ua.kpi.practical_example_13.telemetry.retryWithBackoff
import ua.kpi.practical_example_13.telemetry.runOperatorLab
import ua.kpi.stations.data.StationRepository
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.model.StationStatus
import kotlinx.coroutines.flow.collect

data class SingleStreamState(
    val station: LightingStation? = null,
    val running: Boolean = false,
    val samples: List<TelemetrySample> = emptyList(),
    val received: Int = 0,
    val error: String? = null
)

class SingleStreamViewModel(
    private val repository: StationRepository,
    private val source: TelemetrySource
) : ViewModel() {

    val choices: List<LightingStation> = pickChoices(repository.stations.value)

    private val mutableState = MutableStateFlow(SingleStreamState(station = choices.firstOrNull()))
    val state: StateFlow<SingleStreamState> = mutableState.asStateFlow()

    private var job: Job? = null

    fun select(station: LightingStation) {
        stop()
        mutableState.value = SingleStreamState(station = station)
    }

    fun start() {
        val station = mutableState.value.station ?: return
        if (job?.isActive == true) return
        mutableState.update { it.copy(running = true, error = null) }
        job = source.stream(station)
            .onEach { sample ->
                mutableState.update {
                    it.copy(samples = (it.samples + sample).takeLast(MAX_SAMPLES), received = it.received + 1)
                }
            }
            .catch { error ->
                mutableState.update { it.copy(error = error.message ?: "Помилка потоку") }
            }
            .onCompletion { mutableState.update { it.copy(running = false) } }
            .launchIn(viewModelScope)
    }

    fun stop() {
        job?.cancel()
        job = null
        mutableState.update { it.copy(running = false) }
    }

    private companion object {
        const val MAX_SAMPLES = 30

        fun pickChoices(stations: List<LightingStation>): List<LightingStation> {
            val online = stations.filter { it.status == StationStatus.ONLINE }.take(3)
            val maintenance = stations.firstOrNull { it.status == StationStatus.MAINTENANCE }
            val offline = stations.firstOrNull { it.status == StationStatus.OFFLINE }
            return online + listOfNotNull(maintenance, offline)
        }
    }
}

data class CoroutineLabState(
    val operator: LabOperator = LabOperator.NONE,
    val operatorRunning: Boolean = false,
    val operatorResult: LabResult? = null,
    val includeBroken: Boolean = false,
    val loadingStrategy: LoadStrategy? = null,
    val reports: Map<LoadStrategy, LoadReport> = emptyMap(),
    val cancelRunning: Boolean = false,
    val cancelLog: List<String> = emptyList()
)

class CoroutineLabViewModel(
    private val repository: StationRepository,
    private val clock: () -> Long = { System.nanoTime() / 1_000_000L }
) : ViewModel() {

    private val mutableState = MutableStateFlow(CoroutineLabState())
    val state: StateFlow<CoroutineLabState> = mutableState.asStateFlow()

    private var operatorJob: Job? = null
    private var loadJob: Job? = null
    private var cancelJob: Job? = null

    fun selectOperator(operator: LabOperator) {
        mutableState.update { it.copy(operator = operator, operatorResult = null) }
    }

    fun runOperator() {
        if (operatorJob?.isActive == true) return
        val operator = mutableState.value.operator
        mutableState.update { it.copy(operatorRunning = true, operatorResult = null) }
        operatorJob = viewModelScope.launch {
            try {
                val result = runOperatorLab(operator, clock)
                mutableState.update { it.copy(operatorResult = result) }
            } finally {
                mutableState.update { it.copy(operatorRunning = false) }
            }
        }
    }

    fun stopOperator() {
        operatorJob?.cancel()
    }

    fun setIncludeBroken(value: Boolean) {
        mutableState.update { it.copy(includeBroken = value, reports = emptyMap()) }
    }

    fun runLoad(strategy: LoadStrategy) {
        if (loadJob?.isActive == true) return
        val stations = repository.stations.value.filter { it.status == StationStatus.ONLINE }.take(LOAD_COUNT)
        val failing = if (mutableState.value.includeBroken && stations.isNotEmpty()) {
            setOf(stations.first().id)
        } else {
            emptySet()
        }
        val api = StationReadingApi(latencyMs = 300, failing = failing, clock = clock)
        val loader = StationLoader(read = { station -> api.read(station) }, now = clock)
        mutableState.update { it.copy(loadingStrategy = strategy) }
        loadJob = viewModelScope.launch {
            try {
                val report = loader.load(stations, strategy)
                mutableState.update { it.copy(reports = it.reports + (strategy to report)) }
            } finally {
                mutableState.update { it.copy(loadingStrategy = null) }
            }
        }
    }

    fun runCancellationDemo() {
        if (cancelJob?.isActive == true) return
        mutableState.update { it.copy(cancelRunning = true, cancelLog = emptyList()) }
        cancelJob = viewModelScope.launch {
            appendLog("Старт довгої операції")
            try {
                repeat(CANCEL_STEPS) { step ->
                    delay(300)
                    appendLog("Крок ${step + 1} з $CANCEL_STEPS")
                }
                appendLog("Операцію завершено")
            } catch (e: CancellationException) {
                appendLog("Корутину скасовано: виконання зупинено")
                throw e
            } finally {
                withContext(NonCancellable) {
                    delay(100)
                    appendLog("finally: ресурси звільнено")
                    mutableState.update { it.copy(cancelRunning = false) }
                }
            }
        }
    }

    fun cancelDemo() {
        if (cancelJob?.isActive == true) {
            appendLog("Запит на скасування")
            cancelJob?.cancel()
        }
    }

    private fun appendLog(text: String) {
        mutableState.update { it.copy(cancelLog = it.cancelLog + text) }
    }

    private companion object {
        const val LOAD_COUNT = 9
        const val CANCEL_STEPS = 8
    }
}

data class TelemetryCenterState(
    val running: Boolean = false,
    val intervalMs: Long = 500,
    val failureInjected: Boolean = false,
    val streams: Int = 0,
    val snapshot: NetworkSnapshot = NetworkSnapshot(),
    val history: List<Double> = emptyList(),
    val stats: StreamStats = StreamStats(),
    val retry: StreamRetry? = null
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class TelemetryCenterViewModel(
    private val repository: StationRepository,
    private val environment: TelemetryEnvironment,
    private val retryPolicy: RetryPolicy = RetryPolicy(maxAttempts = Int.MAX_VALUE),
    private val uiSampleMs: Long = 250
) : ViewModel() {

    private val mutableState = MutableStateFlow(TelemetryCenterState(intervalMs = environment.intervalMs))
    val state: StateFlow<TelemetryCenterState> = mutableState.asStateFlow()

    private val mutableAlerts = MutableStateFlow<List<TelemetryAlert>>(emptyList())
    val alerts: StateFlow<List<TelemetryAlert>> = mutableAlerts.asStateFlow()

    val stations: StateFlow<List<LightingStation>> = repository.stations

    private var job: Job? = null

    fun start() {
        if (job?.isActive == true) return
        val active = repository.stations.value.filter {
            it.status == StationStatus.ONLINE || it.status == StationStatus.MAINTENANCE
        }
        mutableState.update {
            it.copy(running = true, streams = active.size, history = emptyList(), stats = StreamStats(), retry = null)
        }
        job = viewModelScope.launch {
            val streams = active.map { station ->
                station to environment.source.stream(station).retryWithBackoff(retryPolicy) { retry ->
                    mutableState.update { it.copy(retry = retry) }
                }
            }
            aggregate(streams)
                .onEach { snapshot ->
                    if (snapshot.newAlerts.isNotEmpty()) {
                        mutableAlerts.update { (snapshot.newAlerts + it).take(MAX_ALERTS) }
                    }
                }
                .sample(uiSampleMs)
                .collect { snapshot ->
                    mutableState.update { current ->
                        current.copy(
                            snapshot = snapshot,
                            history = (current.history + snapshot.totalPowerKw).takeLast(MAX_HISTORY),
                            stats = current.stats.accept(snapshot.totalPowerKw),
                            retry = null
                        )
                    }
                }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        mutableState.update { it.copy(running = false) }
    }

    fun setInterval(valueMs: Long) {
        environment.intervalMs = valueMs
        mutableState.update { it.copy(intervalMs = environment.intervalMs) }
    }

    fun setFailure(enabled: Boolean) {
        environment.failure.set(enabled)
        mutableState.update { it.copy(failureInjected = enabled) }
    }

    fun clearAlerts() {
        mutableAlerts.value = emptyList()
    }

    private companion object {
        const val MAX_ALERTS = 40
        const val MAX_HISTORY = 60
    }
}
