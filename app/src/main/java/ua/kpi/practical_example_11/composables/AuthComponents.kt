package ua.kpi.practical_example_11.composables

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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import ua.kpi.practical_example_11.auth.SessionState
import ua.kpi.practical_example_11.auth.UserInfo
import ua.kpi.practical_example_11.viewmodel.AuthViewModel
import ua.kpi.practical_example_11.viewmodel.LoginUiState
import ua.kpi.practical_example_4.forms.FormTextField
import ua.kpi.practical_example_4.forms.FormTitle
import ua.kpi.practical_example_4.forms.PasswordField

@Composable
fun LoginScreen(
    state: LoginUiState,
    onLogin: (String, String) -> Unit,
    modifier: Modifier = Modifier,
    notice: String? = null
) {
    var username by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FormTitle("Вхід у систему освітлення")
        notice?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        FormTextField(username, { username = it }, "Логін")
        PasswordField(password, { password = it }, "Пароль")

        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (state.loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

        Button(
            onClick = { onLogin(username, password) },
            enabled = !state.loading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (state.loading) "Вхід…" else "Увійти")
        }

        Text("Тестові облікові записи", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { username = "admin"; password = "admin123" }) {
                Text("admin / admin123")
            }
            TextButton(onClick = { username = "user"; password = "user123" }) {
                Text("user / user123")
            }
        }
        Text(
            "Адміністратор може видаляти світильники, оператор - ні.",
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
fun AuthGate(viewModel: AuthViewModel, content: @Composable (UserInfo) -> Unit) {
    val session by viewModel.sessionState.collectAsStateWithLifecycle()
    val login by viewModel.loginState.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()

    when (val current = session) {
        is SessionState.SignedIn -> content(current.user)
        SessionState.SignedOut -> LoginScreen(
            state = login,
            onLogin = { user, pass -> viewModel.login(user, pass) },
            notice = notice
        )
    }
}

@Composable
fun SessionCard(
    user: UserInfo,
    viewModel: AuthViewModel,
    modifier: Modifier = Modifier
) {
    val shift by viewModel.timeShift.collectAsStateWithLifecycle()
    var secondsLeft by remember { mutableStateOf(viewModel.secondsLeft()) }

    LaunchedEffect(user.id) {
        while (true) {
            secondsLeft = viewModel.secondsLeft()
            delay(1_000)
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Сесія", style = MaterialTheme.typography.titleMedium)
            Text("Користувач: ${user.displayName} (${user.username})")
            Text("Роль: ${user.role.title}")
            val left = secondsLeft
            Text(
                if (left == null) "Токен доступу: немає" else "Токен доступу діє ще $left с"
            )
            if (shift != 0L) {
                Text("Час сервера зсунуто на ${shift / 60} хв", color = MaterialTheme.colorScheme.error)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { viewModel.refreshNow() }) { Text("Оновити токен") }
                OutlinedButton(onClick = { viewModel.advanceTime(600) }) { Text("+10 хв") }
                if (shift != 0L) {
                    TextButton(onClick = { viewModel.resetTime() }) { Text("Скинути") }
                }
            }
        }
    }
}
