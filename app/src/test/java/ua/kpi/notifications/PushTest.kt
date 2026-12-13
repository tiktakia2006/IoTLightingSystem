package ua.kpi.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.notifications.model.InMemoryKeyValueStore
import ua.kpi.notifications.model.NotificationActionType
import ua.kpi.notifications.model.NotificationChannelId
import ua.kpi.notifications.model.NotificationConstants
import ua.kpi.notifications.push.ParsedPush
import ua.kpi.notifications.push.PushMessage
import ua.kpi.notifications.push.PushParser
import ua.kpi.notifications.push.PushPriority
import ua.kpi.notifications.push.PushRouter
import ua.kpi.notifications.push.PushSamples
import ua.kpi.notifications.push.PushSubscriptions
import ua.kpi.notifications.push.PushTokenStore
import ua.kpi.notifications.push.PushTopic
import ua.kpi.notifications.push.RouteDecision
import ua.kpi.stations.data.SampleStations
import ua.kpi.stations.model.StationStatus

class PushTest {

    private val parser = PushParser(idFactory = { "id1" })

    private fun valid(json: String): PushMessage = (parser.parse(json) as ParsedPush.Valid).message

    private fun reason(json: String): String = (parser.parse(json) as ParsedPush.Invalid).reason

    @Test
    fun fullMessageIsParsed() {
        val message = valid("""{"topic":"alerts","title":" Аварія ","body":"Станція мовчить","stationId":12,"priority":"HIGH"}""")
        assertEquals(PushTopic.ALERTS, message.topic)
        assertEquals("Аварія", message.title)
        assertEquals("Станція мовчить", message.body)
        assertEquals(12L, message.stationId)
        assertEquals(PushPriority.HIGH, message.priority)
        assertEquals("id1", message.id)
    }

    @Test
    fun missingFieldsGetDefaults() {
        val message = valid("""{"topic":"reports"}""")
        assertEquals("Щоденні звіти", message.title)
        assertEquals("", message.body)
        assertNull(message.stationId)
        assertEquals(PushPriority.NORMAL, message.priority)
    }

    @Test
    fun topicIsCaseInsensitiveAndTrimmed() {
        assertEquals(PushTopic.MAINTENANCE, valid("""{"topic":" Maintenance "}""").topic)
    }

    @Test
    fun unknownOrMissingTopicIsRejected() {
        assertTrue(reason("""{"topic":"x"}""").contains("Невідома тема «x»"))
        assertTrue(reason("{}").contains("Невідома тема"))
    }

    @Test
    fun brokenPayloadsAreRejectedWithoutCrashing() {
        assertEquals("Порожнє повідомлення", reason("   "))
        assertEquals("Некоректний JSON", reason("це не JSON"))
        assertEquals("Некоректний JSON", reason("""{"topic": "alerts", "title": """))
        assertEquals("Некоректний JSON", reason("123"))
        assertEquals("Некоректний JSON", reason("""{"topic":"alerts","stationId":"abc"}"""))
        assertEquals("Порожній об'єкт", reason("null"))
    }

    @Test
    fun subscriptionsHaveDefaultsAndPersist() {
        val defaults = PushSubscriptions()
        assertEquals(setOf(PushTopic.ALERTS, PushTopic.MAINTENANCE), defaults.topics.value)

        val store = InMemoryKeyValueStore()
        val subscriptions = PushSubscriptions(store)
        subscriptions.setSubscribed(PushTopic.REPORTS, true)
        subscriptions.setSubscribed(PushTopic.ALERTS, false)
        assertTrue(subscriptions.isSubscribed(PushTopic.REPORTS))
        assertFalse(subscriptions.isSubscribed(PushTopic.ALERTS))

        val restored = PushSubscriptions(store)
        assertEquals(setOf(PushTopic.MAINTENANCE, PushTopic.REPORTS), restored.topics.value)
    }

    @Test
    fun unsubscribingFromEverythingIsRemembered() {
        val store = InMemoryKeyValueStore()
        val subscriptions = PushSubscriptions(store)
        PushTopic.values().forEach { subscriptions.setSubscribed(it, false) }
        assertTrue(PushSubscriptions(store).topics.value.isEmpty())
    }

