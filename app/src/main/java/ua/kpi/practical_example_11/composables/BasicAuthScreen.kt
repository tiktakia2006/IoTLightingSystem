package ua.kpi.practical_example_11.composables

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.practical_example_11.auth.UserInfo
import ua.kpi.practical_example_11.di.Lab11Graph
import ua.kpi.practical_example_11.viewmodel.AuthViewModel
import ua.kpi.practical_example_11.viewmodel.AuthViewModelFactory

@Composable
fun BasicAuthScreen() {
    val application = LocalContext.current.applicationContext as Application
    val viewModel: AuthViewModel = viewModel(
        key = "lab11-basic",
        factory = AuthViewModelFactory { Lab11Graph.authViewModel(application) }
    )
    AuthGate(viewModel) { user -> TokenScreen(viewModel, user) }
}

@Composable
private fun TokenScreen(viewModel: AuthViewModel, user: UserInfo) {
    val message by viewModel.message.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("JWT-автентифікація", style = MaterialTheme.typography.titleLarge)
        SessionCard(user = user, viewModel = viewModel)
        message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }

        val token = viewModel.accessToken()
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Токен доступу", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = token?.let { shorten(it) } ?: "-",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                )
                Text("Корисне навантаження (payload)", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = viewModel.prettyPayload() ?: "-",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
        }

        Button(onClick = { viewModel.logout() }, modifier = Modifier.fillMaxWidth()) {
            Text("Вийти")
        }
    }
}

private fun shorten(token: String): String {
    val parts = token.split('.')
    if (parts.size != 3) return token
    return "${parts[0].take(14)}…\n${parts[1].take(18)}…\n${parts[2].take(14)}…"
}
