package ua.kpi.practical_example_23.composables

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.kpi.common.Sharing
import ua.kpi.dataexchange.FileAccess
import ua.kpi.dataexchange.FileResult
import ua.kpi.practical_example_23.viewmodel.AttachmentsViewModel

private const val GALLERY_LIMIT = 5

private suspend fun importUri(
    context: Context,
    viewModel: AttachmentsViewModel,
    uri: Uri,
    fallbackMime: String,
    readLimit: Int
) {
    try {
        val name = withContext(Dispatchers.IO) { FileAccess.displayName(context, uri) } ?: viewModel.photoName()
        val mime = context.contentResolver.getType(uri) ?: fallbackMime
        when (val read = withContext(Dispatchers.IO) { FileAccess.readBytes(context, uri, readLimit) }) {
            is FileResult.Ok -> viewModel.addFile(name, mime, read.value)
            is FileResult.Error -> viewModel.showMessage(read.message)
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        viewModel.showMessage(error.message ?: "Не вдалося імпортувати файл")
    }
}

@Composable
fun rememberPhotoCapture(viewModel: AttachmentsViewModel): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingPath by rememberSaveable { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved: Boolean ->
        val path = pendingPath
        pendingPath = null
        if (path != null) {
            val file = File(path)
            if (saved) {
                scope.launch {
                    val bytes = withContext(Dispatchers.IO) { runCatching { file.readBytes() }.getOrNull() }
                    if (bytes != null) {
                        viewModel.addFile(viewModel.photoName(), "image/jpeg", bytes)
                    } else {
                        viewModel.showMessage("Не вдалося прочитати знімок")
                    }
                    withContext(Dispatchers.IO) { file.delete() }
                }
            } else {
                scope.launch { withContext(Dispatchers.IO) { file.delete() } }
            }
        }
    }
    return {
        scope.launch {
            val file = try {
                withContext(Dispatchers.IO) {
                    val directory = File(context.cacheDir, "captures")
                    if (!directory.exists() && !directory.mkdirs()) {
                        throw java.io.IOException("Не вдалося створити папку для фото")
                    }
                    File(directory, "capture_${UUID.randomUUID()}.jpg").apply {
                        if (!createNewFile()) throw java.io.IOException("Не вдалося створити файл фото")
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                viewModel.showMessage(error.message ?: "Не вдалося підготувати файл для камери")
                return@launch
            }
            pendingPath = file.absolutePath
            try {
                launcher.launch(Sharing.uriFor(context, file))
            } catch (e: ActivityNotFoundException) {
                pendingPath = null
                withContext(Dispatchers.IO) { file.delete() }
                viewModel.showMessage("На пристрої немає застосунку камери")
            } catch (e: IllegalArgumentException) {
                pendingPath = null
                withContext(Dispatchers.IO) { file.delete() }
                viewModel.showMessage("Не вдалося підготувати файл для камери")
            } catch (e: java.io.IOException) {
                pendingPath = null
                withContext(Dispatchers.IO) { file.delete() }
                viewModel.showMessage("Не вдалося підготувати файл для камери")
            } catch (cancelled: CancellationException) {
                pendingPath = null
                withContext(Dispatchers.IO) { file.delete() }
                throw cancelled
            } catch (error: Exception) {
                pendingPath = null
                withContext(Dispatchers.IO) { file.delete() }
                viewModel.showMessage(error.message ?: "Не вдалося відкрити камеру")
            }
        }
    }
}

@Composable
fun rememberGalleryPicker(viewModel: AttachmentsViewModel): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(GALLERY_LIMIT)
    ) { uris: List<Uri> ->
        scope.launch {
            uris.forEach { uri -> importUri(context, viewModel, uri, "image/jpeg", FileAccess.MAX_FILE_BYTES) }
        }
    }
    return {
        launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
}

@Composable
fun rememberDocumentPicker(viewModel: AttachmentsViewModel): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                importUri(context, viewModel, uri, "application/octet-stream", viewModel.maxFileBytes.toInt())
            }
        }
    }
    return {
        launcher.launch(arrayOf("*/*"))
    }
}