    @Test
    fun tokenIsStableUntilRotated() {
        var counter = 0
        val store = InMemoryKeyValueStore()
        val tokens = PushTokenStore(store) { "t${++counter}" }
        val first = tokens.token()
        assertEquals("sim-t1", first)
        assertEquals(first, tokens.token())
        assertEquals(first, PushTokenStore(store).token())
        val second = tokens.rotate()
        assertNotEquals(first, second)
        assertEquals(second, tokens.token())
    }

    @Test
    fun routerFiltersByTopic() {
        val message = valid("""{"topic":"reports"}""")
        assertEquals(RouteDecision.FILTERED, PushRouter.route(message, setOf(PushTopic.ALERTS)))
        assertEquals(RouteDecision.DELIVER, PushRouter.route(message, setOf(PushTopic.REPORTS)))
    }

    @Test
    fun alertMessagesBecomeUrgentNotifications() {
        val station = SampleStations.all.first { it.id == 12L }
        val spec = PushRouter.toSpec(valid("""{"topic":"alerts","title":"Т","body":"Б","stationId":12}"""), station)
        assertEquals("push:alerts:12", spec.key)
        assertEquals(NotificationChannelId.ALERTS, spec.channel)
        assertEquals("Т · ШК-12", spec.title)
        assertEquals("Б", spec.text)
        assertEquals(listOf(NotificationActionType.ACKNOWLEDGE, NotificationActionType.MUTE), spec.actions)
        assertEquals(12L, spec.stationId)
    }

    @Test
    fun routineMessagesUseTheInformationChannel() {
        val spec = PushRouter.toSpec(valid("""{"topic":"maintenance","title":"Роботи"}"""), null)
        assertEquals(NotificationChannelId.INFO, spec.channel)
        assertEquals(listOf(NotificationActionType.ACKNOWLEDGE), spec.actions)
        assertEquals(PushTopic.MAINTENANCE.description, spec.text)
        assertNull(spec.bigText)
        assertEquals("Роботи", spec.title)
    }

    @Test
    fun highPriorityPromotesAnyTopic() {
        val spec = PushRouter.toSpec(valid("""{"topic":"reports","priority":"high"}"""), null)
        assertEquals(NotificationChannelId.ALERTS, spec.channel)
    }

    @Test
    fun manualSamplesAreParsedAsPlanned() {
        val samples = PushSamples.manual(SampleStations.all)
        assertEquals(4, samples.size)
        val topics = samples.take(3).map { valid(it.json).topic }
        assertEquals(listOf(PushTopic.ALERTS, PushTopic.MAINTENANCE, PushTopic.REPORTS), topics)
        assertEquals(12L, valid(samples[0].json).stationId)
        assertEquals(6L, valid(samples[1].json).stationId)
        assertTrue(parser.parse(samples[3].json) is ParsedPush.Invalid)
    }

    @Test
    fun scriptedFeedCoversProblemsMaintenanceReportAndGarbage() {
        val feed = PushSamples.scripted(SampleStations.all)
        assertEquals(8, feed.size)
        assertTrue(parser.parse(feed.last()) is ParsedPush.Invalid)
        assertTrue(feed.dropLast(1).all { parser.parse(it) is ParsedPush.Valid })
        val topics = feed.dropLast(1).map { valid(it).topic }
        assertEquals(4, topics.count { it == PushTopic.ALERTS })
        assertEquals(2, topics.count { it == PushTopic.MAINTENANCE })
        assertEquals(1, topics.count { it == PushTopic.REPORTS })
    }

    @Test
    fun scriptedMessagesEscapeQuotesInStationNames() {
        val station = SampleStations.all.first().copy(name = "Ліхтар \"Центр\"", status = StationStatus.OFFLINE)
        val message = valid(PushSamples.scripted(listOf(station)).first())
        assertTrue(message.body.startsWith("Ліхтар \"Центр\""))
        assertEquals(station.id, message.stationId)
    }

    @Test
    fun pushMessagesAreGroupedByTopic() {
        assertEquals(NotificationConstants.GROUP_ALERTS, PushRouter.groupFor(PushTopic.ALERTS))
        val groups = PushTopic.values().map { PushRouter.groupFor(it) }
        assertEquals(PushTopic.values().size, groups.toSet().size)
        assertTrue(PushRouter.groupFor(PushTopic.REPORTS).endsWith("reports"))
    }
}
