package ua.kpi.practical_example_9.composables

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.practical_example_7.util.fmt
import ua.kpi.practical_example_9.di.Lab9Graph
import ua.kpi.practical_example_9.viewmodel.LampsViewModel
import ua.kpi.practical_example_9.viewmodel.LampsViewModelFactory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BasicRepositoryScreen() {
    val application = LocalContext.current.applicationContext as Application
    var useRoom by rememberSaveable { mutableStateOf(false) }
    val viewModel: LampsViewModel = viewModel(
        key = if (useRoom) "lab9-basic-room" else "lab9-basic-memory",
        factory = LampsViewModelFactory {
            if (useRoom) Lab9Graph.roomViewModel(application) else Lab9Graph.inMemoryViewModel()
        }
    )
    val lamps by viewModel.lamps.collectAsStateWithLifecycle()
    val event by viewModel.event.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Repository і Data Source", style = MaterialTheme.typography.titleLarge)
        Text(
            "Екран працює з репозиторієм і не знає, де лежать дані: у пам'яті чи в базі Room.",
            style = MaterialTheme.typography.bodyMedium
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !useRoom,
                onClick = { useRoom = false },
                label = { Text("Пам'ять") }
            )
            FilterChip(
                selected = useRoom,
                onClick = { useRoom = true },
                label = { Text("Room") }
            )
        }

        Text("Світильників у локальному сховищі: ${lamps.size}", style = MaterialTheme.typography.bodyLarge)

        event?.let {
            Text(
                text = it.defaultText(),
                color = if (it.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        }

        Button(onClick = { viewModel.add(sampleLamp(lamps.size)) }) {
            Text("Додати світильник")
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(lamps, key = { it.id }) { lamp ->
                Text("${lamp.name} - ${lamp.zone}, ${lamp.nominalPowerW.fmt()} Вт")
            }
        }
    }
}
