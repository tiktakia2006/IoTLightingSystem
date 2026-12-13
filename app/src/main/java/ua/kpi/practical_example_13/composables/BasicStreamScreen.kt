package ua.kpi.practical_example_13.composables

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.practical_example_13.di.Lab13Graph
import ua.kpi.practical_example_13.viewmodel.SingleStreamViewModel
import ua.kpi.practical_example_7.util.fmt
import ua.kpi.practical_example_9.util.formatClock
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.model.measurementsCount
import ua.kpi.stations.ui.MessageCard
import ua.kpi.stations.ui.SectionCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BasicStreamScreen() {
    val viewModel: SingleStreamViewModel = viewModel(
        key = "lab13-basic",
        factory = ViewModelBuilderFactory { Lab13Graph.singleStream() }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val station = state.station
    val latest = state.samples.lastOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard(
                title = "Потік телеметрії станції",
                subtitle = "Flow запускається, коли з'являється споживач, і зупиняється разом із ним."
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    viewModel.choices.forEach { choice ->
                        FilterChip(
                            selected = station?.id == choice.id,
                            onClick = { viewModel.select(choice) },
                            label = { Text(choice.code) }
                        )
                    }
                }
                if (station != null) {
                    Text(
                        "${station.name} · ${station.status.title} · номінал ${station.ratedPowerKw.fmt()} кВт",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(onClick = { viewModel.start() }, enabled = !state.running && station != null) {
                        Text("Запустити")
                    }
                    OutlinedButton(onClick = { viewModel.stop() }, enabled = state.running) {
                        Text("Зупинити")
                    }
                    if (state.running) CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
                }
                Text("Отримано вимірювань: ${state.received}", style = MaterialTheme.typography.bodySmall)
            }
        }
        state.error?.let { message ->
            item { MessageCard(text = "Потік завершився помилкою: $message", isError = true) }
        }
        if (latest != null && station != null) {
            item {
                SectionCard(title = "Останнє вимірювання") {
                    ReadingValues(sample = latest, ratedPowerKw = station.ratedPowerKw)
                }
            }
        }
        if (state.samples.size > 1) {
            item {
                SectionCard(title = "Потужність, кВт", subtitle = "У вікні: ${measurementsCount(state.samples.size)}") {
                    Sparkline(values = state.samples.map { it.powerKw })
                }
            }
        }
        items(state.samples.asReversed().take(8), key = { it.timestamp }) { sample ->
            Text(
                text = "${formatClock(sample.timestamp)} · ${sample.powerKw.fmt(2)} кВт · ${sample.voltageV.fmt()} В · ${sample.temperatureC.fmt()} °C",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
