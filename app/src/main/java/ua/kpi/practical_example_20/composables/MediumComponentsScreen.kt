package ua.kpi.practical_example_20.composables

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import ua.kpi.practical_example_17.composables.MonitorControls
import ua.kpi.practical_example_20.di.Lab20Graph
import ua.kpi.practical_example_20.viewmodel.ComponentsViewModel
import ua.kpi.sensors.model.SensorChannels
import ua.kpi.sensors.model.ThresholdStatus
import ua.kpi.sensors.ui.SensorLifecycleEffect
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.ui.SectionCard
import ua.kpi.widgets.BatteryView
import ua.kpi.widgets.CompassView
import ua.kpi.widgets.LuxMeter
import ua.kpi.widgets.Thermometer

@Composable
fun MediumComponentsScreen() {
    val application = LocalContext.current.applicationContext as Application
    val viewModel: ComponentsViewModel = viewModel(
        key = "lab20-medium",
        factory = ViewModelBuilderFactory { Lab20Graph.components(application) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    SensorLifecycleEffect(onForeground = { viewModel.onForeground() }, onBackground = { viewModel.onBackground() })
    val board = state.monitor.board
    val temperature = SensorChannels.PHONE_TEMPERATURE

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
                title = "Панель датчиків телефону"
            )
        }
        item {
            SectionCard(title = "Акумулятор") {
                TwoColumns(
                    left = { m -> ChannelGauge(SensorChannels.PHONE_VOLTAGE, board.state(SensorChannels.PHONE_VOLTAGE.id), m) },
                    right = { m -> ChannelGauge(SensorChannels.PHONE_CURRENT, board.state(SensorChannels.PHONE_CURRENT.id), m) }
                )
                TwoColumns(
                    left = { m ->
                        Thermometer(
                            value = board.value(temperature.id),
                            min = temperature.displayMin,
                            max = temperature.displayMax,
                            title = temperature.title,
                            modifier = m,
                            status = board.state(temperature.id)?.status ?: ThresholdStatus.NORMAL
                        )
                    },
                    right = { m ->
                        Box(modifier = m) {
                            BatteryView(percent = state.battery?.levelPercent, charging = state.battery?.charging ?: false)
                        }
                    }
                )
            }
        }
        item {
            SectionCard(title = "Освітленість", subtitle = "Рекомендований режим залежить від датчика світла телефону.") {
                LuxMeter(lux = board.value(SensorChannels.PHONE_LIGHT.id), advisedMode = state.monitor.advisedMode)
                if (state.monitor.unavailable.isNotEmpty()) {
                    Text("Недоступні датчики: ${state.monitor.unavailable.joinToString(", ")}")
                }
            }
        }
        item { LevelSection(state.motion) }
        item {
            SectionCard(title = "Компас", subtitle = if (state.motion.orientationAvailable) "Вектор обертання: диск обертається за напрямом пристрою." else "Датчика орієнтації немає.") {
                CompassView(azimuthDeg = state.motion.orientation?.azimuthDeg)
            }
        }
    }
}
