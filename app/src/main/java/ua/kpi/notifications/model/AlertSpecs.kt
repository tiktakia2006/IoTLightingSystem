package ua.kpi.notifications.model

import java.util.Locale
import ua.kpi.notifications.StatusChange
import ua.kpi.sensors.model.SensorChannel
import ua.kpi.sensors.model.ThresholdStatus
import ua.kpi.sensors.processing.SensorAlert

object AlertSpecs {

    private val STATION_CHANNEL = Regex("^station\\.(\\d+)\\.")

    fun stationIdOf(channelId: String): Long? =
        STATION_CHANNEL.find(channelId)?.groupValues?.get(1)?.toLongOrNull()

    fun formatValue(value: Double, channel: SensorChannel): String = channel.format(value)

    fun describeLimits(channel: SensorChannel): String {
        val limits = channel.limits ?: return "Межі не задано"
        val format = { v: Double -> String.format(Locale.forLanguageTag("uk-UA"), "%.${channel.quantity.decimals}f", v) }
        val low = limits.warningLow?.let { format(it) }
        val high = limits.warningHigh?.let { format(it) }
        val unit = channel.quantity.unit
        return when {
            low != null && high != null -> "Норма: від $low до $high $unit"
            high != null -> "Норма: не більше $high $unit"
            low != null -> "Норма: не менше $low $unit"
            else -> "Межі не задано"
        }
    }

    fun forSensor(alert: SensorAlert, channel: SensorChannel): NotificationSpec {
        val critical = alert.status == ThresholdStatus.CRITICAL
        val value = formatValue(alert.value, channel)
        return NotificationSpec(
            key = "sensor:${channel.id}",
            channel = if (critical) NotificationChannelId.ALERTS else NotificationChannelId.INFO,
            title = (if (critical) "Небезпека: " else "Попередження: ") + channel.title,
            text = "Поточне значення: $value",
            bigText = "Поточне значення: $value. ${describeLimits(channel)}.",
            stationId = stationIdOf(channel.id),
            actions = listOf(NotificationActionType.ACKNOWLEDGE, NotificationActionType.MUTE, NotificationActionType.SNOOZE),
            group = NotificationConstants.GROUP_ALERTS
        )
    }

    fun forStatusChange(change: StatusChange): NotificationSpec {
        val station = change.station
        val problem = change.to.isProblem
        val summary = "стан змінився з «${change.from.title}» на «${change.to.title}»"
        return NotificationSpec(
            key = "status:${station.id}",
            channel = if (problem) NotificationChannelId.ALERTS else NotificationChannelId.INFO,
            title = "${station.code}: ${change.to.title}",
            text = "${station.name}: $summary",
            bigText = "Станція «${station.name}» (${station.district}): $summary.",
            stationId = station.id,
            actions = if (problem) {
                listOf(NotificationActionType.ACKNOWLEDGE, NotificationActionType.MUTE)
            } else {
                listOf(NotificationActionType.ACKNOWLEDGE)
            },
            group = NotificationConstants.GROUP_ALERTS
        )
    }
}
