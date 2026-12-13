package ua.kpi.practical_example_18.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ua.kpi.notifications.StationStatusWatcher
import ua.kpi.notifications.model.AlertSpecs
import ua.kpi.notifications.model.DispatchResult
import ua.kpi.notifications.model.LogItem
import ua.kpi.notifications.model.MuteList
import ua.kpi.notifications.model.NotificationActionType
import ua.kpi.notifications.model.NotificationChannelId
import ua.kpi.notifications.model.NotificationConstants
import ua.kpi.notifications.model.NotificationDispatcher
import ua.kpi.notifications.model.NotificationLog
import ua.kpi.notifications.model.NotificationPoster
import ua.kpi.notifications.model.NotificationSpec
import ua.kpi.notifications.model.ReminderScheduler
import ua.kpi.notifications.push.ParsedPush
import ua.kpi.notifications.push.PushGateway
import ua.kpi.notifications.push.PushParser
import ua.kpi.notifications.push.PushRouter
import ua.kpi.notifications.push.PushSubscriptions
import ua.kpi.notifications.push.PushTokenStore
import ua.kpi.notifications.push.PushTopic
import ua.kpi.notifications.push.RouteDecision
import ua.kpi.practical_example_9.domain.Outcome
import ua.kpi.sensors.MonitorState
import ua.kpi.sensors.SensorMonitor
import ua.kpi.sensors.source.SensorSourceFactory
import ua.kpi.stations.data.StationRepository
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.model.StationStatus

enum class FeedOutcome(val title: String) {
    POSTED("Сповіщення показано"),
    IN_APP("Лише в застосунку"),
    FILTERED("Відфільтровано: немає підписки"),
    INVALID("Відхилено: некоректне повідомлення"),
    SUPPRESSED("Не показано")
}

data class FeedItem(
    val id: Long,
    val timestamp: Long,
    val title: String,
    val detail: String,
    val outcome: FeedOutcome
)

data class CustomNotification(
    val channel: NotificationChannelId,
    val title: String,
    val text: String,
    val expanded: Boolean,
    val withActions: Boolean,
    val grouped: Boolean
)

data class NotificationCenterState(
    val lastResult: DispatchResult? = null,
    val token: String = "",
    val topics: Set<PushTopic> = emptySet(),
    val feedRunning: Boolean = false,
    val feedIntervalMs: Long = DEFAULT_FEED_MS,
    val showSystemWhenOpen: Boolean = true,
    val feed: List<FeedItem> = emptyList(),
    val log: List<LogItem> = emptyList(),
    val mutes: Map<String, Long> = emptyMap(),
    val pendingReminders: Int = 0,
    val watchRunning: Boolean = false,
    val faultStationId: Long? = null,
    val bridge: MonitorState = MonitorState(useSimulation = true)
) {
    companion object {
        const val DEFAULT_FEED_MS = 6_000L
    }
}

