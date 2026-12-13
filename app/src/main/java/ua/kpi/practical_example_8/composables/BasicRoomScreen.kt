package ua.kpi.practical_example_8.composables

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.practical_example_7.util.fmt
import ua.kpi.practical_example_8.viewmodel.RoomLampsViewModel

@Composable
fun BasicRoomScreen(viewModel: RoomLampsViewModel = viewModel()) {
    val lamps by viewModel.lamps.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(text = "Room: світильники в базі", style = MaterialTheme.typography.titleLarge)
        Text(text = "Записів у таблиці: ${lamps.size}", style = MaterialTheme.typography.bodyLarge)
        Button(onClick = { viewModel.addSample() }) {
            Text("Додати світильник")
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(lamps, key = { it.id }) { lamp ->
                Text("${lamp.name} - ${lamp.zone}, ${lamp.nominalPowerW.fmt()} Вт")
            }
        }
    }
}
