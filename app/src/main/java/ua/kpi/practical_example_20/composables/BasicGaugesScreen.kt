package ua.kpi.practical_example_20.composables

import android.app.Application
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.practical_example_17.composables.MonitorControls
import ua.kpi.practical_example_20.di.Lab20Graph
import ua.kpi.practical_example_20.viewmodel.ComponentsViewModel
import ua.kpi.sensors.model.SensorChannels
import ua.kpi.sensors.ui.SensorLifecycleEffect
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.ui.SectionCard
import ua.kpi.widgets.BatteryView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BasicGaugesScreen() {
    val application = LocalContext.current.applicationContext as Application
    val viewModel: ComponentsViewModel = viewModel(
        key = "lab20-basic",
        factory = ViewModelBuilderFactory { Lab20Graph.components(application) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    SensorLifecycleEffect(onForeground = { viewModel.onForeground() }, onBackground = { viewModel.onBackground() })
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val channel = SensorChannels.PHONE_BATTERY_CHANNELS[selected]

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            MonitorControls(
                state = state.monitor,
                onStart = { viewModel.start() },
                onStop = { viewModel.stop() },
                onSimulation = { viewModel.setSimulation(it) },
                title = "Стрілковий вимірювач"
            )
        }
        item {
            SectionCard(title = "Показник акумулятора", subtitle = "Кольорові зони показують норму, попередження й небезпеку.") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SensorChannels.PHONE_BATTERY_CHANNELS.forEachIndexed { index, option ->
                        FilterChip(selected = selected == index, onClick = { selected = index }, label = { Text(option.quantity.title) })
                    }
                }
                ChannelGauge(
                    channel = channel,
                    state = state.monitor.board.state(channel.id),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        item {
            SectionCard(title = "Заряд") {
                BatteryView(percent = state.battery?.levelPercent, charging = state.battery?.charging ?: false)
            }
        }
    }
}
