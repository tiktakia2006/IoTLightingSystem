package ua.kpi.practical_example_14.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.map.StationMap
import ua.kpi.stations.map.rememberMapState
import ua.kpi.stations.model.StationStatus
import ua.kpi.stations.ui.MapControls
import ua.kpi.stations.ui.StationCard
import ua.kpi.stations.ui.StationSummaryCard
import ua.kpi.stations.ui.StatusLegend

@Composable
fun AdvancedMapListApp() {
    val viewModel: StationListViewModel = viewModel(
        key = "lab14-advanced",
        factory = ViewModelBuilderFactory { Lab14Graph.stationList() }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val mapState = rememberMapState()
    val listState = rememberLazyListState()
    val snackbarHost = remember { SnackbarHostState() }
    var showTiles by rememberSaveable { mutableStateOf(true) }
    var showDialog by rememberSaveable { mutableStateOf(false) }
    val hasStations = state.stations.isNotEmpty()

    ListEventEffect(event = state.event, host = snackbarHost, onShown = { viewModel.eventShown(it) })

    LaunchedEffect(hasStations) {
        if (hasStations) mapState.fitWhenReady(state.stations.map { it.location })
    }

    LaunchedEffect(state.selectedId) {
        val station = state.selected ?: return@LaunchedEffect
        mapState.focusOn(station.location)
        val index = state.stations.indexOfFirst { it.id == station.id }
        if (index >= 0) listState.animateScrollToItem(index + HEADER_ITEMS)
    }

    if (showDialog) {
        AddStationDialog(
            onDismiss = { showDialog = false },
            onConfirm = { name, district, type, lamps, power, location ->
                viewModel.addStation(name, district, type, lamps, power, location)
                showDialog = false
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showDialog = true }) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = "Додати станцію")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(MAP_WEIGHT)
            ) {
                StationMap(
                    stations = state.stations,
                    state = mapState,
                    modifier = Modifier.fillMaxSize(),
                    selectedId = state.selectedId,
                    showTiles = showTiles,
                    onStationClick = { viewModel.select(it) },
                    onMapClick = { viewModel.select(null) }
                )
                MapControls(
                    state = mapState,
                    points = { state.stations.map { it.location } },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                )
            }
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f - MAP_WEIGHT),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StationSummaryCard(summary = state.summary)
                        StatusLegend()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Плитки карти OpenStreetMap", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = showTiles, onCheckedChange = { showTiles = it })
                        }
                        OutlinedButton(
                            onClick = { viewModel.refresh() },
                            enabled = !state.busy,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (state.busy) "Зачекайте…" else "Оновити дані станцій") }
                    }
                }
                items(state.stations, key = { it.id }) { station ->
                    val selected = state.selectedId == station.id
                    StationCard(
                        station = station,
                        selected = selected,
                        onClick = { viewModel.select(station.id) },
                        actions = {
                            if (selected) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { viewModel.toggleMaintenance(station) }) {
                                        Text(
                                            if (station.status == StationStatus.MAINTENANCE) "Увімкнути" else "На обслуговування"
                                        )
                                    }
                                    OutlinedButton(onClick = { viewModel.remove(station) }) { Text("Видалити") }
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

private const val MAP_WEIGHT = 0.45f
private const val HEADER_ITEMS = 1
