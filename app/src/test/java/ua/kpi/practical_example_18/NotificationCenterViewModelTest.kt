package ua.kpi.practical_example_18

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ua.kpi.notifications.FakePoster
import ua.kpi.notifications.model.DispatchResult
import ua.kpi.notifications.model.InMemoryKeyValueStore
import ua.kpi.notifications.model.MuteList
import ua.kpi.notifications.model.NotificationActionType
import ua.kpi.notifications.model.NotificationChannelId
import ua.kpi.notifications.model.NotificationConstants
import ua.kpi.notifications.model.NotificationDispatcher
import ua.kpi.notifications.model.NotificationLog
import ua.kpi.notifications.model.NotificationThrottle
import ua.kpi.notifications.model.ReminderScheduler
import ua.kpi.notifications.push.PushParser
import ua.kpi.notifications.push.PushSubscriptions
import ua.kpi.notifications.push.PushTokenStore
import ua.kpi.notifications.push.PushTopic
import ua.kpi.notifications.push.SimulatedPushGateway
import ua.kpi.practical_example_18.viewmodel.CustomNotification
import ua.kpi.practical_example_18.viewmodel.FeedOutcome
import ua.kpi.practical_example_18.viewmodel.NotificationCenterViewModel
import ua.kpi.sensors.FakeFactory
import ua.kpi.sensors.FakeSource
import ua.kpi.sensors.model.SensorChannels
import ua.kpi.sensors.model.SensorReading
import ua.kpi.stations.data.SampleStations
import ua.kpi.stations.data.SimulatedStationRepository
import ua.kpi.stations.model.StationStatus

class FakeReminders : ReminderScheduler {
    val scheduled = ArrayList<Triple<String, String, Long>>()
    var cancelAllCalls = 0

    override fun schedule(title: String, text: String, delayMs: Long, stationId: Long?): String {
        scheduled.add(Triple(title, text, delayMs))
        return "id${scheduled.size}"
    }

