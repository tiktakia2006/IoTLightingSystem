package ua.kpi.practical_example_6.composables

import ua.kpi.practical_example_7.util.fmt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ua.kpi.practical_example_2.data.LightingCalculator
import ua.kpi.practical_example_6.forms.LampForm
import ua.kpi.practical_example_6.forms.LampFormState
import ua.kpi.practical_example_6.forms.toNumberOrNull

@Composable
fun AdvancedFormScreen() {
    var saved by remember { mutableStateOf<LampFormState?>(null) }
    val calculator = remember { LightingCalculator() }

    LampForm(onSubmit = { saved = it })

    saved?.let { form ->
        val power = calculator.currentPower(
            form.power.toNumberOrNull() ?: 0.0,
            form.brightness.toNumberOrNull() ?: 0.0
        )
        val energy = calculator.dailyEnergyKwh(power, form.hours.toNumberOrNull() ?: 0.0)
        val powerText = power.fmt(1)
        val energyText = energy.fmt(3)
        val sensorText = if (form.motionSensor) "є" else "немає"

        AlertDialog(
            onDismissRequest = { saved = null },
            confirmButton = {
                TextButton(onClick = { saved = null }) {
                    Text("Гаразд")
                }
            },
            title = { Text("Світильник збережено") },
            text = {
                Text(
                    "«${form.name.trim()}», ${form.zone}\n" +
                        "Потужність: $powerText Вт\n" +
                        "Споживання за добу: $energyText кВт·год\n" +
                        "Датчик руху: $sensorText"
                )
            }
        )
    }
}
