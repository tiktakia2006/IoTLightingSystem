package ua.kpi.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ua.kpi.iot_lighting_system.R
import ua.kpi.notifications.model.ChannelPriority
import ua.kpi.notifications.model.NotificationActionType
import ua.kpi.notifications.model.NotificationChannelId
import ua.kpi.notifications.model.NotificationConstants
import ua.kpi.notifications.model.NotificationPoster
import ua.kpi.notifications.model.NotificationSpec

class AppNotifier(context: Context, private val launchActivity: Class<*>) : NotificationPoster {
    private val app = context.applicationContext
    private val manager = NotificationManagerCompat.from(app)
    private val active = LinkedHashMap<String, NotificationSpec>()

    init {
        ensureChannels()
    }

    private fun ensureChannels() {
        val channels = NotificationChannelId.values().map { channel ->
            val importance = when (channel.priority) {
                ChannelPriority.HIGH -> NotificationManagerCompat.IMPORTANCE_HIGH
                ChannelPriority.DEFAULT -> NotificationManagerCompat.IMPORTANCE_DEFAULT
                ChannelPriority.LOW -> NotificationManagerCompat.IMPORTANCE_LOW
            }
            NotificationChannelCompat.Builder(channel.id, importance)
                .setName(channel.title)
                .setDescription(channel.description)
                .setShowBadge(channel.priority != ChannelPriority.LOW)
                .setVibrationEnabled(channel.priority == ChannelPriority.HIGH)
                .build()
        }
        manager.createNotificationChannelsCompat(channels)
    }

    override fun isEnabled(): Boolean {
        val permitted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return permitted && manager.areNotificationsEnabled()
    }

    @SuppressLint("MissingPermission")
    @Synchronized
    override fun post(spec: NotificationSpec): Boolean {
        if (!isEnabled()) return false
        return try {
            manager.notify(idOf(spec.key), build(spec))
            active[spec.key] = spec
            updateSummary(spec.group)
            true
        } catch (e: SecurityException) {
            false
        }
    }

    @Synchronized
    override fun cancel(key: String) {
        manager.cancel(idOf(key))
        val group = active.remove(key)?.group
        updateSummary(group)
    }

    @Synchronized
    override fun cancelAll() {
        manager.cancelAll()
        active.clear()
    }

    @SuppressLint("MissingPermission")
    private fun updateSummary(group: String?) {
        if (group == null) return
        val members = active.values.filter { it.group == group }
        val summaryId = idOf("summary:$group")
        if (members.size < 2) {
            manager.cancel(summaryId)
            return
        }
        val style = NotificationCompat.InboxStyle().setBigContentTitle("Сповіщення системи освітлення")
        members.takeLast(MAX_SUMMARY_LINES).forEach { style.addLine(it.title) }
        val summary = NotificationCompat.Builder(app, NotificationChannelId.ALERTS.id)
            .setSmallIcon(R.drawable.ic_stat_bolt)
            .setContentTitle("Сповіщення системи освітлення")
            .setContentText("Нових сповіщень: ${members.size}")
            .setStyle(style)
            .setGroup(group)
            .setGroupSummary(true)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(NotificationSpec("summary:$group", NotificationChannelId.ALERTS, "", "")))
            .build()
        try {
            manager.notify(summaryId, summary)
        } catch (e: SecurityException) {
            return
        }
    }

    private fun build(spec: NotificationSpec): android.app.Notification {
        val builder = NotificationCompat.Builder(app, spec.channel.id)
            .setSmallIcon(R.drawable.ic_stat_bolt)
            .setContentTitle(spec.title)
            .setContentText(spec.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(spec.bigText ?: spec.text))
            .setPriority(priorityOf(spec.channel))
            .setCategory(categoryOf(spec.channel))
            .setColor(ACCENT_COLOR)
            .setAutoCancel(true)
            .setShowWhen(true)
            .setWhen(System.currentTimeMillis())
            .setContentIntent(contentIntent(spec))
        spec.group?.let { builder.setGroup(it) }
        spec.actions.forEachIndexed { index, action ->
            builder.addAction(0, action.title, actionIntent(spec, action, index))
        }
        return builder.build()
    }

    private fun contentIntent(spec: NotificationSpec): PendingIntent {
        val intent = Intent(app, launchActivity).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(NotificationConstants.EXTRA_KEY, spec.key)
            putExtra(NotificationConstants.EXTRA_TITLE, spec.title)
            spec.stationId?.let { putExtra(NotificationConstants.EXTRA_STATION_ID, it) }
        }
        return PendingIntent.getActivity(app, requestCode(spec.key, 0), intent, FLAGS)
    }

    private fun actionIntent(spec: NotificationSpec, action: NotificationActionType, index: Int): PendingIntent {
        val intent = Intent(app, NotificationActionReceiver::class.java).apply {
            this.action = action.action
            putExtra(NotificationConstants.EXTRA_KEY, spec.key)
            putExtra(NotificationConstants.EXTRA_TITLE, spec.title)
            putExtra(NotificationConstants.EXTRA_TEXT, spec.text)
            spec.stationId?.let { putExtra(NotificationConstants.EXTRA_STATION_ID, it) }
        }
        return PendingIntent.getBroadcast(app, requestCode(spec.key, index + 1), intent, FLAGS)
    }

    private fun priorityOf(channel: NotificationChannelId): Int = when (channel.priority) {
        ChannelPriority.HIGH -> NotificationCompat.PRIORITY_HIGH
        ChannelPriority.DEFAULT -> NotificationCompat.PRIORITY_DEFAULT
        ChannelPriority.LOW -> NotificationCompat.PRIORITY_LOW
    }

    private fun categoryOf(channel: NotificationChannelId): String = when (channel) {
        NotificationChannelId.ALERTS -> NotificationCompat.CATEGORY_ALARM
        NotificationChannelId.INFO -> NotificationCompat.CATEGORY_EVENT
        NotificationChannelId.STATUS -> NotificationCompat.CATEGORY_STATUS
        NotificationChannelId.REMINDERS -> NotificationCompat.CATEGORY_REMINDER
    }

    companion object {
        private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        private const val ACCENT_COLOR = 0xFF1E88E5.toInt()
        private const val MAX_SUMMARY_LINES = 5

        fun idOf(key: String): Int = key.hashCode()

        fun requestCode(key: String, slot: Int): Int = key.hashCode() * 31 + slot
    }
}
