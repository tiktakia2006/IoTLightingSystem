package ua.kpi.practical_example_13.composables

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.practical_example_13.di.Lab13Graph
import ua.kpi.practical_example_13.telemetry.AlertKind
import ua.kpi.practical_example_13.telemetry.TelemetryAlert
import ua.kpi.practical_example_13.viewmodel.TelemetryCenterViewModel
import ua.kpi.practical_example_7.util.fmt
import ua.kpi.practical_example_9.util.formatClock
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.ui.MessageCard
import ua.kpi.stations.ui.SectionCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancedTelemetryApp() {
    val viewModel: TelemetryCenterViewModel = viewModel(
        key = "lab13-advanced",
        factory = ViewModelBuilderFactory { Lab13Graph.telemetryCenter() }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val alerts by viewModel.alerts.collectAsStateWithLifecycle()
    val stations by viewModel.stations.collectAsStateWithLifecycle()
    val byId = remember(stations) { stations.associateBy { it.id } }
    val snapshot = state.snapshot
    val topStations = remember(snapshot) {
        snapshot.latest.values.sortedByDescending { it.powerKw }.take(TOP_COUNT)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard(
                title = "Центр телеметрії",
                subtitle = "Потоки всіх станцій об'єднуються в один Flow, а екран оновлюється не частіше ніж раз на чверть секунди."
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { viewModel.start() }, enabled = !state.running) { Text("Запустити") }
                    OutlinedButton(onClick = { viewModel.stop() }, enabled = state.running) { Text("Зупинити") }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Інтервал:", style = MaterialTheme.typography.bodyMedium)
                    INTERVALS.forEach { interval ->
                        FilterChip(
                            selected = state.intervalMs == interval,
                            onClick = { viewModel.setInterval(interval) },
                            label = { Text("$interval мс") }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Імітувати збій зв'язку з датчиками", modifier = Modifier.weight(1f))
                    Switch(checked = state.failureInjected, onCheckedChange = { viewModel.setFailure(it) })
                }
            }
        }
        state.retry?.let { retry ->
            item {
                MessageCard(
                    text = "Зв'язок втрачено: ${retry.reason}. Повторна спроба ${retry.attempt} через ${retry.waitMs} мс.",
                    isError = true
                )
            }
        }
        item {
            SectionCard(title = "Мережа зараз") {
                Text(
                    "Станцій передає дані: ${snapshot.stationsReporting} з ${state.streams}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "Сумарна потужність: ${snapshot.totalPowerKw.fmt()} кВт",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    "Вимірювань оброблено: ${snapshot.samplesCount} · активних сповіщень: ${snapshot.activeAlerts.size}",
                    style = MaterialTheme.typography.bodySmall
                )
                if (state.history.size > 1) Sparkline(values = state.history)
                if (state.stats.count > 0) {
                    Text(
                        "Мінімум ${state.stats.min.fmt()} · середнє ${state.stats.average.fmt()} · максимум ${state.stats.max.fmt()} кВт",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        if (topStations.isNotEmpty()) {
            item {
                SectionCard(title = "Найбільше навантаження") {
                    topStations.forEach { sample ->
                        val station = byId[sample.stationId]
                        Text(
                            "${station?.name ?: "Станція ${sample.stationId}"} · ${sample.powerKw.fmt(2)} кВт",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        val fraction = if (station != null && station.ratedPowerKw > 0.0) {
                            (sample.powerKw / station.ratedPowerKw).toFloat().coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Сповіщення (${alerts.size})", style = MaterialTheme.typography.titleMedium)
                OutlinedButton(onClick = { viewModel.clearAlerts() }, enabled = alerts.isNotEmpty()) {
                    Text("Очистити")
                }
            }
        }
        if (alerts.isEmpty()) {
            item {
                Text(
                    "Сповіщень немає. Пороги: навантаження понад 95% номіналу, напруга поза 207-253 В, температура понад 70 °C.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        items(alerts, key = { "${it.timestamp}-${it.stationId}-${it.kind.name}" }) { alert ->
            AlertRow(alert = alert, station = byId[alert.stationId])
        }
    }
}

@Composable
private fun AlertRow(alert: TelemetryAlert, station: LightingStation?) {
    val unit = when (alert.kind) {
        AlertKind.OVERLOAD -> "кВт"
        AlertKind.OVERHEAT -> "°C"
        AlertKind.LOW_VOLTAGE, AlertKind.HIGH_VOLTAGE -> "В"
    }
    MessageCard(
        text = "${formatClock(alert.timestamp)} · ${station?.code ?: alert.stationId} · ${alert.kind.title}: ${alert.value.fmt()} $unit",
        isError = true
    )
}

private const val TOP_COUNT = 5
private val INTERVALS = listOf(250L, 500L, 1000L)
