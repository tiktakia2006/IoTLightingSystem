package ua.kpi.practical_example_14.composables

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ua.kpi.stations.model.GeoPoint
import ua.kpi.stations.model.CoordinateParser
import ua.kpi.stations.model.CoordinateInput
import ua.kpi.practical_example_12.error.ErrorPresenter
import ua.kpi.practical_example_14.viewmodel.ListEvent
import ua.kpi.practical_example_7.util.fmt
import ua.kpi.stations.data.KyivDistricts
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.model.StationType

@Composable
fun ListEventEffect(event: ListEvent?, host: SnackbarHostState, onShown: (Long) -> Unit) {
    LaunchedEffect(event?.id) {
        val current = event ?: return@LaunchedEffect
        val error = current.error
        val text = if (error != null) ErrorPresenter.snackbarText(error, null) else current.text
        host.showSnackbar(message = text)
        onShown(current.id)
    }
}

@Composable
fun DistrictHeader(district: String, stations: List<LightingStation>, modifier: Modifier = Modifier) {
    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primaryContainer) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(district, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            val power = stations.sumOf { it.currentPowerKw }
            Text(
                "${stations.size} шт. · ${power.fmt()} кВт",
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddStationDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, district: String, type: StationType, lamps: Int, powerKw: Double, location: GeoPoint?) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var lamps by rememberSaveable { mutableStateOf("12") }
    var power by rememberSaveable { mutableStateOf("3,0") }
    var district by rememberSaveable { mutableStateOf(KyivDistricts.names.first()) }
    var type by rememberSaveable { mutableStateOf(StationType.STREET) }
    var latitude by rememberSaveable { mutableStateOf("") }
    var longitude by rememberSaveable { mutableStateOf("") }

    val coordinates = CoordinateParser.parse(latitude, longitude)
    val lampsValue = lamps.trim().toIntOrNull()
    val powerValue = power.trim().replace(',', '.').toDoubleOrNull()
    val nameValid = name.trim().length >= 2
    val valid = nameValid && lampsValue != null && lampsValue > 0 && powerValue != null && powerValue > 0.0 &&
        coordinates !is CoordinateInput.Invalid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Нова станція") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Назва") },
                    singleLine = true,
                    isError = name.isNotEmpty() && !nameValid,
                    supportingText = { if (name.isNotEmpty() && !nameValid) Text("Щонайменше 2 символи") }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = lamps,
                        onValueChange = { lamps = it },
                        label = { Text("Світильників") },
                        singleLine = true,
                        isError = lampsValue == null || lampsValue <= 0,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = power,
                        onValueChange = { power = it },
                        label = { Text("кВт") },
                        singleLine = true,
                        isError = powerValue == null || powerValue <= 0.0,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = latitude,
                        onValueChange = { latitude = it },
                        label = { Text("Широта") },
                        singleLine = true,
                        isError = coordinates is CoordinateInput.Invalid,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = longitude,
                        onValueChange = { longitude = it },
                        label = { Text("Довгота") },
                        singleLine = true,
                        isError = coordinates is CoordinateInput.Invalid,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = (coordinates as? CoordinateInput.Invalid)?.message
                        ?: "Координати необов'язкові: без них станцію буде поставлено біля центру району",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (coordinates is CoordinateInput.Invalid) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Text("Район", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    KyivDistricts.names.forEach { option ->
                        FilterChip(
                            selected = district == option,
                            onClick = { district = option },
                            label = { Text(option) }
                        )
                    }
                }
                Text("Тип", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StationType.values().forEach { option ->
                        FilterChip(
                            selected = type == option,
                            onClick = { type = option },
                            label = { Text(option.title) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    onConfirm(
                        name,
                        district,
                        type,
                        lampsValue ?: 0,
                        powerValue ?: 0.0,
                        (coordinates as? CoordinateInput.Valid)?.point
                    )
                }
            ) { Text("Додати") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Скасувати") } }
    )
}
