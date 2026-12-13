package ua.kpi.practical_example_23.composables

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ua.kpi.attachments.Attachment
import ua.kpi.attachments.AttachmentKind
import ua.kpi.attachments.FileTypes
import ua.kpi.attachments.PhotoProcessor
import ua.kpi.common.ui.ChoiceChips
import ua.kpi.practical_example_23.viewmodel.AttachmentsState

private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

fun formatAttachmentDate(timestampMs: Long): String =
    Instant.ofEpochMilli(timestampMs).atZone(ZoneId.systemDefault()).format(DATE_FORMAT)

@Composable
fun StationPicker(state: AttachmentsState, onSelect: (Long) -> Unit, modifier: Modifier = Modifier) {
    val stations = state.stations.take(12)
    if (stations.isEmpty()) return
    val current = stations.firstOrNull { it.id == state.selectedStationId } ?: stations.first()
    ChoiceChips(
        options = stations,
        selected = current,
        label = { station ->
            val count = state.perStation[station.id] ?: 0
            if (count > 0) "${station.code} ($count)" else station.code
        },
        onSelect = { onSelect(it.id) },
        modifier = modifier,
        tagPrefix = "station_chip_"
    )
}

@Composable
fun AttachmentImage(
    file: File,
    maxSidePx: Int,
    description: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val bitmap by produceState<ImageBitmap?>(null, file.absolutePath, file.lastModified(), maxSidePx) {
        value = withContext(Dispatchers.IO) { PhotoProcessor.decodeFile(file, maxSidePx)?.asImageBitmap() }
    }
    val image = bitmap
    if (image != null) {
        Image(
            bitmap = image,
            contentDescription = description,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .semantics { contentDescription = description }
        )
    }
}

@Composable
fun PhotoGrid(
    photos: List<Attachment>,
    fileOf: (Attachment) -> File,
    onOpen: (Attachment) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = 3
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        photos.chunked(columns).forEach { rowItems ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                rowItems.forEach { photo ->
                    AttachmentImage(
                        file = fileOf(photo),
                        maxSidePx = 360,
                        description = photo.displayName,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpen(photo) }
                    )
                }
                repeat(columns - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun PhotoPreviewDialog(
    photo: Attachment,
    file: File,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(photo.displayName, style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AttachmentImage(
                    file = file,
                    maxSidePx = 1280,
                    description = photo.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                )
                Text(
                    text = FileTypes.formatSize(photo.sizeBytes) + " · " + formatAttachmentDate(photo.addedAtMs),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = { TextButton(onClick = onShare) { Text("Поділитися") } },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) { Text("Видалити") }
                TextButton(onClick = onDismiss) { Text("Закрити") }
            }
        }
    )
}

@Composable
fun AttachmentRow(
    attachment: Attachment,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(kindColor(attachment.kind)),
            contentAlignment = Alignment.Center
        ) {
            Text(kindBadge(attachment), style = MaterialTheme.typography.labelMedium)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(attachment.displayName, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            Text(
                text = FileTypes.formatSize(attachment.sizeBytes) + " · " + formatAttachmentDate(attachment.addedAtMs),
                style = MaterialTheme.typography.bodySmall
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Row {
                OutlinedButton(onClick = onOpen) { Text("Відкрити") }
            }
            Row {
                TextButton(onClick = onShare) { Text("Надіслати") }
                TextButton(onClick = onDelete) { Text("Видалити") }
            }
        }
    }
}

@Composable
private fun kindColor(kind: AttachmentKind) = when (kind) {
    AttachmentKind.PHOTO -> MaterialTheme.colorScheme.primaryContainer
    AttachmentKind.PDF -> MaterialTheme.colorScheme.errorContainer
    AttachmentKind.TEXT -> MaterialTheme.colorScheme.secondaryContainer
    AttachmentKind.DOCUMENT -> MaterialTheme.colorScheme.tertiaryContainer
}

private fun kindBadge(attachment: Attachment): String {
    val extension = FileTypes.extensionOf(attachment.displayName).uppercase()
    return if (extension.isEmpty()) attachment.kind.title.take(3) else extension.take(4)
}

@Composable
fun UsageBar(fraction: Float, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(10.dp)
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}