    override fun cancelAll() {
        cancelAllCalls++
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationCenterViewModelTest {

    private var now = 0L
    private val repository = SimulatedStationRepository(latencyMs = 0)
    private val poster = FakePoster()
    private val log = NotificationLog(clock = { now })
    private val mutes = MuteList({ now })
    private val dispatcher = NotificationDispatcher(poster, NotificationThrottle(30_000L, { now }), mutes, log)
    private val reminders = FakeReminders()
    private val pending = MutableStateFlow(0)
    private val subscriptions = PushSubscriptions()
    private var tokenCounter = 0
    private val tokens = PushTokenStore(InMemoryKeyValueStore()) { "g${++tokenCounter}" }
    private val gateway = SimulatedPushGateway { repository.stations.value }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.center(factory: FakeFactory = FakeFactory()): NotificationCenterViewModel {
        val viewModel = NotificationCenterViewModel(
            repository = repository,
            dispatcher = dispatcher,
            poster = poster,
            log = log,
            mutes = mutes,
            reminders = reminders,
            pendingReminders = pending,
            subscriptions = subscriptions,
            tokens = tokens,
            gateway = gateway,
            sensorFactory = factory,
            parser = PushParser(idFactory = { "p" }),
            clock = { now }
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect { } }
        return viewModel
    }

    private val alertJson = """{"topic":"alerts","title":"Аварія","body":"Станція мовчить","stationId":12}"""

    @Test
    fun initialStateShowsTokenTopicsAndSimulationBridge() = runTest {
        val state = center().state.value
        assertEquals("sim-g1", state.token)
        assertEquals(setOf(PushTopic.ALERTS, PushTopic.MAINTENANCE), state.topics)
        assertTrue(state.bridge.useSimulation)
        assertFalse(state.feedRunning)
    }

    @Test
    fun simpleNotificationIsPostedEveryTime() = runTest {
        val viewModel = center()
        viewModel.sendSimple()
        viewModel.sendSimple()
        assertEquals(2, poster.posted.size)
        assertEquals(NotificationChannelId.INFO, poster.posted[0].channel)
        assertNotEquals(poster.posted[0].key, poster.posted[1].key)
        assertEquals(DispatchResult.SENT, viewModel.state.value.lastResult)
        assertEquals(2, viewModel.state.value.log.size)
    }

    @Test
    fun disabledNotificationsAreReported() = runTest {
        poster.enabled = false
        val viewModel = center()
        viewModel.sendSimple()
        assertTrue(poster.posted.isEmpty())
        assertEquals(DispatchResult.DISABLED, viewModel.state.value.lastResult)
    }

    @Test
    fun customNotificationUsesTheChosenOptions() = runTest {
        val viewModel = center()
        viewModel.sendCustom(CustomNotification(NotificationChannelId.ALERTS, "  ", " Текст ", expanded = true, withActions = true, grouped = true))
        val spec = poster.posted.single()
        assertEquals("Без заголовка", spec.title)
        assertEquals("Текст", spec.text)
        assertEquals(NotificationChannelId.ALERTS, spec.channel)
        assertTrue(spec.bigText!!.startsWith("Текст"))
        assertEquals(3, spec.actions.size)
        assertTrue(NotificationActionType.SNOOZE in spec.actions)
        assertEquals(NotificationConstants.GROUP_DEMO, spec.group)
    }

    @Test
    fun plainCustomNotificationHasNoExtras() = runTest {
        val viewModel = center()
        viewModel.sendCustom(CustomNotification(NotificationChannelId.INFO, "Т", "Б", expanded = false, withActions = false, grouped = false))
        val spec = poster.posted.single()
        assertNull(spec.bigText)
        assertTrue(spec.actions.isEmpty())
        assertNull(spec.group)
    }

    @Test
    fun groupDemoPostsThreeStationNotifications() = runTest {
        val viewModel = center()
        viewModel.sendGroupDemo()
        assertEquals(listOf("demo:group:1", "demo:group:2", "demo:group:3"), poster.posted.map { it.key })
        assertTrue(poster.posted.all { it.group == NotificationConstants.GROUP_DEMO })
        assertEquals(DispatchResult.SENT, viewModel.state.value.lastResult)
    }

    @Test
    fun remindersAndCancellationAreDelegated() = runTest {
        val viewModel = center()
        viewModel.scheduleReminder(60_000L)
        assertEquals(60_000L, reminders.scheduled.single().third)
        viewModel.cancelReminders()
        viewModel.cancelAll()
        assertEquals(1, reminders.cancelAllCalls)
        assertEquals(1, poster.cancelAllCalls)
        pending.value = 2
        assertEquals(2, viewModel.state.value.pendingReminders)
    }

    @Test
    fun topicsAndTokenCanBeChanged() = runTest {
        val viewModel = center()
        viewModel.setTopic(PushTopic.REPORTS, true)
        assertTrue(PushTopic.REPORTS in viewModel.state.value.topics)
        viewModel.setTopic(PushTopic.ALERTS, false)
        assertFalse(PushTopic.ALERTS in viewModel.state.value.topics)
        viewModel.rotateToken()
        assertEquals("sim-g2", viewModel.state.value.token)
    }

    @Test
    fun subscribedPushBecomesASystemNotification() = runTest {
        val viewModel = center()
        viewModel.handleRaw(alertJson)
        val spec = poster.posted.single()
        assertEquals("push:alerts:12", spec.key)
        assertEquals(NotificationChannelId.ALERTS, spec.channel)
        assertEquals(FeedOutcome.POSTED, viewModel.state.value.feed.first().outcome)
    }

    @Test
    fun repeatedPushIsThrottled() = runTest {
        val viewModel = center()
        viewModel.handleRaw(alertJson)
        viewModel.handleRaw(alertJson)
        assertEquals(1, poster.posted.size)
        assertEquals(listOf(FeedOutcome.SUPPRESSED, FeedOutcome.POSTED), viewModel.state.value.feed.map { it.outcome })
        now = 31_000L
        viewModel.handleRaw(alertJson)
        assertEquals(2, poster.posted.size)
    }

    @Test
    fun unsubscribedTopicIsFilteredOut() = runTest {
        val viewModel = center()
        viewModel.handleRaw("""{"topic":"reports","title":"Звіт"}""")
        assertTrue(poster.posted.isEmpty())
        assertEquals(FeedOutcome.FILTERED, viewModel.state.value.feed.single().outcome)
    }

    @Test
    fun invalidPushIsRejected() = runTest {
        val viewModel = center()
        viewModel.handleRaw("це не JSON")
        val item = viewModel.state.value.feed.single()
        assertEquals(FeedOutcome.INVALID, item.outcome)
        assertEquals("Некоректний JSON", item.detail)
        assertTrue(poster.posted.isEmpty())
    }

    @Test
    fun inAppModeDoesNotPostSystemNotifications() = runTest {
        val viewModel = center()
        viewModel.setShowSystemWhenOpen(false)
        viewModel.handleRaw(alertJson)
        assertTrue(poster.posted.isEmpty())
        assertEquals(FeedOutcome.IN_APP, viewModel.state.value.feed.single().outcome)
    }

    @Test
    fun mutedPushIsNotShown() = runTest {
        val viewModel = center()
        mutes.mute("push:alerts:12", 60_000L)
        viewModel.handleRaw(alertJson)
        assertTrue(poster.posted.isEmpty())
        val item = viewModel.state.value.feed.single()
        assertEquals(FeedOutcome.SUPPRESSED, item.outcome)
        assertTrue(item.detail.contains(DispatchResult.MUTED.title))
        viewModel.unmute("push:alerts:12")
        assertTrue(viewModel.state.value.mutes.isEmpty())
    }

    @Test
    fun scriptedFeedDeliversMessagesUntilStopped() = runTest {
        val viewModel = center()
        viewModel.setFeedInterval(1_000L)
        viewModel.startFeed()
        assertTrue(viewModel.state.value.feedRunning)
        advanceTimeBy(1_001L)
        runCurrent()
        assertEquals(1, viewModel.state.value.feed.size)
        assertEquals(FeedOutcome.POSTED, viewModel.state.value.feed.first().outcome)

        viewModel.stopFeed()
        assertFalse(viewModel.state.value.feedRunning)
        advanceTimeBy(5_000L)
        runCurrent()
        assertEquals(1, viewModel.state.value.feed.size)
    }

    @Test
    fun manualPushIsHandledImmediatelyWhenFeedIsOff() = runTest {
        val viewModel = center()
        viewModel.sendPush(alertJson)
        assertEquals(1, poster.posted.size)
        assertEquals(1, viewModel.state.value.feed.size)
    }

    @Test
    fun dangerousSensorReadingsBecomeNotifications() = runTest {
        val temperature = SensorChannels.PHONE_TEMPERATURE
        val source = FakeSource("Акумулятор", listOf(temperature), flow {
            emit(SensorReading(temperature.id, 46.0, 0L))
            awaitCancellation()
        })
        val viewModel = center(FakeFactory(simulatedSources = listOf(source)))

        viewModel.setBridge(true)

        assertTrue(viewModel.state.value.bridge.running)
        val spec = poster.posted.single()
        assertEquals("sensor:phone.battery.temperature", spec.key)
        assertEquals(NotificationChannelId.ALERTS, spec.channel)
        viewModel.setBridge(false)
        assertFalse(viewModel.state.value.bridge.running)
    }

    @Test
    fun logCanBeCleared() = runTest {
        val viewModel = center()
        viewModel.sendSimple()
        viewModel.clearLog()
        assertTrue(viewModel.state.value.log.isEmpty())
    }

    @Test
    fun stationStatusChangesBecomeNotifications() = runTest {
        val viewModel = center()
        viewModel.setStatusWatch(true)
        assertTrue(viewModel.state.value.watchRunning)

        viewModel.simulateFault()
        val faulty = viewModel.state.value.faultStationId
        assertNotNull(faulty)
        val alert = poster.posted.single()
        assertEquals("status:$faulty", alert.key)
        assertEquals(NotificationChannelId.ALERTS, alert.channel)

        viewModel.restoreStation()
        assertNull(viewModel.state.value.faultStationId)
        assertEquals(2, poster.posted.size)
        assertEquals(NotificationChannelId.INFO, poster.posted.last().channel)
    }

    @Test
    fun switchedOffWatchStaysSilent() = runTest {
        val viewModel = center()
        viewModel.setStatusWatch(true)
        viewModel.setStatusWatch(false)
        assertFalse(viewModel.state.value.watchRunning)

        viewModel.simulateFault()
        assertNotNull(viewModel.state.value.faultStationId)
        assertTrue(poster.posted.isEmpty())
    }

    @Test
    fun secondFaultIsIgnoredUntilTheStationIsRestored() = runTest {
        val viewModel = center()
        viewModel.simulateFault()
        val first = viewModel.state.value.faultStationId
        viewModel.simulateFault()
        assertEquals(first, viewModel.state.value.faultStationId)
        assertEquals(1, repository.stations.value.count { it.status == StationStatus.FAULT && it.id == first })

        viewModel.restoreStation()
        assertEquals(StationStatus.ONLINE, repository.stations.value.first { it.id == first }.status)
    }

    @Test
    fun bridgeCanWatchAStationAndPostsItsAlerts() = runTest {
        val voltage = SensorChannels.forStation(SampleStations.all.first { it.id == 1L })[1]
        val factory = FakeFactory(
            simulatedSources = listOf(FakeSource("Акумулятор", listOf(SensorChannels.PHONE_TEMPERATURE))),
            stationStream = flow {
                emit(SensorReading(voltage.id, 260.0, 0L))
                awaitCancellation()
            }
        )
        val viewModel = center(factory)
        viewModel.setBridge(true)
        viewModel.setBridgeStation(1L)

        assertEquals(1L, viewModel.state.value.bridge.stationId)
        val spec = poster.posted.single()
        assertEquals("sensor:${voltage.id}", spec.key)
        assertEquals(1L, spec.stationId)
    }

    @Test
    fun backgroundPausesTheBridgeAndForegroundResumesIt() = runTest {
        val temperature = SensorChannels.PHONE_TEMPERATURE
        val source = FakeSource("Акумулятор", listOf(temperature), flow {
            emit(SensorReading(temperature.id, 30.0, 0L))
            awaitCancellation()
        })
        val viewModel = center(FakeFactory(simulatedSources = listOf(source)))
        viewModel.setBridge(true)
        assertTrue(viewModel.state.value.bridge.running)

        viewModel.onBackground()
        assertFalse(viewModel.state.value.bridge.running)
        viewModel.onForeground()
        assertTrue(viewModel.state.value.bridge.running)
    }

    @Test
    fun stationChoicesSkipProblemStations() = runTest {
        val viewModel = center()
        val choices = viewModel.stationChoices
        assertTrue(choices.isNotEmpty())
        assertTrue(choices.size <= 8)
        assertTrue(choices.all { it.status == StationStatus.ONLINE || it.status == StationStatus.MAINTENANCE })
    }
}
