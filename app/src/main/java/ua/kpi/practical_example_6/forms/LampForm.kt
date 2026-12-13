package ua.kpi.practical_example_6.forms

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
fun LampForm(
    initial: LampFormState = LampFormState(),
    submitLabel: String = "Додати світильник",
    onSubmit: (LampFormState) -> Unit
) {
    var form by remember(initial) { mutableStateOf(initial) }
    var touched by remember { mutableStateOf(emptySet<String>()) }
    var submitted by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val errors = LampFormValidator.validate(form)

    fun shown(field: String, error: String?): String? =
        if (submitted || field in touched) error else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(text = "Новий світильник", style = MaterialTheme.typography.titleLarge)

        ValidatedTextField(
            value = form.name,
            onValueChange = {
                form = form.copy(name = it)
                touched = touched + "name"
            },
            label = "Назва світильника",
            placeholder = "Наприклад, Люстра",
            hint = "Від 2 до 30 символів",
            error = shown("name", errors.name)
        )

        ZoneDropdown(
            selected = form.zone,
            options = Zones.names,
            onSelected = {
                form = form.copy(zone = it)
                touched = touched + "zone"
            },
            error = shown("zone", errors.zone)
        )

        ValidatedTextField(
            value = form.power,
            onValueChange = {
                form = form.copy(power = it)
                touched = touched + "power"
            },
            label = "Номінальна потужність, Вт",
            placeholder = "60",
            hint = "Від 1 до 1000 Вт",
            keyboardType = KeyboardType.Decimal,
            error = shown("power", errors.power)
        )

        ValidatedTextField(
            value = form.brightness,
            onValueChange = {
                form = form.copy(brightness = it)
                touched = touched + "brightness"
            },
            label = "Яскравість, %",
            placeholder = "50",
            hint = "Ціле число від 0 до 100",
            keyboardType = KeyboardType.Number,
            error = shown("brightness", errors.brightness)
        )

        ValidatedTextField(
            value = form.hours,
            onValueChange = {
                form = form.copy(hours = it)
                touched = touched + "hours"
            },
            label = "Години роботи на добу",
            placeholder = "6",
            hint = "Від 0 до 24 годин",
            keyboardType = KeyboardType.Decimal,
            imeAction = ImeAction.Done,
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            error = shown("hours", errors.hours)
        )

        SwitchRow(
            label = "Датчик руху",
            checked = form.motionSensor,
            onCheckedChange = { form = form.copy(motionSensor = it) }
        )

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = {
                submitted = true
                if (!errors.hasErrors) onSubmit(form)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(submitLabel)
        }

        OutlinedButton(
            onClick = {
                form = initial
                touched = emptySet()
                submitted = false
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Скинути")
        }
    }
}
