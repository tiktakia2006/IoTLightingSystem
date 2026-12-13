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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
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
import ua.kpi.sensors.model.SensorOrigin
import ua.kpi.sensors.ui.ChannelRow
import ua.kpi.sensors.ui.SensorLifecycleEffect
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.ui.SectionCard
import ua.kpi.widgets.BatteryView
import ua.kpi.widgets.CompassView
import ua.kpi.widgets.LuxMeter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancedControlPanelApp() {
    val application = LocalContext.current.applicationContext as Application
    val viewModel: ComponentsViewModel = viewModel(
        key = "lab20-advanced",
        factory = ViewModelBuilderFactory { Lab20Graph.components(application) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val stations by viewModel.stations.collectAsStateWithLifecycle()
    SensorLifecycleEffect(onForeground = { viewModel.onForeground() }, onBackground = { viewModel.onBackground() })
    val choices = remember(stations) { viewModel.stationChoices }
    val board = state.monitor.board
    val temperature = SensorChannels.PHONE_TEMPERATURE
    val baseLimits = requireNotNull(temperature.limits)
    var warning by rememberSaveable { mutableFloatStateOf(baseLimits.warningHigh?.toFloat() ?: 40f) }
    val limits = baseLimits.copy(
        warningHigh = warning.toDouble(),
        criticalHigh = maxOf(baseLimits.criticalHigh ?: 45.0, warning + 2.0)
    )
    val stationStates = board.states.values.filter { it.channel.origin == SensorOrigin.STATION }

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
                title = "Пульт оператора"
            )
        }
        item {
            SectionCard(
                title = "Станція на пульті",
                subtitle = "Стрілки напруги, струму й температури шафи беруться з телеметрії вибраної станції."
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(selected = state.monitor.stationId == null, onClick = { viewModel.selectStation(null) }, label = { Text("Без станції") })
                    choices.forEach { station ->
                        FilterChip(
                            selected = state.monitor.stationId == station.id,
                            onClick = { viewModel.selectStation(station.id) },
                            label = { Text(station.code) }
                        )
                    }
                }
                if (stationStates.isEmpty()) {
                    Text("Виберіть станцію й запустіть збір даних.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    stationStates.chunked(2).forEach { pair ->
                        TwoColumns(
                            left = { m -> ChannelGauge(pair[0].channel, pair[0], m) },
                            right = { m ->
                                if (pair.size > 1) ChannelGauge(pair[1].channel, pair[1], m)
                            }
                        )
                    }
                }
            }
        }
        item {
            SectionCard(
                title = "Редагування порогу",
                subtitle = "Слайдер змінює зону попередження для температури акумулятора, а стрілка одразу перефарбовується."
            ) {
                Text("Поріг попередження: ${warning.toInt()} °C", style = MaterialTheme.typography.labelLarge)
                Slider(value = warning, onValueChange = { warning = it }, valueRange = 25f..50f, steps = 24)
                ChannelGauge(
                    channel = temperature,
                    state = board.state(temperature.id),
                    modifier = Modifier.fillMaxWidth(0.7f),
                    limits = limits
                )
            }
        }
        item {
            SectionCard(title = "Освітленість і заряд") {
                LuxMeter(lux = board.value(SensorChannels.PHONE_LIGHT.id), advisedMode = state.monitor.advisedMode)
                BatteryView(percent = state.battery?.levelPercent, charging = state.battery?.charging ?: false)
            }
        }
        item { LevelSection(state.motion, onCalibrate = { viewModel.calibrateLevel() }, onReset = { viewModel.resetCalibration() }) }
        item {
            SectionCard(title = "Компас") {
                CompassView(azimuthDeg = state.motion.orientation?.azimuthDeg)
            }
        }
        item {
            SectionCard(title = "Усі канали", subtitle = "Найгірший стан: ${board.worstStatus.title}") {
                board.states.values.forEach { ChannelRow(it) }
            }
        }
    }
}
