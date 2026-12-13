package ua.kpi.practical_example_11.composables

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
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.practical_example_10.composables.CallLogCard
import ua.kpi.practical_example_11.auth.UserInfo
import ua.kpi.practical_example_11.di.Lab11Graph
import ua.kpi.practical_example_11.viewmodel.AuthViewModel
import ua.kpi.practical_example_11.viewmodel.AuthViewModelFactory
import ua.kpi.practical_example_11.viewmodel.ProbeResult
import ua.kpi.practical_example_11.viewmodel.ProbeViewModel
import ua.kpi.practical_example_11.viewmodel.ProbeViewModelFactory

@Composable
fun MediumAuthScreen() {
    val application = LocalContext.current.applicationContext as Application
    val authViewModel: AuthViewModel = viewModel(
        key = "lab11-medium-auth",
        factory = AuthViewModelFactory { Lab11Graph.authViewModel(application) }
    )
    val probeViewModel: ProbeViewModel = viewModel(
        key = "lab11-medium-probe",
        factory = ProbeViewModelFactory { Lab11Graph.probeViewModel(application) }
    )
    AuthGate(authViewModel) { user -> ProbeScreen(authViewModel, probeViewModel, user) }
}

@Composable
private fun ProbeScreen(authViewModel: AuthViewModel, probeViewModel: ProbeViewModel, user: UserInfo) {
    val history by probeViewModel.history.collectAsStateWithLifecycle()
    val running by probeViewModel.running.collectAsStateWithLifecycle()
    val records by probeViewModel.callLog.records.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Захищені запити", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Перевіряємо, як сервер реагує на різні токени.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        item { SessionCard(user = user, viewModel = authViewModel) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { probeViewModel.withToken() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Із токеном")
                }
                FilledTonalButton(onClick = { probeViewModel.withoutToken() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Без токена")
                }
                FilledTonalButton(onClick = { probeViewModel.forgedToken() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Підроблений токен")
                }
                FilledTonalButton(onClick = { probeViewModel.adminOnly() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Дія лише для адміністратора")
                }
                FilledTonalButton(onClick = { probeViewModel.expiredToken() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Прострочений токен (+10 хв)")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { probeViewModel.resetServerTime() }) { Text("Скинути час сервера") }
                    OutlinedButton(onClick = { authViewModel.logout() }) { Text("Вийти") }
                }
                if (running) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
        items(history, key = { it.id }) { result -> ProbeResultCard(result) }
        item { CallLogCard(records = records, limit = 6) }
    }
}

@Composable
private fun ProbeResultCard(result: ProbeResult) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(result.title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = "${result.code ?: "-"} · ${result.summary}",
                color = if (result.success) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                }
            )
        }
    }
}
