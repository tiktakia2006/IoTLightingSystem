package ua.kpi.notifications

import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import ua.kpi.notifications.model.NotificationConstants

data class IncomingLink(val key: String, val title: String, val stationId: Long?, val receivedAt: Long)

object NotificationDeepLink {
    private val mutable = MutableStateFlow<IncomingLink?>(null)
    val link: StateFlow<IncomingLink?> = mutable.asStateFlow()

    fun handle(intent: Intent?, now: Long = System.currentTimeMillis()) {
        val key = intent?.getStringExtra(NotificationConstants.EXTRA_KEY) ?: return
        val title = intent.getStringExtra(NotificationConstants.EXTRA_TITLE).orEmpty()
        val station = if (intent.hasExtra(NotificationConstants.EXTRA_STATION_ID)) {
            intent.getLongExtra(NotificationConstants.EXTRA_STATION_ID, -1L).takeIf { it >= 0 }
        } else {
            null
        }
        mutable.value = IncomingLink(key, title, station, now)
        intent.removeExtra(NotificationConstants.EXTRA_KEY)
    }

    fun consume() {
        mutable.value = null
    }
}
