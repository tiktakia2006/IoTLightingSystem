package ua.kpi.practical_example_9.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_7.repository.SampleLamps
import ua.kpi.practical_example_9.domain.LogEntry
import ua.kpi.practical_example_9.domain.SyncState
import ua.kpi.practical_example_9.domain.brief
import ua.kpi.practical_example_9.domain.isRetryable
import ua.kpi.practical_example_9.util.formatClock
import ua.kpi.practical_example_9.viewmodel.UiEvent

fun sampleLamp(index: Int): Lamp {
    val base = SampleLamps.all[index % SampleLamps.all.size]
    return base.copy(id = 0, name = "${base.name} №${index + 1}")
}

@Composable
fun SyncStatusCard(
    sync: SyncState,
    busy: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val error = sync.lastError
    val container = if (error != null) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val status = when {
        sync.isSyncing -> "Оновлення з хабу…"
        error != null -> "Хаб недоступний: ${error.brief()}. Показано збережені дані"
        sync.lastSyncedAt != null -> "Дані актуальні"
        else -> "Ще не синхронізовано"
    }
    val lastSync = sync.lastSyncedAt?.let { "Останнє оновлення: ${formatClock(it)}" }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = container)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Синхронізація", style = MaterialTheme.typography.titleMedium)
            Text(status)
            if (lastSync != null) Text(lastSync, style = MaterialTheme.typography.bodyMedium)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(onClick = onRefresh, enabled = !sync.isSyncing) { Text("Оновити") }
                if (busy || sync.isSyncing) CircularProgressIndicator(modifier = Modifier.size(24.dp))
            }
        }
    }
}

@Composable
fun HubSwitchRow(available: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("Хаб IoT доступний")
        Switch(checked = available, onCheckedChange = onChange)
    }
}

@Composable
fun OperationLogCard(
    entries: List<LogEntry>,
    modifier: Modifier = Modifier,
    title: String = "Журнал шарів",
    limit: Int = 8
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (entries.isEmpty()) {
                Text("Поки що порожньо", style = MaterialTheme.typography.bodyMedium)
            }
            entries.take(limit).forEach { entry ->
                Text(
                    text = "${formatClock(entry.time)} · ${entry.tag} · ${entry.text}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
fun EventSnackbarEffect(
    event: UiEvent?,
    host: SnackbarHostState,
    onShown: (Long) -> Unit,
    onRetry: (() -> Unit)? = null,
    textOf: (UiEvent) -> String = { it.defaultText() }
) {
    LaunchedEffect(event?.id) {
        val current = event ?: return@LaunchedEffect
        val canRetry = onRetry != null && current.error?.isRetryable == true
        val result = host.showSnackbar(
            message = textOf(current),
            actionLabel = if (canRetry) "Повторити" else null,
            withDismissAction = !canRetry,
            duration = if (canRetry) SnackbarDuration.Long else SnackbarDuration.Short
        )
        onShown(current.id)
        if (result == SnackbarResult.ActionPerformed) onRetry?.invoke()
    }
}
