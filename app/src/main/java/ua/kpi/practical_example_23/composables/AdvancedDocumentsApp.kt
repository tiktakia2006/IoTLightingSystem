package ua.kpi.practical_example_23.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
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
import ua.kpi.attachments.AttachmentKind
import ua.kpi.attachments.FileTypes
import ua.kpi.common.Sharing
import ua.kpi.common.ui.ChoiceChips
import ua.kpi.common.ui.StatRow
import ua.kpi.practical_example_23.di.Lab23Graph
import ua.kpi.practical_example_23.viewmodel.AttachmentFilter
import ua.kpi.practical_example_23.viewmodel.AttachmentsViewModel
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.ui.SectionCard

@Composable
fun AdvancedDocumentsApp() {
    val context = LocalContext.current
    val viewModel: AttachmentsViewModel = viewModel(
        key = "lab23-advanced",
        factory = ViewModelBuilderFactory { Lab23Graph.attachments(context.applicationContext) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refresh() }
    val capture = rememberPhotoCapture(viewModel)
    val gallery = rememberGalleryPicker(viewModel)
    val documents = rememberDocumentPicker(viewModel)
    var opened by remember { mutableStateOf<Attachment?>(null) }

    fun open(attachment: Attachment) {
        if (attachment.kind == AttachmentKind.PHOTO) {
            opened = attachment
        } else if (!Sharing.viewFile(context, viewModel.fileOf(attachment), attachment.mimeType)) {
            viewModel.showMessage("Немає застосунку, який може відкрити цей файл")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard(
                title = "Станція",
                subtitle = "Вкладення зберігаються у приватній папці застосунку й прив'язані до станції: ${state.selectedStation?.name ?: "станцій немає"}"
            ) {
                StationPicker(state = state, onSelect = { viewModel.select(it) })
            }
        }
        item {
            SectionCard(
                title = "Додати",
                subtitle = "Камера й галерея стискають фото. Документи вибираються системним вибором файлів; виконувані файли блокуються"
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(onClick = capture, modifier = Modifier.testTag("docs_capture")) { Text("Камера") }
                    OutlinedButton(onClick = gallery, modifier = Modifier.testTag("docs_gallery")) { Text("Галерея") }
                    OutlinedButton(onClick = documents, modifier = Modifier.testTag("docs_document")) { Text("Документ") }
                }
                if (state.message.isNotEmpty()) {
                    Text(state.message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("docs_message"))
                }
            }
        }
        item {
            SectionCard(
                title = "Сховище",
                subtitle = "Ліміт файлу ${FileTypes.formatSize(state.limits.maxFileBytes)}, усього ${FileTypes.formatSize(state.limits.maxTotalBytes)}"
            ) {
                UsageBar(fraction = state.usedFraction)
                StatRow("Файлів у сховищі", state.totalCount.toString())
                StatRow(
                    "Зайнято",
                    FileTypes.formatSize(state.totalBytes) + " з " + FileTypes.formatSize(state.limits.maxTotalBytes)
                )
                state.stations.filter { (state.perStation[it.id] ?: 0) > 0 }.forEach { station ->
                    StatRow(station.code + " " + station.name, (state.perStation[station.id] ?: 0).toString())
                }
                OutlinedButton(
                    onClick = { Sharing.shareText(context, "attachments.csv", viewModel.csv()) },
                    enabled = state.totalCount > 0,
                    modifier = Modifier.testTag("docs_export")
                ) { Text("Поділитися списком (CSV)") }
            }
        }
        item {
            SectionCard(
                title = "Файли станції",
                subtitle = "Показано: ${state.items.size}"
            ) {
                ChoiceChips(
                    options = AttachmentFilter.values().toList(),
                    selected = state.filter,
                    label = { it.title },
                    onSelect = { viewModel.setFilter(it) },
                    tagPrefix = "docs_filter_"
                )
                if (state.items.isEmpty()) {
                    Text("Файлів немає", style = MaterialTheme.typography.bodyMedium)
                }
                state.items.forEach { attachment ->
                    AttachmentRow(
                        attachment = attachment,
                        onOpen = { open(attachment) },
                        onShare = {
                            Sharing.shareFile(context, viewModel.fileOf(attachment), attachment.mimeType, attachment.displayName)
                        },
                        onDelete = { viewModel.delete(attachment.id) }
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
