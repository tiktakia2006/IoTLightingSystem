package ua.kpi.practical_example_10.composables

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.practical_example_10.di.Lab10Graph
import ua.kpi.practical_example_10.viewmodel.ApiDemoViewModel
import ua.kpi.practical_example_10.viewmodel.ApiDemoViewModelFactory
import ua.kpi.practical_example_6.forms.Zones
import ua.kpi.practical_example_7.composables.ModeRow
import ua.kpi.practical_example_7.util.fmt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediumApiScreen() {
    val viewModel: ApiDemoViewModel = viewModel(
        key = "lab10-medium",
        factory = ApiDemoViewModelFactory { Lab10Graph.apiDemoViewModel() }
    )
    val state by viewModel.parsed.collectAsStateWithLifecycle()
    val records by viewModel.callLog.records.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.loadParsed() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Gson: JSON у Kotlin-об'єкти", style = MaterialTheme.typography.titleLarge)
                Text(
                    "GET з параметром zone, PATCH для вмикання, POST для режиму.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = state.zone == null,
                    onClick = { viewModel.selectZone(null) },
                    label = { Text("Усі") }
                )
                Zones.names.forEach { name ->
                    FilterChip(
                        selected = state.zone == name,
                        onClick = { viewModel.selectZone(name) },
                        label = { Text(name) }
                    )
                }
            }
        }
        item { ModeRow(onMode = { viewModel.applyMode(it) }) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (state.loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                state.info?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
                state.error?.let { ErrorLine(it) }
            }
        }
        items(state.lamps, key = { it.id }) { lamp ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(lamp.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${lamp.zone} · ${lamp.mode.title} · ${lamp.brightnessPercent} % · ${lamp.currentPowerW.fmt()} Вт",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Switch(checked = lamp.isOn, onCheckedChange = { viewModel.toggle(lamp) })
                }
            }
        }
        item { CallLogCard(records = records, limit = 5) }
    }
}
