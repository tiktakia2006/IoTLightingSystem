package ua.kpi.practical_example_16.composables

import android.app.Application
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
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import ua.kpi.stations.geo.formatDistance
import ua.kpi.stations.map.RadiusOverlay
import ua.kpi.stations.map.StationMap
import ua.kpi.stations.map.UserMarker
import ua.kpi.stations.map.rememberMapState
import ua.kpi.stations.ui.EmptyState
import ua.kpi.stations.ui.MapControls
import ua.kpi.stations.ui.MessageCard
import ua.kpi.stations.ui.SectionCard
import ua.kpi.stations.ui.StationCard

@Composable
fun AdvancedLocationApp() {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val viewModel: LocationViewModel = viewModel(
        key = "lab16-advanced",
        factory = ViewModelBuilderFactory { Lab16Graph.location(application) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    SensorLifecycleEffect(onForeground = { viewModel.onForeground() }, onBackground = { viewModel.onBackground() })
    val permission = rememberLocationPermission()
    val mapState = rememberMapState()
    val listState = rememberLazyListState()
    var follow by rememberSaveable { mutableStateOf(true) }
    var showTiles by rememberSaveable { mutableStateOf(true) }
    val ready = state.useSimulator || permission.canTrack
    val hasStations = state.stations.isNotEmpty()
    val userPoint = state.location?.point

    LaunchedEffect(hasStations) {
        if (hasStations) mapState.fitWhenReady(state.stations.map { it.location })
    }
    LaunchedEffect(userPoint, follow) {
        if (follow && userPoint != null) mapState.focusOn(userPoint, minZoom = FOLLOW_ZOOM)
    }
    LaunchedEffect(mapState.gestureCount) {
        if (mapState.gestureCount > 0) follow = false
    }
    LaunchedEffect(state.selectedId) {
        val station = state.selectedStation ?: return@LaunchedEffect
        mapState.focusOn(station.location)
        val index = state.nearby.indexOfFirst { it.station.id == station.id }
        val headerItems = BASE_HEADER_ITEMS +
            (if (state.error != null) 1 else 0) +
            (if (state.location == null || state.nearby.isEmpty()) 1 else 0)
        if (index >= 0) listState.animateScrollToItem(index + headerItems)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(MAP_WEIGHT)) {
            StationMap(
                stations = state.stations,
                state = mapState,
                modifier = Modifier.fillMaxSize(),
                selectedId = state.selectedId,
                user = state.location?.let { UserMarker(it.point, it.accuracyM) },
                radius = userPoint?.let { RadiusOverlay(it, state.radiusM) },
                showTiles = showTiles,
                onStationClick = {
                    follow = false
                    viewModel.select(it)
                },
                onMapClick = { viewModel.select(null) }
            )
            MapControls(
                state = mapState,
                points = { state.stations.map { it.location } },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                onMyLocation = {
                    if (userPoint != null) {
                        follow = true
                        mapState.focusOn(userPoint, minZoom = FOLLOW_ZOOM)
                    } else {
                        viewModel.locateOnce()
                    }
                }
            )
        }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f - MAP_WEIGHT),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { PermissionCard(permission = permission, simulatorOn = state.useSimulator) }
            item {
                SectionCard(title = "Відстеження", subtitle = "Джерело: ${state.sourceTitle}") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (state.tracking) {
                            Button(onClick = { viewModel.stopTracking() }) { Text("Зупинити") }
                        } else {
                            Button(onClick = { viewModel.startTracking() }, enabled = ready) { Text("Почати") }
                        }
                        OutlinedButton(onClick = { viewModel.locateOnce() }, enabled = ready) { Text("Де я?") }
                    }
                    SwitchRow("Симуляція маршруту", state.useSimulator) { viewModel.setSimulator(it) }
                    SwitchRow("Стежити за позицією на карті", follow) { follow = it }
                    SwitchRow("Плитки OpenStreetMap", showTiles) { showTiles = it }
                    SwitchRow("Лише станції з проблемами", state.onlyProblems) { viewModel.setOnlyProblems(it) }
                    RadiusSlider(radiusM = state.radiusM, onChange = { viewModel.setRadius(it) })
                }
            }
            state.error?.let { message ->
                item { MessageCard(text = message, isError = true) }
            }
            item { LocationInfoCard(location = state.location, sourceTitle = state.sourceTitle) }
            item {
                NearestCard(
                    nearest = state.nearest,
                    onRoute = { MapIntents.openRoute(context, it.station) },
                    onShow = {
                        follow = false
                        viewModel.select(it.station.id)
                    }
                )
            }
            item { GeofenceLog(events = state.events, onClear = { viewModel.clearEvents() }) }
            item {
                Text(
                    text = if (userPoint == null) {
                        "Станції в радіусі"
                    } else {
                        "Станції в радіусі ${formatDistance(state.radiusM)}: ${state.nearby.size}"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
            }
            if (userPoint == null) {
                item {
                    EmptyState(
                        title = "Позиція невідома",
                        message = "Почніть відстеження або ввімкніть симуляцію, щоб побачити станції поряд."
                    )
                }
            } else if (state.nearby.isEmpty()) {
                item {
                    EmptyState(
                        title = "У радіусі станцій немає",
                        message = "Збільште радіус пошуку або вимкніть фільтр проблемних станцій."
                    )
                }
            }
            items(state.nearby, key = { it.station.id }) { entry ->
                val selected = state.selectedId == entry.station.id
                StationCard(
                    station = entry.station,
                    selected = selected,
                    distanceM = entry.distanceM,
                    onClick = {
                        follow = false
                        viewModel.select(entry.station.id)
                    },
                    actions = {
                        Text(
                            if (entry.station.id in state.insideIds) {
                                "Ви поруч зі станцією"
                            } else {
                                "На ${entry.direction}"
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (selected) {
                            Button(onClick = { MapIntents.openRoute(context, entry.station) }) { Text("Маршрут") }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun RadiusSlider(radiusM: Double, onChange: (Double) -> Unit) {
    val index = RADII.indexOf(radiusM).let { if (it >= 0) it else RADII.indexOf(1_000.0) }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("Радіус пошуку: ${formatDistance(RADII[index])}", style = MaterialTheme.typography.labelLarge)
        Slider(
            value = index.toFloat(),
            onValueChange = { onChange(RADII[it.toInt().coerceIn(0, RADII.lastIndex)]) },
            valueRange = 0f..RADII.lastIndex.toFloat(),
            steps = RADII.size - 2
        )
    }
}

private val RADII = listOf(250.0, 500.0, 1_000.0, 2_000.0, 3_000.0, 5_000.0, 10_000.0, 20_000.0)
private const val MAP_WEIGHT = 0.42f
private const val BASE_HEADER_ITEMS = 6
private const val FOLLOW_ZOOM = 15.5
