package ua.kpi.practical_example_23.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.attachments.FileTypes
import ua.kpi.common.Sharing
import ua.kpi.common.ui.StatRow
import ua.kpi.practical_example_23.di.Lab23Graph
import ua.kpi.practical_example_23.viewmodel.AttachmentsViewModel
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.ui.SectionCard

@Composable
fun BasicPhotoScreen() {
    val context = LocalContext.current
    val viewModel: AttachmentsViewModel = viewModel(
        key = "lab23-basic",
        factory = ViewModelBuilderFactory { Lab23Graph.attachments(context.applicationContext) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refresh() }
    val capture = rememberPhotoCapture(viewModel)
    val latest = state.photos.firstOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard(
                title = "Станція",
                subtitle = "Фото прив'язується до обраної станції: ${state.selectedStation?.name ?: "станцій немає"}"
            ) {
                StationPicker(state = state, onSelect = { viewModel.select(it) })
            }
        }
        item {
            SectionCard(
                title = "Фото станції",
                subtitle = "Знімок робить системна камера, тому дозвіл на камеру не потрібен. Фото стискається до 1600 пікселів"
            ) {
                Button(onClick = capture, modifier = Modifier.testTag("photo_capture")) {
                    Text("Зробити фото")
                }
                if (state.message.isNotEmpty()) {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.testTag("photo_message")
                    )
                }
                if (latest == null) {
                    Text("Для цієї станції ще немає фотографій", style = MaterialTheme.typography.bodyMedium)
                } else {
                    AttachmentImage(
                        file = viewModel.fileOf(latest),
                        maxSidePx = 1024,
                        description = latest.displayName,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    StatRow("Файл", latest.displayName)
                    StatRow("Розмір", FileTypes.formatSize(latest.sizeBytes))
                    StatRow("Додано", formatAttachmentDate(latest.addedAtMs))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { Sharing.shareFile(context, viewModel.fileOf(latest), latest.mimeType, latest.displayName) }) {
                            Text("Поділитися")
                        }
                        OutlinedButton(onClick = { viewModel.delete(latest.id) }) {
                            Text("Видалити")
                        }
                    }
                }
            }
        }
    }
}
