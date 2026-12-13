package ua.kpi.practical_example_6.composables

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ua.kpi.practical_example_6.forms.LampFormErrors
import ua.kpi.practical_example_6.forms.LampFormValidator
import ua.kpi.practical_example_6.forms.ValidatedTextField

@Composable
fun MediumFormScreen() {
    var name by rememberSaveable { mutableStateOf("") }
    var power by rememberSaveable { mutableStateOf("") }
    var brightness by rememberSaveable { mutableStateOf("") }
    var hours by rememberSaveable { mutableStateOf("") }
    var errors by remember { mutableStateOf(LampFormErrors()) }
    var result by rememberSaveable { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(text = "Перевірка введених даних", style = MaterialTheme.typography.titleLarge)

        ValidatedTextField(
            value = name,
            onValueChange = { name = it },
            label = "Назва світильника",
            placeholder = "Наприклад, Торшер",
            hint = "Від 2 до 30 символів",
            error = errors.name
        )
        ValidatedTextField(
            value = power,
            onValueChange = { power = it },
            label = "Номінальна потужність, Вт",
            placeholder = "60",
            hint = "Від 1 до 1000 Вт",
            keyboardType = KeyboardType.Decimal,
            error = errors.power
        )
        ValidatedTextField(
            value = brightness,
            onValueChange = { brightness = it },
            label = "Яскравість, %",
            placeholder = "50",
            hint = "Ціле число від 0 до 100",
            keyboardType = KeyboardType.Number,
            error = errors.brightness
        )
        ValidatedTextField(
            value = hours,
            onValueChange = { hours = it },
            label = "Години роботи на добу",
            placeholder = "6",
            hint = "Від 0 до 24 годин",
            keyboardType = KeyboardType.Decimal,
            error = errors.hours
        )

        Button(
            onClick = {
                errors = LampFormErrors(
                    name = LampFormValidator.validateName(name),
                    power = LampFormValidator.validatePower(power),
                    brightness = LampFormValidator.validateBrightness(brightness),
                    hours = LampFormValidator.validateHours(hours)
                )
                result = if (errors.hasErrors) null else "Дані коректні: «${name.trim()}» збережено"
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Перевірити й зберегти")
        }

        result?.let {
            Text(text = it, color = MaterialTheme.colorScheme.primary)
        }
    }
}
