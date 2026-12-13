package ua.kpi.practical_example_27.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.ZoneId
import ua.kpi.common.ui.StatRow
import ua.kpi.release.BuildInfoRows
import ua.kpi.stations.ui.MessageCard
import ua.kpi.stations.ui.SectionCard

@Composable
fun BasicBuildInfoScreen() {
    val viewModel = rememberReleaseViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snapshot = state.snapshot

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (snapshot.debuggable) {
            item {
                MessageCard("Це debug-збірка. У магазин потрапляє лише підписана release-збірка")
            }
        }
        item {
            SectionCard(title = "Про застосунок", subtitle = "Дані читаються з встановленого пакета") {
                BuildInfoRows.application(snapshot, ZoneId.systemDefault()).forEach { (label, value) ->
                    StatRow(label, value)
                }
            }
        }
        item {
            SectionCard(title = "Пристрій") {
                BuildInfoRows.device(snapshot).forEach { (label, value) -> StatRow(label, value) }
            }
        }
        item {
            SectionCard(
                title = "Дозволи",
                subtitle = "Небезпечні дозволи запитуються під час роботи, а не під час встановлення"
            ) {
                if (snapshot.permissions.isEmpty()) {
                    StatRow("Оголошених дозволів", "немає")
                }
                snapshot.permissions.forEach { permission ->
                    StatRow(permission.shortName, if (permission.granted) "надано" else "не надано")
                }
            }
        }
    }
}
