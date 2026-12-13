package ua.kpi.practical_example_18.di

import android.app.Application
import ua.kpi.notifications.di.NotificationsGraph
import ua.kpi.notifications.push.PushParser
import ua.kpi.practical_example_18.viewmodel.NotificationCenterViewModel
import ua.kpi.sensors.source.AndroidSensorSourceFactory
import ua.kpi.stations.di.StationsGraph

object Lab18Graph {
    fun center(application: Application): NotificationCenterViewModel {
        val graph = NotificationsGraph.get(application)
        return NotificationCenterViewModel(
            repository = StationsGraph.repository,
            dispatcher = graph.dispatcher,
            poster = graph.notifier,
            log = graph.log,
            mutes = graph.mutes,
            reminders = graph.reminders,
            pendingReminders = graph.reminders.pendingCount(),
            subscriptions = graph.subscriptions,
            tokens = graph.tokens,
            gateway = graph.gateway,
            sensorFactory = AndroidSensorSourceFactory(application),
            parser = PushParser()
        )
    }
}
