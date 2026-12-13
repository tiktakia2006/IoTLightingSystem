package ua.kpi.practical_example_8.composables

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import ua.kpi.practical_example_6.forms.LampFormState
import ua.kpi.practical_example_6.forms.LampFormValidator
import ua.kpi.practical_example_6.forms.ValidatedTextField
import ua.kpi.practical_example_6.forms.toNumberOrNull
import ua.kpi.practical_example_7.composables.LampCard
import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_7.util.fmt
import ua.kpi.practical_example_7.viewmodel.LightingViewModel
import ua.kpi.practical_example_8.viewmodel.HistoryViewModel

fun LampFormState.toLamp(): Lamp = Lamp(
    name = name.trim(),
    zone = zone,
    nominalPowerW = power.toNumberOrNull() ?: 0.0,
    brightnessPercent = brightness.trim().toIntOrNull() ?: 0,
    hoursPerDay = hours.toNumberOrNull() ?: 0.0,
    motionSensor = motionSensor
)

private val timeFormatter = DateTimeFormatter.ofPattern("dd.MM HH:mm:ss")

private fun formatTime(timestamp: Long): String =
    Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).format(timeFormatter)

@Composable
fun DevicesScreen(viewModel: LightingViewModel, onAdd: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(state.lamps, key = { it.id }) { lamp ->
                LampCard(
                    lamp = lamp,
                    onToggle = { viewModel.toggleLamp(lamp) },
                    onBrightness = { viewModel.setBrightness(lamp, it) },
                    onDelete = { viewModel.deleteLamp(lamp) }
                )
            }
        }
        FloatingActionButton(
            onClick = onAdd,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            Icon(imageVector = Icons.Filled.Add, contentDescription = "Додати світильник")
        }
    }
}

@Composable
fun EnergyScreen(viewModel: LightingViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var tariff by rememberSaveable { mutableStateOf(state.settings.tariff.fmt(2)) }
    var occupancy by rememberSaveable { mutableStateOf(state.settings.occupancyPercent.fmt(0)) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            ValidatedTextField(
                value = tariff,
                onValueChange = {
                    tariff = it
                    if (LampFormValidator.validateTariff(it) == null) {
                        viewModel.setTariff(it.toNumberOrNull() ?: 0.0)
                    }
                },
                label = "Тариф, грн/кВт·год",
                hint = "Більше 0",
                keyboardType = KeyboardType.Decimal,
                error = LampFormValidator.validateTariff(tariff)
            )
        }
        item {
            ValidatedTextField(
                value = occupancy,
                onValueChange = {
                    occupancy = it
                    if (LampFormValidator.validateOccupancy(it) == null) {
                        viewModel.setOccupancy(it.toNumberOrNull() ?: 0.0)
                    }
                },
                label = "Присутність людей, % часу",
                hint = "Від 0 до 100",
                keyboardType = KeyboardType.Decimal,
                error = LampFormValidator.validateOccupancy(occupancy)
            )
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Разом за добу", style = MaterialTheme.typography.titleMedium)
                    Text("Потужність: ${state.powerW.fmt()} Вт")
                    Text("Споживання: ${state.energyKwh.fmt(3)} кВт·год")
                    Text("Економія від датчиків: ${state.savingsKwh.fmt(3)} кВт·год")
                    Text("До сплати: ${state.cost.fmt(2)} грн")
                }
            }
        }
        items(state.items, key = { it.lamp.id }) { item ->
            Text(
                text = "${item.lamp.name}: ${item.energyKwh.fmt(3)} кВт·год · ${item.cost.fmt(2)} грн",
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

@Composable
fun HistoryScreen(viewModel: HistoryViewModel = viewModel()) {
    val records by viewModel.records.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    var confirmClear by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Статистика", style = MaterialTheme.typography.titleMedium)
                    Text("Вимірювань: ${stats.records}")
                    Text("Середня потужність: ${stats.avgPowerW.fmt()} Вт")
                    Text("Максимальна потужність: ${stats.maxPowerW.fmt()} Вт")
                    Text("Енергія: ${stats.totalEnergyKwh.fmt(3)} кВт·год")
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { viewModel.record() }) { Text("Зняти показники") }
                OutlinedButton(onClick = { confirmClear = true }) { Text("Очистити") }
            }
        }
        items(records, key = { it.id }) { record ->
            Text(
                text = "${formatTime(record.timestamp)} · ${record.lampName} · ${record.powerW.fmt()} Вт",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Очистити журнал?") },
            text = { Text("Усі записи вимірювань буде видалено.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clear()
                    confirmClear = false
                }) { Text("Очистити") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Скасувати") }
            }
        )
    }
}

@Composable
fun AboutScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Система освітлення з IoT", style = MaterialTheme.typography.headlineSmall)
        Text("Варіант 13, практична робота №2", style = MaterialTheme.typography.bodyLarge)
        Text("Провальський Тарас, ТВ-31", style = MaterialTheme.typography.bodyLarge)
        Text("Kotlin, Jetpack Compose, Navigation, MVVM, Room", style = MaterialTheme.typography.bodyLarge)
    }
}
