package ua.kpi.practical_example_23.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.attachments.Attachment
import ua.kpi.common.Sharing
import ua.kpi.practical_example_23.di.Lab23Graph
import ua.kpi.practical_example_23.viewmodel.AttachmentsViewModel
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.ui.SectionCard

@Composable
fun MediumGalleryScreen() {
    val context = LocalContext.current
    val viewModel: AttachmentsViewModel = viewModel(
        key = "lab23-medium",
        factory = ViewModelBuilderFactory { Lab23Graph.attachments(context.applicationContext) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refresh() }
    val capture = rememberPhotoCapture(viewModel)
    val gallery = rememberGalleryPicker(viewModel)
    var opened by remember { mutableStateOf<Attachment?>(null) }
    val photos = state.photos

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard(
                title = "Станція",
                subtitle = "Станція: ${state.selectedStation?.name ?: "не обрано"}. Фотографій: ${photos.size}"
            ) {
                StationPicker(state = state, onSelect = { viewModel.select(it) })
            }
        }
        item {
            SectionCard(
                title = "Додати фото",
                subtitle = "Галерея відкривається через системний вибір фото: дозвіл на сховище не потрібен. За раз можна обрати до 5 знімків"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = capture, modifier = Modifier.testTag("gallery_capture")) { Text("Камера") }
                    OutlinedButton(onClick = gallery, modifier = Modifier.testTag("gallery_pick")) { Text("Галерея") }
                }
                if (state.message.isNotEmpty()) {
                    Text(state.message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("gallery_message"))
                }
            }
        }
        item {
            SectionCard(title = "Фотогалерея", subtitle = "Торкніться знімка, щоб відкрити його") {
                if (photos.isEmpty()) {
                    Text("Фотографій ще немає", style = MaterialTheme.typography.bodyMedium)
                } else {
                    PhotoGrid(
                        photos = photos,
                        fileOf = { viewModel.fileOf(it) },
                        onOpen = { opened = it }
                    )
                }
            }
        }
    }

    val current = opened
    if (current != null) {
        PhotoPreviewDialog(
            photo = current,
            file = viewModel.fileOf(current),
            onDismiss = { opened = null },
            onShare = { Sharing.shareFile(context, viewModel.fileOf(current), current.mimeType, current.displayName) },
            onDelete = {
                viewModel.delete(current.id)
                opened = null
            }
        )
    }
}
