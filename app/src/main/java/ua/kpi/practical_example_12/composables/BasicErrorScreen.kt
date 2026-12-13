package ua.kpi.practical_example_12.composables

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.practical_example_11.composables.AuthGate
import ua.kpi.practical_example_11.viewmodel.AuthViewModel
import ua.kpi.practical_example_11.viewmodel.AuthViewModelFactory
import ua.kpi.practical_example_12.di.Lab12Graph
import ua.kpi.practical_example_12.error.ErrorPresenter
import ua.kpi.practical_example_12.error.ErrorScenario
import ua.kpi.practical_example_12.error.ErrorScenarios
import ua.kpi.practical_example_12.viewmodel.ErrorLabViewModel
import ua.kpi.practical_example_12.viewmodel.ErrorLabViewModelFactory
import ua.kpi.practical_example_12.viewmodel.ScenarioResult

@Composable
fun BasicErrorScreen() {
    val application = LocalContext.current.applicationContext as Application
    val authViewModel: AuthViewModel = viewModel(
        key = "lab12-basic-auth",
        factory = AuthViewModelFactory { Lab12Graph.authViewModel(application) }
    )
    val labViewModel: ErrorLabViewModel = viewModel(
        key = "lab12-basic-lab",
        factory = ErrorLabViewModelFactory { Lab12Graph.errorLabViewModel(application) }
    )
    AuthGate(authViewModel) { ScenarioList(labViewModel) }
}

@Composable
private fun ScenarioList(viewModel: ErrorLabViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Помилки мережевих запитів", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Кожен сценарій викликає реальну помилку, а застосунок показує її зрозумілою мовою.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        item {
            if (state.runningId != null) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        state.result?.let { result ->
            item { ResultCard(result) }
        }
        items(ErrorScenarios.all, key = { it.id }) { scenario ->
            ScenarioCard(
                scenario = scenario,
                busy = state.runningId != null,
                onRun = { viewModel.run(scenario) }
            )
        }
    }
}

@Composable
private fun ScenarioCard(scenario: ErrorScenario, busy: Boolean, onRun: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(scenario.title, style = MaterialTheme.typography.titleMedium)
                Text(scenario.description, style = MaterialTheme.typography.bodyMedium)
            }
            Button(onClick = onRun, enabled = !busy) { Text("Перевірити") }
        }
    }
}

@Composable
private fun ResultCard(result: ScenarioResult) {
    val error = result.error
    if (error == null) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(result.scenario.title, style = MaterialTheme.typography.titleMedium)
                Text("Запит виконано без помилок за ${result.millis} мс")
            }
        }
    } else {
        val technical = "${error::class.simpleName} · HTTP ${result.code ?: "немає відповіді"} · ${result.millis} мс"
        ErrorPanel(info = ErrorPresenter.present(error), technical = technical)
    }
}
