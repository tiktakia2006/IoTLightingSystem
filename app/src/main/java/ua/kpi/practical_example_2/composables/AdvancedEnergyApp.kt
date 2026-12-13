package ua.kpi.practical_example_2.composables

import ua.kpi.practical_example_7.util.fmt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ua.kpi.practical_example_2.data.LightingCalculator
import ua.kpi.practical_example_2.data.toDoubleOrZero

@Composable
fun AdvancedEnergyApp() {
    var nominalPower by rememberSaveable { mutableStateOf("") }
    var brightness by rememberSaveable { mutableStateOf("") }
    var hoursPerDay by rememberSaveable { mutableStateOf("") }
    var occupancy by rememberSaveable { mutableStateOf("") }
    var tariff by rememberSaveable { mutableStateOf("") }

    var power by rememberSaveable { mutableStateOf(0.0) }
    var energy by rememberSaveable { mutableStateOf(0.0) }
    var savings by rememberSaveable { mutableStateOf(0.0) }
    var cost by rememberSaveable { mutableStateOf(0.0) }

    val calculator = remember { LightingCalculator() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            "Просунутий рівень: масштабування проєкту",
            style = MaterialTheme.typography.titleMedium
        )

        TextField(nominalPower, { nominalPower = it },
            label = { Text("Номінальна потужність (Вт)") }, singleLine = true)
        TextField(brightness, { brightness = it },
            label = { Text("Яскравість (%)") }, singleLine = true)
        TextField(hoursPerDay, { hoursPerDay = it },
            label = { Text("Години роботи на добу") }, singleLine = true)
        TextField(occupancy, { occupancy = it },
            label = { Text("Присутність людей (% часу)") }, singleLine = true)
        TextField(tariff, { tariff = it },
            label = { Text("Тариф (грн/кВт·год)") }, singleLine = true)

        Button(onClick = {
            power = calculator.currentPower(
                nominalPower.toDoubleOrZero(),
                brightness.toDoubleOrZero()
            )
            energy = calculator.dailyEnergyKwh(power, hoursPerDay.toDoubleOrZero())
            savings = calculator.savingsWithMotionSensor(energy, occupancy.toDoubleOrZero())
            cost = calculator.cost(energy - savings, tariff.toDoubleOrZero())
        }) {
            Text("Розрахувати")
        }

        val resultStyle = MaterialTheme.typography.bodyLarge
        Text("Потужність: ${power.fmt(1)} Вт", style = resultStyle)
        Text("Споживання за добу: ${energy.fmt(3)} кВт·год", style = resultStyle)
        Text("Економія від датчика руху: ${savings.fmt(3)} кВт·год", style = resultStyle)
        Text("Вартість за добу: ${cost.fmt(2)} грн", style = resultStyle)
    }
}
