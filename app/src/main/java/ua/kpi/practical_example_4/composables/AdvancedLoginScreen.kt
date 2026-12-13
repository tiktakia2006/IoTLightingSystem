package ua.kpi.practical_example_4.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ua.kpi.practical_example_4.forms.AuthValidator
import ua.kpi.practical_example_4.forms.FormTextField
import ua.kpi.practical_example_4.forms.FormTitle
import ua.kpi.practical_example_4.forms.PasswordField
import ua.kpi.practical_example_4.forms.ResultMessage
import ua.kpi.practical_example_4.forms.ValidationResult

@Composable
fun AdvancedLoginScreen() {
    var isRegisterMode by rememberSaveable { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<ValidationResult?>(null) }

    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var login by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        FormTitle(
            if (isRegisterMode) "Реєстрація в системі освітлення"
            else "Вхід у систему освітлення"
        )

        if (isRegisterMode) {
            FormTextField(name, { name = it }, "Ім'я")
            Spacer(modifier = Modifier.height(8.dp))
            FormTextField(email, { email = it }, "Email", KeyboardType.Email)
        } else {
            FormTextField(login, { login = it }, "Логін")
        }
        Spacer(modifier = Modifier.height(8.dp))

        PasswordField(password, { password = it }, "Пароль")

        if (isRegisterMode) {
            Spacer(modifier = Modifier.height(8.dp))
            PasswordField(confirmPassword, { confirmPassword = it }, "Підтвердження пароля")
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                scope.launch {
                    isLoading = true
                    result = null
                    delay(1200)
                    result = if (isRegisterMode) {
                        AuthValidator.validateRegistration(name, email, password, confirmPassword)
                    } else {
                        AuthValidator.validateLogin(login, password)
                    }
                    isLoading = false
                }
            },
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (isRegisterMode) "Зареєструватися" else "Увійти")
        }

        Spacer(modifier = Modifier.height(8.dp))

        TextButton(
            onClick = {
                isRegisterMode = !isRegisterMode
                result = null
            },
            enabled = !isLoading
        ) {
            Text(
                if (isRegisterMode) "Вже є акаунт? Увійти"
                else "Ще немає акаунту? Зареєструватися"
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (isLoading) {
            CircularProgressIndicator()
        } else {
            ResultMessage(result)
        }
    }
}
