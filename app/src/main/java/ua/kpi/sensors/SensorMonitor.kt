package ua.kpi.sensors

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.practical_example_9.domain.Outcome
import ua.kpi.practical_example_9.domain.brief
import ua.kpi.sensors.model.SensorChannel
import ua.kpi.sensors.model.SensorChannels
import ua.kpi.sensors.model.ThresholdStatus
import ua.kpi.sensors.processing.LightModeAdvisor
import ua.kpi.sensors.processing.SensorAlert
import ua.kpi.sensors.processing.SensorBoard
import ua.kpi.sensors.source.SensorHub
import ua.kpi.sensors.source.SensorSource
import ua.kpi.sensors.source.SensorSourceFactory
import ua.kpi.stations.data.StationRepository
import kotlinx.coroutines.flow.collect

data class MonitorEvent(
    val timestamp: Long,
    val text: String,
    val level: ThresholdStatus = ThresholdStatus.NORMAL
)

data class MonitorState(
    val running: Boolean = false,
    val useSimulation: Boolean = false,
    val intervalMs: Long = SensorMonitor.DEFAULT_INTERVAL_MS,
    val board: SensorBoard = SensorBoard(),
    val unavailable: List<String> = emptyList(),
    val errors: List<String> = emptyList(),
    val stationId: Long? = null,
    val autoControl: Boolean = false,
    val advisedMode: LightingMode? = null,
    val events: List<MonitorEvent> = emptyList()
)

