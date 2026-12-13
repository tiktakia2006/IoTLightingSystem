package ua.kpi.practical_example_7.composables

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.roundToInt
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.practical_example_7.util.fmt
import ua.kpi.practical_example_7.viewmodel.MediumLightingViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediumMvvmScreen(viewModel: MediumLightingViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val liveMode by viewModel.modeLive.observeAsState(LightingMode.DAY)
    val stateText = if (state.isOn) "увімкнено" else "вимкнено"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(text = "MVVM: StateFlow і LiveData", style = MaterialTheme.typography.titleLarge)

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Стан лампи: $stateText")
                Text("Яскравість: ${state.brightness} %")
                Text("Потужність: ${state.powerW.fmt()} Вт")
                Text("Режим (LiveData): ${liveMode.title}")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Живлення")
            Switch(checked = state.isOn, onCheckedChange = { viewModel.toggle() })
        }

        Slider(
            value = state.brightness.toFloat(),
            onValueChange = { viewModel.setBrightness(it.roundToInt()) },
            valueRange = 0f..100f
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LightingMode.values().forEach { mode ->
                FilterChip(
                    selected = liveMode == mode,
                    onClick = { viewModel.applyMode(mode) },
                    label = { Text(mode.title) }
                )
            }
        }
    }
}
