package ua.kpi.practical_example_17.composables

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.practical_example_17.di.Lab17Graph
import ua.kpi.practical_example_17.viewmodel.SensorMonitorViewModel
import ua.kpi.sensors.model.SensorOrigin
import ua.kpi.sensors.ui.ChannelRow
import ua.kpi.sensors.ui.DeviceSensorsCard
import ua.kpi.sensors.ui.SensorLifecycleEffect
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.ui.SectionCard

@Composable
fun BasicSensorsScreen() {
    val application = LocalContext.current.applicationContext as Application
    val viewModel: SensorMonitorViewModel = viewModel(
        key = "lab17-basic",
        factory = ViewModelBuilderFactory { Lab17Graph.monitor(application) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    SensorLifecycleEffect(onForeground = { viewModel.onForeground() }, onBackground = { viewModel.onBackground() })

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { DeviceSensorsCard(viewModel.summary) }
        item {
            MonitorControls(
                state = state,
                onStart = { viewModel.start() },
                onStop = { viewModel.stop() },
                onSimulation = { viewModel.setSimulation(it) }
            )
        }
        item {
            SectionCard(title = "Показники", subtitle = "Температура, напруга, струм і освітленість") {
                val phone = state.board.states.values.filter { it.channel.origin == SensorOrigin.PHONE }
                if (phone.isEmpty()) {
                    Text("Натисніть «Запустити», щоб почати вимірювання.")
                }
                phone.forEach { ChannelRow(it) }
            }
        }
    }
}
