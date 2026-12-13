package ua.kpi.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import ua.kpi.notifications.di.NotificationsGraph
import ua.kpi.notifications.model.NotificationActionType
import ua.kpi.notifications.model.NotificationConstants

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.getStringExtra(NotificationConstants.EXTRA_KEY) ?: return
        val graph = NotificationsGraph.get(context)
        when (intent.action) {
            NotificationActionType.ACKNOWLEDGE.action -> graph.notifier.cancel(key)
            NotificationActionType.MUTE.action -> {
                graph.mutes.mute(key, NotificationConstants.MUTE_DURATION_MS)
                graph.notifier.cancel(key)
            }
            NotificationActionType.SNOOZE.action -> {
                graph.notifier.cancel(key)
                val title = intent.getStringExtra(NotificationConstants.EXTRA_TITLE).orEmpty()
                val text = intent.getStringExtra(NotificationConstants.EXTRA_TEXT).orEmpty()
                val stationId = intent.getLongExtra(NotificationConstants.EXTRA_STATION_ID, -1L).takeIf { it >= 0 }
                graph.reminders.schedule("Нагадування: $title", text, NotificationConstants.SNOOZE_DURATION_MS, stationId)
            }
        }
    }
}
