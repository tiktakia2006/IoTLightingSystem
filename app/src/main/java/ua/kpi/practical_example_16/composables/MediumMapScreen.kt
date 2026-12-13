package ua.kpi.practical_example_16.composables

import android.app.Application
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.practical_example_16.di.Lab16Graph
import ua.kpi.practical_example_16.location.MapIntents
import ua.kpi.practical_example_16.location.rememberLocationPermission
import ua.kpi.practical_example_16.viewmodel.LocationViewModel
import ua.kpi.sensors.ui.SensorLifecycleEffect
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.map.StationMap
import ua.kpi.stations.map.UserMarker
import ua.kpi.stations.map.rememberMapState
import ua.kpi.stations.ui.MapControls
import ua.kpi.stations.ui.MessageCard
import ua.kpi.stations.ui.StationCard

@Composable
fun MediumMapScreen() {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val viewModel: LocationViewModel = viewModel(
        key = "lab16-medium",
        factory = ViewModelBuilderFactory { Lab16Graph.location(application) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    SensorLifecycleEffect(onForeground = { viewModel.onForeground() }, onBackground = { viewModel.onBackground() })
    val permission = rememberLocationPermission()
    val mapState = rememberMapState()
    val ready = state.useSimulator || permission.canTrack
    val hasStations = state.stations.isNotEmpty()
    val hasLocation = state.location != null
    val selected = state.selectedStation
    val selectedDistance = state.selected
    val user = state.location

    LaunchedEffect(hasStations) {
        if (hasStations) mapState.fitWhenReady(state.stations.map { it.location })
    }
    LaunchedEffect(hasLocation) {
        val point = state.location?.point ?: return@LaunchedEffect
        mapState.focusOn(point, minZoom = 14.0)
    }
    LaunchedEffect(state.selectedId) {
        val station = state.selectedStation ?: return@LaunchedEffect
        mapState.focusOn(station.location)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PermissionCard(
            permission = permission,
            simulatorOn = state.useSimulator,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        )
        state.error?.let { MessageCard(text = it, isError = true, modifier = Modifier.padding(horizontal = 12.dp)) }
        Box(modifier = Modifier.weight(1f)) {
            StationMap(
                stations = state.stations,
                state = mapState,
                modifier = Modifier.fillMaxSize(),
                selectedId = state.selectedId,
                user = user?.let { UserMarker(it.point, it.accuracyM) },
                onStationClick = { viewModel.select(it) },
                onMapClick = { viewModel.select(null) }
            )
            MapControls(
                state = mapState,
                points = { state.stations.map { it.location } },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                onMyLocation = {
                    val point = state.location?.point
                    if (point != null) mapState.focusOn(point, minZoom = 15.0) else viewModel.locateOnce()
                }
            )
        }
        AnimatedVisibility(visible = selected != null) {
            if (selected != null) {
                StationCard(
                    station = selected,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    distanceM = selectedDistance?.distanceM,
                    actions = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { MapIntents.openRoute(context, selected) }) { Text("Маршрут") }
                            OutlinedButton(onClick = { viewModel.select(null) }) { Text("Закрити") }
                        }
                        Text(
                            if (selectedDistance != null) {
                                "Напрям: на ${selectedDistance.direction}"
                            } else {
                                "Відстань з'явиться після визначення позиції."
                            }
                        )
                    }
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (state.tracking) {
                Button(onClick = { viewModel.stopTracking() }) { Text("Зупинити") }
            } else {
                Button(onClick = { viewModel.startTracking() }, enabled = ready) { Text("Відстежувати") }
            }
            OutlinedButton(onClick = { viewModel.selectNearest() }, enabled = state.nearest != null) {
                Text("Найближча")
            }
            Text("Симуляція", modifier = Modifier.weight(1f), maxLines = 1)
            Switch(checked = state.useSimulator, onCheckedChange = { viewModel.setSimulator(it) })
        }
    }
}
