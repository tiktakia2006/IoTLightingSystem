package ua.kpi.practical_example_17.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ua.kpi.sensors.MonitorState
import ua.kpi.stations.ui.MessageCard
import ua.kpi.stations.ui.SectionCard

@Composable
fun MonitorControls(
    state: MonitorState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onSimulation: (Boolean) -> Unit,
    title: String = "Збір даних"
) {
    SectionCard(title = title, subtitle = "Дані з акумулятора, датчика світла й температури, а також із станцій.") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onStart, enabled = !state.running) { Text("Запустити") }
            OutlinedButton(onClick = onStop, enabled = state.running) { Text("Зупинити") }
            if (state.running) CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Симуляція датчиків (для емулятора)", modifier = Modifier.weight(1f))
            Switch(checked = state.useSimulation, onCheckedChange = onSimulation)
        }
        if (state.unavailable.isNotEmpty()) {
            Text(
                "Недоступні на цьому пристрої: ${state.unavailable.joinToString(", ")}",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
    state.errors.lastOrNull()?.let { MessageCard(text = it, isError = true) }
}
