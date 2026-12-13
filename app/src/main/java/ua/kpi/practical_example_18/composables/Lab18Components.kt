package ua.kpi.practical_example_18.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ua.kpi.notifications.NotificationDeepLink
import ua.kpi.notifications.model.DispatchResult
import ua.kpi.notifications.model.LogItem
import ua.kpi.notifications.model.NotificationChannelId
import ua.kpi.notifications.ui.NotificationAccess
import ua.kpi.notifications.ui.NotificationPermissionState
import ua.kpi.practical_example_9.util.formatClock
import ua.kpi.stations.ui.MessageCard
import ua.kpi.stations.ui.SectionCard

@Composable
fun NotificationPermissionCard(permission: NotificationPermissionState) {
    SectionCard(
        title = permission.access.title,
        subtitle = if (permission.granted) {
            "Сповіщення можна надсилати. Налаштування каналів доступні в системних параметрах."
        } else {
            "Без дозволу система не покаже сповіщення, але застосунок працює далі."
        }
    ) {
        when (permission.access) {
            NotificationAccess.GRANTED ->
                OutlinedButton(onClick = permission.openAppSettings) { Text("Налаштування каналів") }
            NotificationAccess.NOT_REQUESTED, NotificationAccess.DENIED ->
                Button(onClick = permission.request) { Text("Дозволити сповіщення") }
            NotificationAccess.DENIED_PERMANENTLY, NotificationAccess.DISABLED_IN_SETTINGS ->
                Button(onClick = permission.openAppSettings) { Text("Відкрити налаштування сповіщень") }
        }
    }
}

@Composable
fun DeepLinkBanner() {
    val link by NotificationDeepLink.link.collectAsStateWithLifecycle()
    val current = link ?: return
    val station = current.stationId?.let { " (станція №$it)" }.orEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        MessageCard(text = "Відкрито зі сповіщення: ${current.title.ifEmpty { current.key }}$station")
        OutlinedButton(onClick = { NotificationDeepLink.consume() }) { Text("Закрити банер") }
    }
}

@Composable
fun ChannelsCard() {
    SectionCard(title = "Канали сповіщень", subtitle = "Користувач може налаштувати кожен канал окремо в системі.") {
        NotificationChannelId.values().forEach { channel ->
            Column {
                Text(channel.title, style = MaterialTheme.typography.titleSmall)
                Text("${channel.description} · важливість: ${channel.priority.name.lowercase()}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun ResultLine(result: DispatchResult?) {
    if (result != null) {
        Text("Результат: ${result.title}", style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun NotificationLogCard(items: List<LogItem>, onClear: () -> Unit, modifier: Modifier = Modifier) {
    SectionCard(title = "Журнал сповіщень", modifier = modifier) {
        if (items.isEmpty()) {
            Text("Журнал порожній.", style = MaterialTheme.typography.bodySmall)
        } else {
            items.take(MAX_LOG).forEach { item ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                    Text("${formatClock(item.timestamp)} · ${item.title}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Text(item.result.title, style = MaterialTheme.typography.labelSmall)
                }
            }
            OutlinedButton(onClick = onClear) { Text("Очистити журнал") }
        }
    }
}

private const val MAX_LOG = 8
