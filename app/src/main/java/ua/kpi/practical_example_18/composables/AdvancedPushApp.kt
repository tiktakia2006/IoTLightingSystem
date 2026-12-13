package ua.kpi.practical_example_18.composables

import android.app.Application
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.notifications.push.PushSamples
import ua.kpi.notifications.push.PushTopic
import ua.kpi.notifications.ui.rememberNotificationPermission
import ua.kpi.practical_example_18.di.Lab18Graph
import ua.kpi.practical_example_18.viewmodel.FeedItem
import ua.kpi.practical_example_18.viewmodel.FeedOutcome
import ua.kpi.practical_example_18.viewmodel.NotificationCenterViewModel
import ua.kpi.practical_example_9.util.formatClock
import ua.kpi.sensors.model.ThresholdStatus
import ua.kpi.sensors.ui.MonitorEventLog
import ua.kpi.sensors.ui.SensorLifecycleEffect
import ua.kpi.sensors.ui.StatusDot
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.ui.SectionCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancedPushApp() {
    val application = LocalContext.current.applicationContext as Application
    val viewModel: NotificationCenterViewModel = viewModel(
        key = "lab18-advanced",
        factory = ViewModelBuilderFactory { Lab18Graph.center(application) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val stations by viewModel.stations.collectAsStateWithLifecycle()
    val permission = rememberNotificationPermission()
    SensorLifecycleEffect(onForeground = { viewModel.onForeground() }, onBackground = { viewModel.onBackground() })
    val samples = remember(stations) { PushSamples.manual(stations) }
    val choices = remember(stations) { viewModel.stationChoices }
    var json by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { DeepLinkBanner() }
        item { NotificationPermissionCard(permission) }
        item {
            SectionCard(
                title = "Push-повідомлення",
                subtitle = "Симульований шлюз працює як FCM: пристрій має токен, підписується на теми й отримує data-повідомлення."
            ) {
                Text("Токен пристрою:", style = MaterialTheme.typography.labelMedium)
                Text(state.token, style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { viewModel.rotateToken() }) { Text("Оновити токен") }
                Text("Теми підписки", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PushTopic.values().forEach { topic ->
                        FilterChip(
                            selected = topic in state.topics,
                            onClick = { viewModel.setTopic(topic, topic !in state.topics) },
                            label = { Text(topic.title) }
                        )
                    }
                }
                ToggleRow("Показувати системне сповіщення, поки застосунок відкрито", state.showSystemWhenOpen) {
                    viewModel.setShowSystemWhenOpen(it)
                }
            }
        }
        item {
            SectionCard(title = "Потік повідомлень", subtitle = "Шлюз надсилає тестові повідомлення за станом станцій.") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = { viewModel.startFeed() }, enabled = !state.feedRunning) { Text("Запустити") }
                    OutlinedButton(onClick = { viewModel.stopFeed() }, enabled = state.feedRunning) { Text("Зупинити") }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Раз на:")
                    FEED_INTERVALS.forEach { interval ->
                        FilterChip(
                            selected = state.feedIntervalMs == interval,
                            onClick = { viewModel.setFeedInterval(interval) },
                            label = { Text("${interval / 1000} с") }
                        )
                    }
                }
            }
        }
        item {
            SectionCard(title = "Надіслати власний JSON", subtitle = "Поля: topic, title, body, stationId, priority.") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    samples.forEach { sample ->
                        OutlinedButton(onClick = { json = sample.json }) { Text(sample.title) }
                    }
                }
                OutlinedTextField(
                    value = json,
                    onValueChange = { json = it },
                    label = { Text("JSON повідомлення") },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(onClick = { viewModel.sendPush(json) }, enabled = json.isNotBlank()) { Text("Надіслати push") }
            }
        }
        item { Text("Отримані повідомлення (${state.feed.size})", style = MaterialTheme.typography.titleMedium) }
        if (state.feed.isEmpty()) {
            item { Text("Поки порожньо. Запустіть потік або надішліть приклад.", style = MaterialTheme.typography.bodySmall) }
        }
        items(state.feed, key = { it.id }) { FeedRow(it) }
        item {
            SectionCard(
                title = "Сповіщення за датчиками",
                subtitle = "Небезпечні показники датчиків перетворюються на сповіщення з обмеженням частоти (не частіше ніж раз на 30 с для одного датчика). Працює, поки застосунок відкрито."
            ) {
                ToggleRow("Стежити за датчиками", state.bridge.running) { viewModel.setBridge(it) }
                ToggleRow("Симуляція датчиків", state.bridge.useSimulation) { viewModel.setBridgeSimulation(it) }
                Text("Станція для спостереження", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.bridge.stationId == null,
                        onClick = { viewModel.setBridgeStation(null) },
                        label = { Text("Без станції") }
                    )
                    choices.forEach { station ->
                        FilterChip(
                            selected = state.bridge.stationId == station.id,
                            onClick = { viewModel.setBridgeStation(station.id) },
                            label = { Text(station.code) }
                        )
                    }
                }
                Text("Найгірший стан: ${state.bridge.board.worstStatus.title}", style = MaterialTheme.typography.bodyMedium)
            }
        }
        item {
            SectionCard(
                title = "Зміна стану станцій",
                subtitle = "Коли станція переходить в інший стан, застосунок надсилає сповіщення. Стан станції можна змінити й у практичній роботі 14."
            ) {
                ToggleRow("Повідомляти про зміну стану", state.watchRunning) { viewModel.setStatusWatch(it) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { viewModel.simulateFault() }, enabled = state.faultStationId == null) {
                        Text("Змоделювати збій")
                    }
                    OutlinedButton(onClick = { viewModel.restoreStation() }, enabled = state.faultStationId != null) {
                        Text("Відновити станцію")
                    }
                }
                val faulty = stations.firstOrNull { it.id == state.faultStationId }
                if (faulty != null) {
                    Text("Збій змодельовано на станції ${faulty.code}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item { MonitorEventLog(events = state.bridge.events, onClear = { viewModel.clearBridgeEvents() }) }
        if (state.mutes.isNotEmpty()) {
            item {
                SectionCard(title = "Вимкнені сповіщення", subtitle = "Кнопка «Вимкнути на 30 хв» у сповіщенні додає запис сюди.") {
                    state.mutes.forEach { (key, until) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("$key до ${formatClock(until)}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            OutlinedButton(onClick = { viewModel.unmute(key) }) { Text("Увімкнути") }
                        }
                    }
                }
            }
        }
        item { NotificationLogCard(items = state.log, onClear = { viewModel.clearLog() }) }
    }
}

@Composable
private fun FeedRow(item: FeedItem) {
    SectionCard(title = item.title) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val level = when (item.outcome) {
                FeedOutcome.POSTED, FeedOutcome.IN_APP -> ThresholdStatus.NORMAL
                FeedOutcome.FILTERED, FeedOutcome.SUPPRESSED -> ThresholdStatus.WARNING
                FeedOutcome.INVALID -> ThresholdStatus.CRITICAL
            }
            StatusDot(level)
            Text("${formatClock(item.timestamp)} · ${item.outcome.title}", style = MaterialTheme.typography.labelMedium)
        }
        Text(item.detail, style = MaterialTheme.typography.bodySmall)
    }
}

private val FEED_INTERVALS = listOf(3_000L, 6_000L, 10_000L)
