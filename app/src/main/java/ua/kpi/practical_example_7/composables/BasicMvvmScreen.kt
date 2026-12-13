package ua.kpi.practical_example_7.composables

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.practical_example_7.util.fmt
import ua.kpi.practical_example_7.viewmodel.BasicLightingViewModel

@Composable
fun BasicMvvmScreen(viewModel: BasicLightingViewModel = viewModel()) {
    val stateText = if (viewModel.isOn) "увімкнено" else "вимкнено"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = "MVVM: State у ViewModel", style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(16.dp))
        Text(text = "Стан лампи: $stateText", style = MaterialTheme.typography.bodyLarge)
        Text(text = "Яскравість: ${viewModel.brightness} %", style = MaterialTheme.typography.bodyLarge)
        Text(text = "Потужність: ${viewModel.powerW.fmt()} Вт", style = MaterialTheme.typography.bodyLarge)
        Spacer(modifier = Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { viewModel.decrease() }) { Text("−10 %") }
            Button(onClick = { viewModel.increase() }) { Text("+10 %") }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Button(onClick = { viewModel.toggle() }) {
            Text(if (viewModel.isOn) "Вимкнути" else "Увімкнути")
        }
    }
}
