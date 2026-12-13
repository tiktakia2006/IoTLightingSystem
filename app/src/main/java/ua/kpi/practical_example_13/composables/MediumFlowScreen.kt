package ua.kpi.practical_example_13.composables

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Locale
import ua.kpi.practical_example_13.di.Lab13Graph
import ua.kpi.practical_example_13.loading.LoadReport
import ua.kpi.practical_example_13.loading.LoadStrategy
import ua.kpi.practical_example_13.telemetry.LabOperator
import ua.kpi.practical_example_13.viewmodel.CoroutineLabViewModel
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.ui.SectionCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediumFlowScreen() {
    val viewModel: CoroutineLabViewModel = viewModel(
        key = "lab13-medium",
        factory = ViewModelBuilderFactory { Lab13Graph.coroutineLab() }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val fastest = state.reports.values.minByOrNull { it.elapsedMs }?.strategy

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard(
                title = "Оператори Flow",
                subtitle = "Виробник видає 10 чисел кожні 100 мс, споживач обробляє кожне 250 мс."
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LabOperator.values().forEach { operator ->
                        FilterChip(
                            selected = state.operator == operator,
                            onClick = { viewModel.selectOperator(operator) },
                            label = { Text(operator.title) },
                            enabled = !state.operatorRunning
                        )
                    }
                }
                Text(state.operator.description, style = MaterialTheme.typography.bodyMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(onClick = { viewModel.runOperator() }, enabled = !state.operatorRunning) {
                        Text("Запустити")
                    }
                    OutlinedButton(onClick = { viewModel.stopOperator() }, enabled = state.operatorRunning) {
                        Text("Скасувати")
                    }
                    if (state.operatorRunning) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
                    }
                }
                state.operatorResult?.let { result ->
                    Text(
                        "Вироблено ${result.emitted}, оброблено ${result.received}, час ${result.elapsedMs} мс",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        result.events.take(MAX_EVENTS).forEach { event ->
                            Text(
                                text = String.format(Locale.ROOT, "%5d мс  %s", event.atMs, event.text),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        if (result.events.size > MAX_EVENTS) {
                            Text("… ще ${result.events.size - MAX_EVENTS} подій", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        item {
            SectionCard(
                title = "Паралельне завантаження",
                subtitle = "Читання 9 станцій, кожне триває 300 мс. Порівняйте стратегії."
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Додати станцію, що не відповідає", modifier = Modifier.weight(1f))
                    Switch(
                        checked = state.includeBroken,
                        onCheckedChange = { viewModel.setIncludeBroken(it) },
                        enabled = state.loadingStrategy == null
                    )
                }
                LoadStrategy.values().forEach { strategy ->
                    StrategyRow(
                        strategy = strategy,
                        report = state.reports[strategy],
                        running = state.loadingStrategy == strategy,
                        enabled = state.loadingStrategy == null,
                        fastest = fastest == strategy && state.reports.size > 1,
                        onRun = { viewModel.runLoad(strategy) }
                    )
                }
            }
        }
        item {
            SectionCard(
                title = "Скасування корутини",
                subtitle = "Скасування кооперативне: delay перевіряє його, а finally виконується завжди."
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { viewModel.runCancellationDemo() }, enabled = !state.cancelRunning) {
                        Text("Запустити")
                    }
                    OutlinedButton(onClick = { viewModel.cancelDemo() }, enabled = state.cancelRunning) {
                        Text("Скасувати")
                    }
                }
                state.cancelLog.forEach { line ->
                    Text(line, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun StrategyRow(
    strategy: LoadStrategy,
    report: LoadReport?,
    running: Boolean,
    enabled: Boolean,
    fastest: Boolean,
    onRun: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(strategy.title, style = MaterialTheme.typography.titleSmall)
            Text(strategy.description, style = MaterialTheme.typography.bodySmall)
            if (report != null) {
                val extra = if (report.cancelled > 0) ", скасовано ${report.cancelled}" else ""
                val badge = if (fastest) " · найшвидше" else ""
                Text(
                    "Завантажено ${report.loaded}, помилок ${report.failed}$extra · ${report.elapsedMs} мс$badge",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        if (running) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
        } else {
            OutlinedButton(onClick = onRun, enabled = enabled) { Text("Старт") }
        }
    }
}

private const val MAX_EVENTS = 30
