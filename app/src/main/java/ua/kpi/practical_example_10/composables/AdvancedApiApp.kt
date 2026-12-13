package ua.kpi.practical_example_10.composables

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import ua.kpi.practical_example_10.di.Lab10Graph
import ua.kpi.practical_example_10.viewmodel.ApiDemoViewModel
import ua.kpi.practical_example_10.viewmodel.ApiDemoViewModelFactory
import ua.kpi.practical_example_7.util.fmt
import ua.kpi.practical_example_9.composables.LampsManagementScreen
import ua.kpi.practical_example_9.viewmodel.LampsViewModel
import ua.kpi.practical_example_9.viewmodel.LampsViewModelFactory

@Composable
fun AdvancedApiApp() {
    val application = LocalContext.current.applicationContext as Application
    val lampsViewModel: LampsViewModel = viewModel(
        key = "lab10-advanced-lamps",
        factory = LampsViewModelFactory { Lab10Graph.lampsViewModel(application) }
    )
    val apiViewModel: ApiDemoViewModel = viewModel(
        key = "lab10-advanced-api",
        factory = ApiDemoViewModelFactory { Lab10Graph.apiDemoViewModel() }
    )
    val telemetry by apiViewModel.telemetry.collectAsStateWithLifecycle()
    val records by apiViewModel.callLog.records.collectAsStateWithLifecycle()

    LampsManagementScreen(
        viewModel = lampsViewModel,
        title = "REST API: Retrofit + Gson",
        showHubSwitch = false,
        bottomContent = {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Телеметрія", style = MaterialTheme.typography.titleMedium)
                        telemetry.telemetry?.let { data ->
                            Text("Разом: ${data.totalPowerW.fmt()} Вт")
                            data.items.forEach { item ->
                                Text(
                                    "${item.lampName}: ${item.powerW.fmt()} Вт · ${item.brightnessPercent} %",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        telemetry.error?.let { ErrorLine(it) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Button(onClick = { apiViewModel.loadTelemetry() }, enabled = !telemetry.loading) {
                                Text("Зняти телеметрію")
                            }
                        }
                    }
                }
            }
            item { CallLogCard(records = records) }
        }
    )
}
