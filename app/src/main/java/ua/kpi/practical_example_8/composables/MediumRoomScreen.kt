package ua.kpi.practical_example_8.composables

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.practical_example_6.forms.Zones
import ua.kpi.practical_example_7.util.fmt
import ua.kpi.practical_example_8.viewmodel.RoomLampsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediumRoomScreen(viewModel: RoomLampsViewModel = viewModel()) {
    val lamps by viewModel.filtered.collectAsStateWithLifecycle()
    val zone by viewModel.selectedZone.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(text = "Room: CRUD і фільтр за зоною", style = MaterialTheme.typography.titleLarge)

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = zone == null,
                onClick = { viewModel.selectZone(null) },
                label = { Text("Усі") }
            )
            Zones.names.forEach { name ->
                FilterChip(
                    selected = zone == name,
                    onClick = { viewModel.selectZone(name) },
                    label = { Text(name) }
                )
            }
        }

        Button(onClick = { viewModel.addSample() }) {
            Text("Додати світильник")
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(lamps, key = { it.id }) { lamp ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = lamp.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${lamp.zone} · ${lamp.brightnessPercent} % · ${lamp.currentPowerW.fmt()} Вт",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        TextButton(onClick = { viewModel.brighter(lamp) }) {
                            Text("+10 %")
                        }
                        IconButton(onClick = { viewModel.delete(lamp) }) {
                            Icon(imageVector = Icons.Filled.Delete, contentDescription = "Видалити")
                        }
                    }
                }
            }
        }
    }
}