class NotificationCenterViewModel(
    private val repository: StationRepository,
    private val dispatcher: NotificationDispatcher,
    private val poster: NotificationPoster,
    private val log: NotificationLog,
    private val mutes: MuteList,
    private val reminders: ReminderScheduler,
    pendingReminders: Flow<Int>,
    private val subscriptions: PushSubscriptions,
    private val tokens: PushTokenStore,
    private val gateway: PushGateway,
    sensorFactory: SensorSourceFactory,
    private val parser: PushParser = PushParser(),
    private val clock: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    private data class Local(
        val lastResult: DispatchResult? = null,
        val token: String = "",
        val feedRunning: Boolean = false,
        val feedIntervalMs: Long = NotificationCenterState.DEFAULT_FEED_MS,
        val showSystemWhenOpen: Boolean = true,
        val feed: List<FeedItem> = emptyList(),
        val watchRunning: Boolean = false,
        val faultStationId: Long? = null
    )

    private val local = MutableStateFlow(Local(token = tokens.token()))
    private val bridge = SensorMonitor(
        scope = viewModelScope,
        repository = repository,
        factory = sensorFactory,
        clock = clock,
        onAlert = { alert, channel -> dispatcher.dispatch(AlertSpecs.forSensor(alert, channel)) }
    )
    private val statusWatcher = StationStatusWatcher(
        scope = viewModelScope,
        repository = repository,
        onChange = { change -> dispatcher.dispatch(AlertSpecs.forStatusChange(change), bypassThrottle = true) }
    )
    private var feedJob: Job? = null
    private var counter = 0
    private var feedId = 0L

    init {
        bridge.setSimulation(true)
    }

    val state: StateFlow<NotificationCenterState> = combine(
        combine(local, log.items, mutes.active, subscriptions.topics, pendingReminders) { current, items, muted, topics, pending ->
            NotificationCenterState(
                lastResult = current.lastResult,
                token = current.token,
                topics = topics,
                feedRunning = current.feedRunning,
                feedIntervalMs = current.feedIntervalMs,
                showSystemWhenOpen = current.showSystemWhenOpen,
                feed = current.feed,
                log = items,
                mutes = muted,
                pendingReminders = pending,
                watchRunning = current.watchRunning,
                faultStationId = current.faultStationId
            )
        },
        bridge.state
    ) { base, monitor -> base.copy(bridge = monitor) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotificationCenterState())

    val stations: StateFlow<List<LightingStation>> = repository.stations

    val stationChoices: List<LightingStation>
        get() = repository.stations.value
            .filter { it.status == StationStatus.ONLINE || it.status == StationStatus.MAINTENANCE }
            .take(MAX_CHOICES)

    fun sendSimple() {
        counter++
        val spec = NotificationSpec(
            key = "demo:simple:$counter",
            channel = NotificationChannelId.INFO,
            title = "Тестове сповіщення №$counter",
            text = "Локальне сповіщення із застосунку «Система освітлення з IoT»"
        )
        send(spec)
    }

    fun sendCustom(options: CustomNotification) {
        counter++
        val title = options.title.trim().ifEmpty { "Без заголовка" }
        val text = options.text.trim().ifEmpty { "Без тексту" }
        val spec = NotificationSpec(
            key = "demo:custom:$counter",
            channel = options.channel,
            title = title,
            text = text,
            bigText = if (options.expanded) "$text\n\nЦе розгорнутий варіант сповіщення: у ньому вміщується довший текст, який видно після розсування картки." else null,
            actions = if (options.withActions) {
                listOf(NotificationActionType.ACKNOWLEDGE, NotificationActionType.MUTE, NotificationActionType.SNOOZE)
            } else {
                emptyList()
            },
            group = if (options.grouped) NotificationConstants.GROUP_DEMO else null
        )
        send(spec)
    }

    fun sendGroupDemo() {
        val stations = repository.stations.value.take(GROUP_SIZE)
        var last: DispatchResult? = null
        stations.forEachIndexed { index, station ->
            last = dispatcher.dispatch(
                NotificationSpec(
                    key = "demo:group:${station.id}",
                    channel = NotificationChannelId.INFO,
                    title = "Станція ${station.code}",
                    text = "${station.name}: ${station.status.title}",
                    stationId = station.id,
                    group = NotificationConstants.GROUP_DEMO
                ),
                bypassThrottle = true
            )
            if (index == stations.lastIndex) local.update { it.copy(lastResult = last) }
        }
    }

    fun scheduleReminder(delayMs: Long) {
        reminders.schedule("Нагадування", "Перевірте стан станцій освітлення", delayMs)
    }

    fun cancelReminders() {
        reminders.cancelAll()
    }

    fun cancelAll() {
        poster.cancelAll()
    }

    fun clearLog() {
        log.clear()
    }

    fun unmute(key: String) {
        mutes.unmute(key)
    }

    fun setTopic(topic: PushTopic, subscribed: Boolean) {
        subscriptions.setSubscribed(topic, subscribed)
    }

    fun rotateToken() {
        local.update { it.copy(token = tokens.rotate()) }
    }

    fun setShowSystemWhenOpen(value: Boolean) {
        local.update { it.copy(showSystemWhenOpen = value) }
    }

    fun setFeedInterval(intervalMs: Long) {
        local.update { it.copy(feedIntervalMs = intervalMs) }
        if (feedJob?.isActive == true) {
            stopFeed()
            startFeed()
        }
    }

    fun startFeed() {
        if (feedJob?.isActive == true) return
        local.update { it.copy(feedRunning = true) }
        feedJob = gateway.feed(local.value.feedIntervalMs)
            .onEach { handleRaw(it) }
            .launchIn(viewModelScope)
    }

    fun stopFeed() {
        feedJob?.cancel()
        feedJob = null
        local.update { it.copy(feedRunning = false) }
    }

    fun sendPush(json: String) {
        gateway.send(json)
        if (feedJob?.isActive != true) handleRaw(json)
    }

    fun setBridge(enabled: Boolean) {
        if (enabled) bridge.start() else bridge.stop()
    }

    fun setBridgeSimulation(enabled: Boolean) {
        bridge.setSimulation(enabled)
    }

    fun setBridgeStation(stationId: Long?) {
        bridge.selectStation(stationId)
    }

    fun clearBridgeEvents() {
        bridge.clearEvents()
    }

    fun onForeground() {
        bridge.onForeground()
    }

    fun onBackground() {
        bridge.onBackground()
    }

    fun setStatusWatch(enabled: Boolean) {
        if (enabled) statusWatcher.start() else statusWatcher.stop()
        local.update { it.copy(watchRunning = statusWatcher.isRunning) }
    }

    fun simulateFault() {
        if (local.value.faultStationId != null) return
        val target = repository.stations.value.firstOrNull { it.status == StationStatus.ONLINE } ?: return
        viewModelScope.launch {
            if (repository.setStatus(target.id, StationStatus.FAULT) is Outcome.Success) {
                local.update { it.copy(faultStationId = target.id) }
            }
        }
    }

    fun restoreStation() {
        val id = local.value.faultStationId ?: return
        viewModelScope.launch {
            if (repository.setStatus(id, StationStatus.ONLINE) is Outcome.Success) {
                local.update { it.copy(faultStationId = null) }
            }
        }
    }

    fun handleRaw(raw: String) {
        val now = clock()
        when (val parsed = parser.parse(raw)) {
            is ParsedPush.Invalid -> addFeed(FeedItem(nextFeedId(), now, "Некоректне повідомлення", parsed.reason, FeedOutcome.INVALID))
            is ParsedPush.Valid -> {
                val message = parsed.message
                if (PushRouter.route(message, subscriptions.topics.value) == RouteDecision.FILTERED) {
                    addFeed(FeedItem(nextFeedId(), now, message.title, "Тема «${message.topic.title}» вимкнена", FeedOutcome.FILTERED))
                    return
                }
                val station = message.stationId?.let { id -> repository.stations.value.firstOrNull { it.id == id } }
                val spec = PushRouter.toSpec(message, station)
                if (!local.value.showSystemWhenOpen) {
                    addFeed(FeedItem(nextFeedId(), now, spec.title, spec.text, FeedOutcome.IN_APP))
                } else {
                    val result = dispatcher.dispatch(spec)
                    val outcome = if (result == DispatchResult.SENT) FeedOutcome.POSTED else FeedOutcome.SUPPRESSED
                    addFeed(FeedItem(nextFeedId(), now, spec.title, "${spec.text} (${result.title})", outcome))
                }
            }
        }
    }

    override fun onCleared() {
        bridge.stop()
        statusWatcher.stop()
    }

    private fun send(spec: NotificationSpec) {
        val result = dispatcher.dispatch(spec, bypassThrottle = true)
        local.update { it.copy(lastResult = result) }
    }

    private fun addFeed(item: FeedItem) {
        local.update { it.copy(feed = (listOf(item) + it.feed).take(MAX_FEED)) }
    }

    private fun nextFeedId(): Long = ++feedId

    private companion object {
        const val MAX_FEED = 40
        const val GROUP_SIZE = 3
        const val MAX_CHOICES = 8
    }
}
