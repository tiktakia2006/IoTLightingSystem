package ua.kpi.practical_example_7.composables

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.practical_example_7.repository.InMemoryLampRepository
import ua.kpi.practical_example_7.viewmodel.LightingViewModel
import ua.kpi.practical_example_7.viewmodel.LightingViewModelFactory

@Composable
fun AdvancedMvvmScreen() {
    val viewModel: LightingViewModel = viewModel(
        factory = LightingViewModelFactory { InMemoryLampRepository() }
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    MessageEffect(state.message, snackbarHostState) { viewModel.messageShown() }

    Box(modifier = Modifier.fillMaxSize()) {
        DashboardScreen(viewModel)
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}
