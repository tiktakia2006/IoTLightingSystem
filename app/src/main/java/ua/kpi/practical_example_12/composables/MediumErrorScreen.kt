package ua.kpi.practical_example_12.composables

import android.app.Application
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import ua.kpi.practical_example_10.network.fake.NetworkMode
import ua.kpi.practical_example_11.composables.AuthGate
import ua.kpi.practical_example_11.viewmodel.AuthViewModel
import ua.kpi.practical_example_11.viewmodel.AuthViewModelFactory
import ua.kpi.practical_example_12.di.Lab12Graph
import ua.kpi.practical_example_12.error.ErrorPresenter
import ua.kpi.practical_example_12.viewmodel.RetryDemoViewModel
import ua.kpi.practical_example_12.viewmodel.RetryDemoViewModelFactory

private val demoModes = listOf(
    NetworkMode.FLAKY,
    NetworkMode.SERVER_ERROR,
    NetworkMode.TIMEOUT,
    NetworkMode.OFFLINE
)

@Composable
fun MediumErrorScreen() {
    val application = LocalContext.current.applicationContext as Application
    val authViewModel: AuthViewModel = viewModel(
        key = "lab12-medium-auth",
        factory = AuthViewModelFactory { Lab12Graph.authViewModel(application) }
    )
    val demoViewModel: RetryDemoViewModel = viewModel(
        key = "lab12-medium-demo",
        factory = RetryDemoViewModelFactory { Lab12Graph.retryDemoViewModel(application) }
    )
    AuthGate(authViewModel) { RetryDemo(demoViewModel) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RetryDemo(viewModel: RetryDemoViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf(NetworkMode.FLAKY.name) }
    val mode = NetworkMode.valueOf(selected)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Повторні спроби", style = MaterialTheme.typography.titleLarge)
        Text(
            "Тимчасові збої варто повторювати з наростаючою паузою. Постійні помилки - ні.",
            style = MaterialTheme.typography.bodyMedium
        )

        Text("Що ламаємо", style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            demoModes.forEach { option ->
                FilterChip(
                    selected = mode == option,
                    onClick = { selected = option.name },
                    label = { Text(option.title) }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { viewModel.run(mode, useRetry = false) }, enabled = !state.running) {
                Text("Без повторів")
            }
            Button(onClick = { viewModel.run(mode, useRetry = true) }, enabled = !state.running) {
                Text("З повторами")
            }
            if (state.running) {
                FilledTonalButton(onClick = { viewModel.cancel() }) { Text("Скасувати") }
            }
        }

        if (state.running) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

        if (state.lines.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text("Хід виконання", style = MaterialTheme.typography.titleMedium)
                    state.lines.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }

        state.finalText?.let {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Text(it, modifier = Modifier.padding(16.dp))
            }
        }
        state.finalError?.let { ErrorPanel(info = ErrorPresenter.present(it)) }
    }
}
