package ua.kpi.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.notifications.model.DispatchResult
import ua.kpi.notifications.model.InMemoryKeyValueStore
import ua.kpi.notifications.model.MuteList
import ua.kpi.notifications.model.NotificationChannelId
import ua.kpi.notifications.model.NotificationDispatcher
import ua.kpi.notifications.model.NotificationLog
import ua.kpi.notifications.model.NotificationPoster
import ua.kpi.notifications.model.NotificationSpec
import ua.kpi.notifications.model.NotificationThrottle

class FakePoster(var enabled: Boolean = true, var succeeds: Boolean = true) : NotificationPoster {
    val posted = ArrayList<NotificationSpec>()
    val cancelled = ArrayList<String>()
    var cancelAllCalls = 0

    override fun isEnabled(): Boolean = enabled

    override fun post(spec: NotificationSpec): Boolean {
        if (!succeeds) return false
        posted.add(spec)
        return true
    }

    override fun cancel(key: String) {
        cancelled.add(key)
    }

    override fun cancelAll() {
        cancelAllCalls++
    }
}

class NotificationPoliciesTest {

    private var now = 0L
    private val clock = { now }

    private fun spec(key: String = "k") = NotificationSpec(key, NotificationChannelId.INFO, "Заголовок $key", "Текст")

    @Test
    fun throttleBlocksRepeatsInsideCooldown() {
        val throttle = NotificationThrottle(30_000L, clock)
        assertTrue(throttle.allow("a"))
        now = 10_000L
        assertFalse(throttle.allow("a"))
        assertTrue(throttle.allow("b"))
        now = 30_000L
        assertTrue(throttle.allow("a"))
        throttle.reset()
        assertTrue(throttle.allow("a"))
    }

    @Test
    fun muteExpiresAndCanBeCancelled() {
        val mutes = MuteList(clock)
        mutes.mute("k", 1_000L)
        now = 999L
        assertTrue(mutes.isMuted("k"))
        assertEquals(setOf("k"), mutes.active.value.keys)
        now = 1_000L
        assertFalse(mutes.isMuted("k"))
        assertTrue(mutes.active.value.isEmpty())

        mutes.mute("x", 5_000L)
        mutes.unmute("x")
        assertFalse(mutes.isMuted("x"))
        mutes.mute("y", 5_000L)
        mutes.clear()
        assertFalse(mutes.isMuted("y"))
    }

    @Test
    fun muteListSurvivesRestartAndDropsExpiredEntries() {
        val store = InMemoryKeyValueStore()
        MuteList(clock, store).apply {
            mute("long", 10_000L)
            mute("short", 100L)
        }
        now = 500L
        val restored = MuteList(clock, store)
        assertTrue(restored.isMuted("long"))
        assertFalse(restored.isMuted("short"))
    }

    @Test
    fun dispatcherAppliesPoliciesInOrder() {
        val poster = FakePoster()
        val mutes = MuteList(clock)
        val log = NotificationLog(clock = clock)
        val dispatcher = NotificationDispatcher(poster, NotificationThrottle(30_000L, clock), mutes, log)

        poster.enabled = false
        assertEquals(DispatchResult.DISABLED, dispatcher.dispatch(spec()))
        poster.enabled = true

        assertEquals(DispatchResult.SENT, dispatcher.dispatch(spec()))
        assertEquals(DispatchResult.THROTTLED, dispatcher.dispatch(spec()))
        assertEquals(DispatchResult.SENT, dispatcher.dispatch(spec(), bypassThrottle = true))

        mutes.mute("k", 60_000L)
        assertEquals(DispatchResult.MUTED, dispatcher.dispatch(spec(), bypassThrottle = true))

        assertEquals(2, poster.posted.size)
        assertEquals(
            listOf(DispatchResult.MUTED, DispatchResult.SENT, DispatchResult.THROTTLED, DispatchResult.SENT, DispatchResult.DISABLED),
            log.items.value.map { it.result }
        )
    }

    @Test
    fun disabledNotificationsDoNotConsumeThrottle() {
        val poster = FakePoster(enabled = false)
        val dispatcher = NotificationDispatcher(poster, NotificationThrottle(30_000L, clock), MuteList(clock), NotificationLog(clock = clock))
        assertEquals(DispatchResult.DISABLED, dispatcher.dispatch(spec()))
        poster.enabled = true
        assertEquals(DispatchResult.SENT, dispatcher.dispatch(spec()))
    }

    @Test
    fun failedPostIsReported() {
        val poster = FakePoster(succeeds = false)
        val dispatcher = NotificationDispatcher(poster, NotificationThrottle(1L, clock), MuteList(clock), NotificationLog(clock = clock))
        assertEquals(DispatchResult.FAILED, dispatcher.dispatch(spec()))
    }

    @Test
    fun logKeepsNewestEntriesWithinCapacity() {
        val log = NotificationLog(capacity = 3, clock = clock)
        (1..5).forEach {
            now = it.toLong()
            log.add(spec("k$it"), DispatchResult.SENT)
        }
        assertEquals(listOf("k5", "k4", "k3"), log.items.value.map { it.key })
        assertEquals(5L, log.items.value.first().timestamp)
        log.clear()
        assertTrue(log.items.value.isEmpty())
    }

    @Test
    fun keyValueStoreRemovesNullValues() {
        val store = InMemoryKeyValueStore()
        store.putString("a", "1")
        assertEquals("1", store.getString("a"))
        store.putString("a", null)
        assertEquals(null, store.getString("a"))
    }
}