class SensorMonitor(
    private val scope: CoroutineScope,
    private val repository: StationRepository,
    private val factory: SensorSourceFactory,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val advisor: LightModeAdvisor = LightModeAdvisor(),
    private val onAlert: (SensorAlert, SensorChannel) -> Unit = { _, _ -> }
) {
    private val mutable = MutableStateFlow(MonitorState())
    val state: StateFlow<MonitorState> = mutable.asStateFlow()

    private var job: Job? = null
    private var requestedMode: LightingMode? = null
    private var requestedStationId: Long? = null
    private var controlJob: Job? = null
    private var controlRequestId = 0L
    private var retryNotBefore = 0L
    private var resumeAfterPause = false

    val isRunning: Boolean
        get() = job?.isActive == true

    fun start(resetBoard: Boolean = true) {
        if (isRunning) return
        val current = mutable.value
        val seed = if (resetBoard) null else current.board
        val hub = try {
            SensorHub(
                sources = buildSources(current),
                onSourceError = { source, error ->
                    mutable.update { it.copy(errors = (it.errors + "${source.title}: ${error.message.orEmpty()}").takeLast(MAX_ERRORS)) }
                }
            )
        } catch (error: Exception) {
            mutable.update {
                it.copy(
                    running = false,
                    errors = (it.errors + "Не вдалося ініціалізувати датчики: ${error.message ?: error.javaClass.simpleName}").takeLast(MAX_ERRORS)
                )
            }
            return
        }
        mutable.update {
            it.copy(
                running = true,
                board = if (resetBoard) SensorBoard.of(hub.channels) else it.board,
                unavailable = hub.unavailableSources.map { source -> source.title },
                errors = emptyList()
            )
        }
        job = scope.launch {
            val self = coroutineContext[Job]
            try {
                hub.boards(current.intervalMs, seed)
                    .onEach { board -> process(board, hub.channels) }
                    .collect { board -> mutable.update { it.copy(board = board) } }
            } finally {
                if (job == null || job === self) mutable.update { it.copy(running = false) }
            }
        }
    }

    fun stop() {
        resumeAfterPause = false
        cancelControlRequest()
        job?.cancel()
        job = null
        mutable.update { it.copy(running = false) }
    }

    fun setSimulation(enabled: Boolean) {
        if (mutable.value.useSimulation == enabled) return
        mutable.update { it.copy(useSimulation = enabled) }
        restartIfRunning()
    }

    fun setInterval(intervalMs: Long) {
        val value = intervalMs.coerceIn(MIN_INTERVAL_MS, MAX_INTERVAL_MS)
        if (mutable.value.intervalMs == value) return
        mutable.update { it.copy(intervalMs = value) }
        restartIfRunning()
    }

    fun selectStation(stationId: Long?) {
        if (mutable.value.stationId == stationId) return
        cancelControlRequest()
        retryNotBefore = 0L
        mutable.update { it.copy(stationId = stationId, autoControl = if (stationId == null) false else it.autoControl) }
        restartIfRunning()
    }

    fun setAutoControl(enabled: Boolean) {
        if (enabled && mutable.value.stationId == null) return
        if (mutable.value.autoControl == enabled) return
        cancelControlRequest()
        retryNotBefore = 0L
        advisor.reset()
        mutable.update { it.copy(autoControl = enabled) }
    }

    fun clearEvents() {
        mutable.update { it.copy(events = emptyList()) }
    }

    fun onBackground() {
        if (!isRunning) return
        stop()
        resumeAfterPause = true
    }

    fun onForeground() {
        if (!resumeAfterPause) return
        resumeAfterPause = false
        start(resetBoard = false)
    }

    private fun restartIfRunning() {
        if (!isRunning) return
        stop()
        start()
    }

    private fun buildSources(current: MonitorState): List<SensorSource> {
        val phone = if (current.useSimulation) factory.simulatedPhone() else factory.phone()
        val station = current.stationId
            ?.let { id -> repository.stations.value.firstOrNull { it.id == id } }
            ?.let { factory.station(it, current.intervalMs) }
        return phone + listOfNotNull(station)
    }

    private fun process(board: SensorBoard, channels: List<SensorChannel>) {
        for (alert in board.lastAlerts) {
            val channel = channels.firstOrNull { it.id == alert.channelId } ?: continue
            log(
                "${alert.status.title}: ${alert.title} (${channel.format(alert.value)})",
                alert.status
            )
            onAlert(alert, channel)
        }
        val lux = board.value(SensorChannels.PHONE_LIGHT.id) ?: return
        val advised = advisor.advise(lux)
        mutable.update { it.copy(advisedMode = advised) }
        applyAutoControl(advised, lux)
    }

    private fun applyAutoControl(advised: LightingMode, lux: Double) {
        val current = mutable.value
        val stationId = current.stationId ?: return
        if (!current.autoControl) return
        val station = repository.stations.value.firstOrNull { it.id == stationId } ?: run {
            cancelControlRequest()
            return
        }
        if (controlJob?.isActive == true) {
            if (requestedStationId == stationId && requestedMode == advised) return
            cancelControlRequest()
        }
        if (station.mode == advised) {
            retryNotBefore = 0L
            return
        }
        if (clock() < retryNotBefore) return

        val requestId = nextControlRequestId()
        controlRequestId = requestId
        requestedMode = advised
        requestedStationId = stationId
        controlJob = scope.launch {
            try {
                if (!controlIsCurrent(requestId, stationId)) return@launch
                when (val result = repository.setMode(stationId, advised)) {
                    is Outcome.Success -> {
                        if (controlIsCurrent(requestId, stationId)) {
                            retryNotBefore = 0L
                            log("Станцію ${result.value.code} переведено в режим «${advised.title}» (${lux.toInt()} лк)")
                        }
                    }
                    is Outcome.Failure -> {
                        if (controlIsCurrent(requestId, stationId)) {
                            retryNotBefore = clock() + RETRY_DELAY_MS
                            log(
                                "Не вдалося змінити режим станції: ${result.error.brief()}",
                                ThresholdStatus.WARNING
                            )
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (controlIsCurrent(requestId, stationId)) {
                    retryNotBefore = clock() + RETRY_DELAY_MS
                    log(
                        "Не вдалося змінити режим станції: ${error.message ?: error.javaClass.simpleName}",
                        ThresholdStatus.WARNING
                    )
                }
            } finally {
                if (requestId == controlRequestId) {
                    controlJob = null
                    requestedMode = null
                    requestedStationId = null
                }
            }
        }
    }

    private fun controlIsCurrent(requestId: Long, stationId: Long): Boolean =
        requestId == controlRequestId &&
            mutable.value.autoControl &&
            mutable.value.stationId == stationId

    private fun cancelControlRequest() {
        controlRequestId = nextControlRequestId()
        controlJob?.cancel()
        controlJob = null
        requestedMode = null
        requestedStationId = null
    }

    private fun nextControlRequestId(): Long =
        if (controlRequestId == Long.MAX_VALUE) 1L else controlRequestId + 1L

    private fun log(text: String, level: ThresholdStatus = ThresholdStatus.NORMAL) {
        mutable.update { it.copy(events = (listOf(MonitorEvent(clock(), text, level)) + it.events).take(MAX_EVENTS)) }
    }

    companion object {
        const val DEFAULT_INTERVAL_MS = 1_000L
        const val MIN_INTERVAL_MS = 100L
        const val MAX_INTERVAL_MS = 5_000L
        const val RETRY_DELAY_MS = 5_000L
        private const val MAX_EVENTS = 40
        private const val MAX_ERRORS = 5
    }
}
