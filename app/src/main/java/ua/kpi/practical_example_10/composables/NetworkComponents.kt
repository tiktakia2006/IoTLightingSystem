package ua.kpi.practical_example_10.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ua.kpi.practical_example_10.network.fake.FakeLightingServer
import ua.kpi.practical_example_10.network.log.CallRecord
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.brief
import ua.kpi.practical_example_9.util.formatClock

fun CallRecord.summary(): String {
    val shortPath = path.removePrefix(FakeLightingServer.API_PREFIX)
    val status = code?.toString() ?: error ?: "-"
    val token = if (hasToken) " · з токеном" else ""
    return "${formatClock(time)} $method $shortPath → $status · $durationMs мс$token"
}

@Composable
fun CallLogCard(
    records: List<CallRecord>,
    modifier: Modifier = Modifier,
    title: String = "Інспектор запитів",
    limit: Int = 8
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (records.isEmpty()) {
                Text("Запитів ще не було", style = MaterialTheme.typography.bodyMedium)
            }
            records.take(limit).forEach { record ->
                Text(
                    text = record.summary(),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (record.isSuccessful) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                )
            }
        }
    }
}

@Composable
fun ErrorLine(error: AppError, modifier: Modifier = Modifier) {
    Text(
        text = "Помилка: ${error.brief()}",
        color = MaterialTheme.colorScheme.error,
        modifier = modifier
    )
}
