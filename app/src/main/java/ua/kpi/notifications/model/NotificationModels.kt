package ua.kpi.notifications.model

enum class ChannelPriority { HIGH, DEFAULT, LOW }

enum class NotificationChannelId(
    val id: String,
    val title: String,
    val description: String,
    val priority: ChannelPriority
) {
    ALERTS(
        "iot_alerts",
        "Аварійні сповіщення",
        "Небезпечні показники датчиків і несправності станцій",
        ChannelPriority.HIGH
    ),
    INFO(
        "iot_info",
        "Інформаційні",
        "Попередження, обслуговування та звіти",
        ChannelPriority.DEFAULT
    ),
    STATUS(
        "iot_status",
        "Стан системи",
        "Тихі повідомлення про роботу застосунку",
        ChannelPriority.LOW
    ),
    REMINDERS(
        "iot_reminders",
        "Нагадування",
        "Заплановані нагадування",
        ChannelPriority.DEFAULT
    )
}

enum class NotificationActionType(val action: String, val title: String) {
    ACKNOWLEDGE("ua.kpi.iot.action.ACKNOWLEDGE", "Прийнято"),
    MUTE("ua.kpi.iot.action.MUTE", "Вимкнути на 30 хв"),
    SNOOZE("ua.kpi.iot.action.SNOOZE", "Нагадати за 5 хв")
}

data class NotificationSpec(
    val key: String,
    val channel: NotificationChannelId,
    val title: String,
    val text: String,
    val bigText: String? = null,
    val stationId: Long? = null,
    val actions: List<NotificationActionType> = emptyList(),
    val group: String? = null
)

enum class DispatchResult(val title: String) {
    SENT("Надіслано"),
    THROTTLED("Пропущено: надто часто"),
    MUTED("Пропущено: вимкнено користувачем"),
    DISABLED("Сповіщення вимкнені"),
    FAILED("Помилка надсилання")
}

interface NotificationPoster {
    fun isEnabled(): Boolean

    fun post(spec: NotificationSpec): Boolean

    fun cancel(key: String)

    fun cancelAll()
}

interface ReminderScheduler {
    fun schedule(title: String, text: String, delayMs: Long, stationId: Long? = null): String

    fun cancelAll()
}

object NotificationConstants {
    const val EXTRA_KEY = "ua.kpi.iot.extra.KEY"
    const val EXTRA_TITLE = "ua.kpi.iot.extra.TITLE"
    const val EXTRA_TEXT = "ua.kpi.iot.extra.TEXT"
    const val EXTRA_STATION_ID = "ua.kpi.iot.extra.STATION_ID"
    const val GROUP_ALERTS = "ua.kpi.iot.group.ALERTS"
    const val GROUP_DEMO = "ua.kpi.iot.group.DEMO"
    const val GROUP_PUSH_PREFIX = "ua.kpi.iot.group.PUSH."
    const val MUTE_DURATION_MS = 30L * 60L * 1000L
    const val SNOOZE_DURATION_MS = 5L * 60L * 1000L
}
