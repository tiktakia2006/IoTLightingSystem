package ua.kpi.practical_example_17.composables

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.practical_example_17.di.Lab17Graph
import ua.kpi.practical_example_17.viewmodel.SensorMonitorViewModel
import ua.kpi.sensors.model.SensorChannels
import ua.kpi.sensors.model.SensorOrigin
import ua.kpi.sensors.ui.ChannelCard
import ua.kpi.sensors.ui.IntervalChips
import ua.kpi.sensors.ui.MonitorEventLog
import ua.kpi.sensors.ui.SensorLifecycleEffect
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.ui.SectionCard
import ua.kpi.widgets.LuxMeter

@Composable
fun MediumSensorsScreen() {
    val application = LocalContext.current.applicationContext as Application
    val viewModel: SensorMonitorViewModel = viewModel(
        key = "lab17-medium",
        factory = ViewModelBuilderFactory { Lab17Graph.monitor(application) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    SensorLifecycleEffect(onForeground = { viewModel.onForeground() }, onBackground = { viewModel.onBackground() })
    val phone = state.board.states.values.filter { it.channel.origin == SensorOrigin.PHONE }
    val lux = state.board.value(SensorChannels.PHONE_LIGHT.id)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            MonitorControls(
                state = state,
                onStart = { viewModel.start() },
                onStop = { viewModel.stop() },
                onSimulation = { viewModel.setSimulation(it) }
            )
        }
        item {
            SectionCard(title = "Частота опитування") {
                IntervalChips(state.intervalMs, INTERVALS, onSelect = { viewModel.setInterval(it) })
            }
        }
        item {
            SectionCard(
                title = "Освітленість і режим світла",
                subtitle = "Гістерезис не дає режиму «миготіти» біля порогів: День від 1000 лк, Ніч до 40 лк."
            ) {
                LuxMeter(lux = lux, advisedMode = state.advisedMode)
            }
        }
        items(phone, key = { it.channel.id }) { ChannelCard(it) }
        item { MonitorEventLog(events = state.events, onClear = { viewModel.clearEvents() }) }
    }
}

private val INTERVALS = listOf(250L, 500L, 1_000L, 2_000L)
