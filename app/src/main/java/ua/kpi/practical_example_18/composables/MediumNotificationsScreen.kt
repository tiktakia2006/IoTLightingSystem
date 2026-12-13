package ua.kpi.practical_example_18.composables

import android.app.Application
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.notifications.model.NotificationChannelId
import ua.kpi.notifications.ui.rememberNotificationPermission
import ua.kpi.practical_example_18.di.Lab18Graph
import ua.kpi.practical_example_18.viewmodel.CustomNotification
import ua.kpi.practical_example_18.viewmodel.NotificationCenterViewModel
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.ui.SectionCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediumNotificationsScreen() {
    val application = LocalContext.current.applicationContext as Application
    val viewModel: NotificationCenterViewModel = viewModel(
        key = "lab18-medium",
        factory = ViewModelBuilderFactory { Lab18Graph.center(application) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val permission = rememberNotificationPermission()
    var channel by rememberSaveable { mutableStateOf(NotificationChannelId.INFO) }
    var title by rememberSaveable { mutableStateOf("Перевірка станції") }
    var text by rememberSaveable { mutableStateOf("ШК-12 «Лівобережна» не відповідає") }
    var expanded by rememberSaveable { mutableStateOf(true) }
    var withActions by rememberSaveable { mutableStateOf(true) }
    var grouped by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { DeepLinkBanner() }
        item { NotificationPermissionCard(permission) }
        item {
            SectionCard(title = "Конструктор сповіщення", subtitle = "Канал визначає важливість, звук і вібрацію.") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NotificationChannelId.values().forEach { option ->
                        FilterChip(selected = channel == option, onClick = { channel = option }, label = { Text(option.title) })
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Заголовок") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Текст") },
                    modifier = Modifier.fillMaxWidth()
                )
                ToggleRow("Розгорнутий текст (BigTextStyle)", expanded) { expanded = it }
                ToggleRow("Кнопки дій: прийнято, вимкнути, нагадати", withActions) { withActions = it }
                ToggleRow("Об'єднувати в групу", grouped) { grouped = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { viewModel.sendCustom(CustomNotification(channel, title, text, expanded, withActions, grouped)) }) {
                        Text("Надіслати")
                    }
                    OutlinedButton(onClick = { viewModel.sendGroupDemo() }) { Text("Група з 3") }
                }
                ResultLine(state.lastResult)
            }
        }
        item {
            SectionCard(
                title = "Заплановані нагадування",
                subtitle = "Виконуються через WorkManager і переживають закриття застосунку."
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DELAYS.forEach { (label, delayMs) ->
                        OutlinedButton(onClick = { viewModel.scheduleReminder(delayMs) }) { Text("Через $label") }
                    }
                }
                Text("Очікують: ${state.pendingReminders}")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { viewModel.cancelReminders() }) { Text("Скасувати нагадування") }
                    OutlinedButton(onClick = { viewModel.cancelAll() }) { Text("Прибрати всі сповіщення") }
                }
            }
        }
        item { NotificationLogCard(items = state.log, onClear = { viewModel.clearLog() }) }
    }
}

@Composable
internal fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private val DELAYS = listOf("10 с" to 10_000L, "1 хв" to 60_000L, "5 хв" to 300_000L)
