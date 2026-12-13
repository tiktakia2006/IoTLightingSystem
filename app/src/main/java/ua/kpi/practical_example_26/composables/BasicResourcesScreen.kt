package ua.kpi.practical_example_26.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.common.ui.LabeledSwitch
import ua.kpi.practical_example_26.di.Lab26Graph
import ua.kpi.practical_example_26.viewmodel.ResourceViewModel
import ua.kpi.sensors.ui.SensorLifecycleEffect
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.ui.MessageCard
import ua.kpi.stations.ui.SectionCard

@Composable
fun BasicResourcesScreen() {
    val context = LocalContext.current
    val viewModel: ResourceViewModel = viewModel(
        key = "lab26-basic",
        factory = ViewModelBuilderFactory { Lab26Graph.resources(context.applicationContext) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val error = state.error
    SensorLifecycleEffect(onForeground = { viewModel.onForeground() }, onBackground = { viewModel.onBackground() })

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard(
                title = "Ресурси пристрою",
                subtitle = "Процесор і пам'ять самого застосунку, батарея та мережа. Вимірювання зупиняються, коли екран не видно"
            ) {
                LabeledSwitch(
                    label = "Моніторинг",
                    checked = state.running,
                    onCheckedChange = { if (it) viewModel.start() else viewModel.stop() },
                    tag = "res_running"
                )
                LabeledSwitch(
                    label = "Симуляція навантаження",
                    checked = state.simulation,
                    onCheckedChange = { viewModel.setSimulation(it) },
                    tag = "res_simulation"
                )
            }
        }
        if (error != null) {
            item {
                MessageCard(text = error, isError = true)
            }
        }
        item {
            SectionCard(title = "Процесор і пам'ять", subtitle = "Найгірший стан: " + state.worst.title) {
                ResourceGauges(snapshot = state.latest)
            }
        }
        item {
            SectionCard(title = "Деталі") {
                ResourceDetails(snapshot = state.latest)
                Text(
                    text = "Вимірювань: " + state.history.size,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
