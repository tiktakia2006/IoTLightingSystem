package ua.kpi.practical_example_12.composables

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow
import ua.kpi.practical_example_10.network.fake.FakeLightingServer
import ua.kpi.practical_example_10.network.fake.NetworkMode
import ua.kpi.practical_example_12.error.ErrorInfo
import ua.kpi.practical_example_12.error.ErrorPresenter
import ua.kpi.practical_example_12.error.RetryStatus
import ua.kpi.practical_example_12.error.Severity
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.SyncState
import ua.kpi.practical_example_9.domain.brief
import kotlinx.coroutines.flow.collect

@Composable
fun ErrorPanel(
    info: ErrorInfo,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    technical: String? = null
) {
    val container = when (info.severity) {
        Severity.INFO -> MaterialTheme.colorScheme.secondaryContainer
        Severity.WARNING -> MaterialTheme.colorScheme.tertiaryContainer
        Severity.ERROR -> MaterialTheme.colorScheme.errorContainer
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = container)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(info.title, style = MaterialTheme.typography.titleMedium)
            Text(info.message)
            info.hint?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            technical?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            if (info.canRetry && onRetry != null) {
                Button(onClick = onRetry) { Text("Повторити") }
            }
        }
    }
}

@Composable
fun ConnectionBanner(
    online: Boolean,
    sync: SyncState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val error = sync.lastError
    if (!online) {
        ErrorPanel(info = ErrorPresenter.present(AppError.NoConnection), modifier = modifier)
    } else if (error != null) {
        ErrorPanel(info = ErrorPresenter.present(error), modifier = modifier, onRetry = onRetry)
    }
}

@Composable
fun RetryStatusBanner(status: RetryStatus?, modifier: Modifier = Modifier) {
    if (status == null) return
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                "Повторна спроба ${status.attempt} з ${status.maxAttempts}",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                "${status.operation}: ${status.error.brief()}. Чекаємо ${status.waitMs} мс",
                style = MaterialTheme.typography.bodyMedium
            )
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetworkSimulatorCard(server: FakeLightingServer, modifier: Modifier = Modifier) {
    val mode by server.mode.collectAsStateWithLifecycle()
    val flakyLeft by server.flakyFailuresLeft.collectAsStateWithLifecycle()

    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Симулятор мережі", style = MaterialTheme.typography.titleMedium)
            Text(
                "Обраний режим застосовується до всіх запитів застосунку.",
                style = MaterialTheme.typography.bodyMedium
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NetworkMode.values().forEach { option ->
                    FilterChip(
                        selected = mode == option,
                        onClick = { server.setMode(option) },
                        label = { Text(option.title) }
                    )
                }
            }
            if (mode == NetworkMode.FLAKY) {
                Text("Залишилось збоїв до відновлення: $flakyLeft", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun RefreshOnReconnect(online: StateFlow<Boolean>, onReconnect: () -> Unit) {
    val current by rememberUpdatedState(onReconnect)
    LaunchedEffect(online) {
        var previous = online.value
        online.collect { now ->
            if (!previous && now) current()
            previous = now
        }
    }
}
