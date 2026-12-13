package ua.kpi.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ua.kpi.notifications.di.NotificationsGraph
import ua.kpi.notifications.model.NotificationChannelId
import ua.kpi.notifications.model.NotificationSpec
import ua.kpi.notifications.model.ReminderScheduler

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val title = inputData.getString(KEY_TITLE).orEmpty().ifEmpty { "Нагадування" }
        val text = inputData.getString(KEY_TEXT).orEmpty()
        val stationId = inputData.getLong(KEY_STATION, -1L).takeIf { it >= 0 }
        val spec = NotificationSpec(
            key = "reminder:${id}",
            channel = NotificationChannelId.REMINDERS,
            title = title,
            text = text.ifEmpty { "Час повернутися до перевірки станцій" },
            stationId = stationId
        )
        NotificationsGraph.get(applicationContext).dispatcher.dispatch(spec, bypassThrottle = true)
        return Result.success()
    }

    companion object {
        const val KEY_TITLE = "title"
        const val KEY_TEXT = "text"
        const val KEY_STATION = "station"
    }
}

class WorkReminderScheduler(context: Context) : ReminderScheduler {
    private val app = context.applicationContext

    override fun schedule(title: String, text: String, delayMs: Long, stationId: Long?): String {
        val data = workDataOf(
            ReminderWorker.KEY_TITLE to title,
            ReminderWorker.KEY_TEXT to text,
            ReminderWorker.KEY_STATION to (stationId ?: -1L)
        )
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delayMs.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
            .setInputData(data)
            .addTag(TAG)
            .build()
        WorkManager.getInstance(app).enqueue(request)
        return request.id.toString()
    }

    override fun cancelAll() {
        WorkManager.getInstance(app).cancelAllWorkByTag(TAG)
    }

    fun pendingCount(): Flow<Int> = WorkManager.getInstance(app).getWorkInfosByTagFlow(TAG).map { infos ->
        infos.count { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING }
    }

    private companion object {
        const val TAG = "iot_reminder"
    }
}
