package ua.kpi.practical_example_7.composables

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.practical_example_7.model.LightingUiState
import ua.kpi.practical_example_7.util.fmt
import ua.kpi.practical_example_7.viewmodel.LightingViewModel

@Composable
fun DashboardScreen(viewModel: LightingViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SummaryCard(state) }
        item { ModeRow(onMode = { viewModel.applyMode(it) }) }
        items(state.lamps, key = { it.id }) { lamp ->
            LampCard(
                lamp = lamp,
                onToggle = { viewModel.toggleLamp(lamp) },
                onBrightness = { viewModel.setBrightness(lamp, it) }
            )
        }
    }
}

@Composable
fun SummaryCard(state: LightingUiState) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Стан системи", style = MaterialTheme.typography.titleMedium)
            Text("Активних світильників: ${state.activeCount} з ${state.lamps.size}")
            Text("Потужність: ${state.powerW.fmt()} Вт")
            Text("Споживання за добу: ${state.energyKwh.fmt(3)} кВт·год")
            Text("Економія від датчиків: ${state.savingsKwh.fmt(3)} кВт·год")
            Text("Вартість за добу: ${state.cost.fmt(2)} грн")
        }
    }
}

@Composable
fun ModeRow(onMode: (LightingMode) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LightingMode.values().forEach { mode ->
            FilledTonalButton(
                onClick = { onMode(mode) },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp)
            ) {
                Text(text = mode.title, maxLines = 1)
            }
        }
    }
}

@Composable
fun LampCard(
    lamp: Lamp,
    onToggle: () -> Unit,
    onBrightness: (Int) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var slider by remember(lamp.brightnessPercent) {
        mutableStateOf(lamp.brightnessPercent.toFloat())
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = lamp.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${lamp.zone} · ${lamp.mode.title}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Switch(checked = lamp.isOn, onCheckedChange = { onToggle() })
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(imageVector = Icons.Filled.Delete, contentDescription = "Видалити")
                    }
                }
            }
            Text(text = "Яскравість: ${slider.roundToInt()} % · ${lamp.currentPowerW.fmt()} Вт")
            Slider(
                value = slider,
                onValueChange = { slider = it },
                onValueChangeFinished = { onBrightness(slider.roundToInt()) },
                valueRange = 0f..100f,
                enabled = lamp.isOn
            )
        }
    }
}

@Composable
fun MessageEffect(message: String?, host: SnackbarHostState, onShown: () -> Unit) {
    LaunchedEffect(message) {
        if (message != null) {
            host.showSnackbar(message)
            onShown()
        }
    }
}
