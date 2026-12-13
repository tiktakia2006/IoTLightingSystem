package ua.kpi.notifications.push

import com.google.gson.Gson
import com.google.gson.JsonParseException
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ua.kpi.notifications.model.KeyValueStore
import ua.kpi.notifications.model.NotificationActionType
import ua.kpi.notifications.model.NotificationChannelId
import ua.kpi.notifications.model.NotificationConstants
import ua.kpi.notifications.model.NotificationSpec
import ua.kpi.notifications.push.dto.PushDto
import ua.kpi.stations.model.LightingStation

enum class PushTopic(val id: String, val title: String, val description: String, val defaultOn: Boolean) {
    ALERTS("alerts", "Аварії станцій", "Несправності та втрата зв'язку", true),
    MAINTENANCE("maintenance", "Обслуговування", "Початок і завершення робіт", true),
    REPORTS("reports", "Щоденні звіти", "Підсумки споживання за добу", false);

    companion object {
        fun fromId(id: String?): PushTopic? = values().firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) }
    }
}

enum class PushPriority { NORMAL, HIGH }

data class PushMessage(
    val id: String,
    val topic: PushTopic,
    val title: String,
    val body: String,
    val stationId: Long?,
    val priority: PushPriority
)

sealed interface ParsedPush {
    data class Valid(val message: PushMessage) : ParsedPush

    data class Invalid(val reason: String) : ParsedPush
}

class PushParser(
    private val gson: Gson = Gson(),
    private val idFactory: () -> String = { UUID.randomUUID().toString().take(8) }
) {
    fun parse(json: String): ParsedPush {
        if (json.isBlank()) return ParsedPush.Invalid("Порожнє повідомлення")
        val dto = try {
            gson.fromJson(json, PushDto::class.java)
        } catch (e: JsonParseException) {
            return ParsedPush.Invalid("Некоректний JSON")
        } ?: return ParsedPush.Invalid("Порожній об'єкт")
        val topic = PushTopic.fromId(dto.topic)
            ?: return ParsedPush.Invalid("Невідома тема «${dto.topic.orEmpty()}»")
        val title = dto.title?.trim().takeUnless { it.isNullOrEmpty() } ?: topic.title
        return ParsedPush.Valid(
            PushMessage(
                id = dto.id?.trim().takeUnless { it.isNullOrEmpty() } ?: idFactory(),
                topic = topic,
                title = title,
                body = dto.body?.trim().orEmpty(),
                stationId = dto.stationId,
                priority = if (dto.priority.equals("high", ignoreCase = true)) PushPriority.HIGH else PushPriority.NORMAL
            )
        )
    }
}

class PushSubscriptions(private val store: KeyValueStore? = null) {
    private val mutable = MutableStateFlow(load())
    val topics: StateFlow<Set<PushTopic>> = mutable.asStateFlow()

    private fun load(): Set<PushTopic> {
        val saved = store?.getString(STORE_KEY) ?: return PushTopic.values().filter { it.defaultOn }.toSet()
        return saved.split(',').mapNotNull { PushTopic.fromId(it) }.toSet()
    }

    fun isSubscribed(topic: PushTopic): Boolean = topic in mutable.value

    fun setSubscribed(topic: PushTopic, subscribed: Boolean) {
        mutable.update { if (subscribed) it + topic else it - topic }
        store?.putString(STORE_KEY, mutable.value.joinToString(",") { it.id })
    }

    private companion object {
        const val STORE_KEY = "push_topics"
    }
}

class PushTokenStore(private val store: KeyValueStore, private val generator: () -> String = { UUID.randomUUID().toString() }) {
    fun token(): String {
        store.getString(STORE_KEY)?.let { return it }
        return rotate()
    }

    fun rotate(): String {
        val token = "sim-" + generator()
        store.putString(STORE_KEY, token)
        return token
    }

    private companion object {
        const val STORE_KEY = "push_token"
    }
}

enum class RouteDecision { DELIVER, FILTERED }

object PushRouter {
    fun route(message: PushMessage, subscriptions: Set<PushTopic>): RouteDecision =
        if (message.topic in subscriptions) RouteDecision.DELIVER else RouteDecision.FILTERED

    fun toSpec(message: PushMessage, station: LightingStation?): NotificationSpec {
        val important = message.topic == PushTopic.ALERTS || message.priority == PushPriority.HIGH
        val actions = if (message.topic == PushTopic.ALERTS) {
            listOf(NotificationActionType.ACKNOWLEDGE, NotificationActionType.MUTE)
        } else {
            listOf(NotificationActionType.ACKNOWLEDGE)
        }
        val stationPart = station?.let { " · ${it.code}" }.orEmpty()
        return NotificationSpec(
            key = "push:${message.topic.id}:${message.stationId ?: message.id}",
            channel = if (important) NotificationChannelId.ALERTS else NotificationChannelId.INFO,
            title = message.title + stationPart,
            text = message.body.ifEmpty { message.topic.description },
            bigText = message.body.ifEmpty { null },
            stationId = message.stationId,
            actions = actions,
            group = groupFor(message.topic)
        )
    }

    fun groupFor(topic: PushTopic): String =
        if (topic == PushTopic.ALERTS) {
            NotificationConstants.GROUP_ALERTS
        } else {
            NotificationConstants.GROUP_PUSH_PREFIX + topic.id
        }
}
