package ua.kpi.notifications.di

import android.content.Context
import ua.kpi.notifications.AppNotifier
import ua.kpi.notifications.WorkReminderScheduler
import ua.kpi.notifications.model.NotificationDispatcher
import ua.kpi.notifications.model.NotificationLog
import ua.kpi.notifications.model.MuteList
import ua.kpi.notifications.model.NotificationThrottle
import ua.kpi.notifications.model.PreferencesKeyValueStore
import ua.kpi.notifications.push.PushSubscriptions
import ua.kpi.notifications.push.PushTokenStore
import ua.kpi.notifications.push.SimulatedPushGateway
import ua.kpi.practical_example_18.MainActivity
import ua.kpi.stations.di.StationsGraph

class NotificationsGraph private constructor(context: Context) {
    private val store = PreferencesKeyValueStore(context, PREFS_NAME)

    val notifier = AppNotifier(context, MainActivity::class.java)
    val log = NotificationLog()
    val mutes = MuteList(store = store)
    val throttle = NotificationThrottle(THROTTLE_MS)
    val dispatcher = NotificationDispatcher(notifier, throttle, mutes, log)
    val reminders = WorkReminderScheduler(context)
    val subscriptions = PushSubscriptions(store)
    val tokens = PushTokenStore(store)
    val gateway = SimulatedPushGateway { StationsGraph.repository.stations.value }

    companion object {
        private const val PREFS_NAME = "iot_notifications"
        private const val THROTTLE_MS = 30_000L

        @Volatile
        private var instance: NotificationsGraph? = null

        fun get(context: Context): NotificationsGraph =
            instance ?: synchronized(this) {
                instance ?: NotificationsGraph(context.applicationContext).also { instance = it }
            }
    }
}
