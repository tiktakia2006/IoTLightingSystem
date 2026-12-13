package ua.kpi.practical_example_14.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.practical_example_14.di.Lab14Graph
import ua.kpi.practical_example_14.viewmodel.StationListViewModel
import ua.kpi.practical_example_7.util.fmt
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.model.StationStatus
import ua.kpi.stations.ui.StationSummaryCard
import ua.kpi.stations.ui.StatusBadge

@Composable
fun BasicListScreen() {
    val viewModel: StationListViewModel = viewModel(
        key = "lab14-basic",
        factory = ViewModelBuilderFactory { Lab14Graph.stationList() }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    var showDialog by rememberSaveable { mutableStateOf(false) }

    ListEventEffect(event = state.event, host = snackbarHost, onShown = { viewModel.eventShown(it) })

    if (showDialog) {
        AddStationDialog(
            onDismiss = { showDialog = false },
            onConfirm = { name, district, type, lamps, power, location ->
                viewModel.addStation(name, district, type, lamps, power, location)
                showDialog = false
            }
        )
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHost) }) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item { StationSummaryCard(summary = state.summary, title = "Станції освітлення") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { showDialog = true }) { Text("Додати станцію") }
                    OutlinedButton(onClick = { viewModel.refresh() }, enabled = !state.busy) {
                        Text(if (state.busy) "Зачекайте…" else "Оновити")
                    }
                }
            }
            item {
                Text(
                    "Станції за станом: " + StationStatus.values().joinToString(", ") {
                        "${it.title}: ${state.summary.byStatus[it] ?: 0}"
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            }
            items(state.stations, key = { it.id }) { station ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(station.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${station.district} · ${station.currentPowerKw.fmt()} кВт",
                                style = MaterialTheme.typography.bodySmall
                            )
                            StatusBadge(station.status)
                        }
                        IconButton(onClick = { viewModel.remove(station) }) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Видалити станцію ${station.name}"
                            )
                        }
                    }
                }
            }
        }
    }
}
