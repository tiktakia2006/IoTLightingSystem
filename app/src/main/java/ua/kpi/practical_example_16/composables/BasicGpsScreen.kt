package ua.kpi.practical_example_16.composables

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import ua.kpi.stations.ui.MessageCard
import ua.kpi.stations.ui.SectionCard

@Composable
fun BasicGpsScreen() {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val viewModel: LocationViewModel = viewModel(
        key = "lab16-basic",
        factory = ViewModelBuilderFactory { Lab16Graph.location(application) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    SensorLifecycleEffect(onForeground = { viewModel.onForeground() }, onBackground = { viewModel.onBackground() })
    val permission = rememberLocationPermission()
    val ready = state.useSimulator || permission.canTrack

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { PermissionCard(permission = permission, simulatorOn = state.useSimulator) }
        item {
            SectionCard(
                title = "Визначення позиції",
                subtitle = "Одноразове визначення або безперервне відстеження."
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Симуляція маршруту (для емулятора)", modifier = Modifier.weight(1f))
                    Switch(checked = state.useSimulator, onCheckedChange = { viewModel.setSimulator(it) })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { viewModel.locateOnce() }, enabled = ready) { Text("Де я?") }
                    if (state.tracking) {
                        Button(onClick = { viewModel.stopTracking() }) { Text("Зупинити") }
                    } else {
                        Button(onClick = { viewModel.startTracking() }, enabled = ready) { Text("Відстежувати") }
                    }
                }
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
                onShow = { viewModel.select(it.station.id) }
            )
        }
    }
}
