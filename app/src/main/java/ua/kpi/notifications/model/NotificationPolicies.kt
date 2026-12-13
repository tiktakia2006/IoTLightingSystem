package ua.kpi.notifications.model

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

interface KeyValueStore {
    fun getString(key: String): String?

    fun putString(key: String, value: String?)
}

class PreferencesKeyValueStore(context: Context, name: String) : KeyValueStore {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE)

    override fun getString(key: String): String? = prefs.getString(key, null)

    override fun putString(key: String, value: String?) {
        prefs.edit().putString(key, value).apply()
    }
}

class NotificationThrottle(
    private val cooldownMs: Long,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private val last = HashMap<String, Long>()

    fun allow(key: String): Boolean {
        val now = clock()
        val previous = last[key]
        if (previous != null && now - previous < cooldownMs) return false
        last[key] = now
        return true
    }

    fun reset() {
        last.clear()
    }
}

class MuteList(
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val store: KeyValueStore? = null
) {
    private val until = HashMap<String, Long>()
    private val mutableActive = MutableStateFlow<Map<String, Long>>(emptyMap())
    val active: StateFlow<Map<String, Long>> = mutableActive.asStateFlow()

    init {
        store?.getString(STORE_KEY)?.lines()?.forEach { line ->
            val parts = line.split('\t')
            val time = parts.getOrNull(1)?.toLongOrNull()
            if (parts.size == 2 && time != null) until[parts[0]] = time
        }
        publish()
    }

    fun mute(key: String, durationMs: Long) {
        until[key] = clock() + durationMs
        publish()
    }

    fun unmute(key: String) {
        until.remove(key)
        publish()
    }

    fun clear() {
        until.clear()
        publish()
    }

    fun isMuted(key: String): Boolean {
        val end = until[key] ?: return false
        if (end > clock()) return true
        until.remove(key)
        publish()
        return false
    }

    private fun publish() {
        val now = clock()
        until.entries.removeAll { it.value <= now }
        mutableActive.update { until.toMap() }
        store?.putString(STORE_KEY, until.entries.joinToString("\n") { "${it.key}\t${it.value}" })
    }

    private companion object {
        const val STORE_KEY = "mutes"
    }
}

data class LogItem(
    val timestamp: Long,
    val key: String,
    val title: String,
    val result: DispatchResult
)

class NotificationLog(
    private val capacity: Int = 50,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private val mutable = MutableStateFlow<List<LogItem>>(emptyList())
    val items: StateFlow<List<LogItem>> = mutable.asStateFlow()

    fun add(spec: NotificationSpec, result: DispatchResult) {
        mutable.update { (listOf(LogItem(clock(), spec.key, spec.title, result)) + it).take(capacity) }
    }

    fun clear() {
        mutable.value = emptyList()
    }
}

class NotificationDispatcher(
    private val poster: NotificationPoster,
    private val throttle: NotificationThrottle,
    private val mutes: MuteList,
    private val log: NotificationLog
) {
    fun dispatch(spec: NotificationSpec, bypassThrottle: Boolean = false): DispatchResult {
        val result = when {
            mutes.isMuted(spec.key) -> DispatchResult.MUTED
            !poster.isEnabled() -> DispatchResult.DISABLED
            !bypassThrottle && !throttle.allow(spec.key) -> DispatchResult.THROTTLED
            poster.post(spec) -> DispatchResult.SENT
            else -> DispatchResult.FAILED
        }
        log.add(spec, result)
        return result
    }
}
