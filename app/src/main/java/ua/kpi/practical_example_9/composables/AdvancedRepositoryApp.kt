package ua.kpi.practical_example_9.composables

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.practical_example_9.di.Lab9Graph
import ua.kpi.practical_example_9.viewmodel.LampsViewModel
import ua.kpi.practical_example_9.viewmodel.LampsViewModelFactory

@Composable
fun AdvancedRepositoryApp() {
    val application = LocalContext.current.applicationContext as Application
    val viewModel: LampsViewModel = viewModel(
        key = "lab9-advanced",
        factory = LampsViewModelFactory { Lab9Graph.roomViewModel(application) }
    )
    val logEntries by viewModel.log.entries.collectAsStateWithLifecycle()

    LampsManagementScreen(
        viewModel = viewModel,
        title = "Репозиторій освітлення",
        bottomContent = {
            item { OperationLogCard(entries = logEntries) }
        }
    )
}
