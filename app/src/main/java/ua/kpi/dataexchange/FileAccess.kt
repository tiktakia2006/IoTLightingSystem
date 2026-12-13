package ua.kpi.dataexchange

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

sealed interface FileResult<out T> {
    data class Ok<out T>(val value: T) : FileResult<T>
    data class Error(val message: String) : FileResult<Nothing>
}

object TextDecoding {
    private val windows1251: Charset = Charset.forName("windows-1251")

    fun decode(bytes: ByteArray): String {
        val strict = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        val text = try {
            strict.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (e: CharacterCodingException) {
            String(bytes, windows1251)
        }
        return text.removePrefix("\uFEFF")
    }
}

object FileAccess {
    const val MAX_TEXT_BYTES = 2 * 1024 * 1024
    const val MAX_FILE_BYTES = 20 * 1024 * 1024

    fun readBytes(context: Context, uri: Uri, maxBytes: Int): FileResult<ByteArray> {
        return try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return FileResult.Error("Не вдалося відкрити файл")
            stream.use { input ->
                val output = ByteArrayOutputStream()
                val chunk = ByteArray(8 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(chunk)
                    if (read < 0) break
                    total += read
                    if (total > maxBytes) {
                        return FileResult.Error("Файл завеликий: дозволено до ${maxBytes / (1024 * 1024)} МБ")
                    }
                    output.write(chunk, 0, read)
                }
                FileResult.Ok(output.toByteArray())
            }
        } catch (e: FileNotFoundException) {
            FileResult.Error("Файл не знайдено")
        } catch (e: SecurityException) {
            FileResult.Error("Немає доступу до файлу")
        } catch (e: IOException) {
            FileResult.Error("Помилка читання файлу")
        } catch (e: Exception) {
            FileResult.Error("Не вдалося прочитати файл")
        }
    }

    fun readText(context: Context, uri: Uri, maxBytes: Int = MAX_TEXT_BYTES): FileResult<String> =
        when (val bytes = readBytes(context, uri, maxBytes)) {
            is FileResult.Ok -> FileResult.Ok(TextDecoding.decode(bytes.value))
            is FileResult.Error -> bytes
        }

    fun writeText(context: Context, uri: Uri, text: String, withBom: Boolean = false): FileResult<Unit> {
        return try {
            val stream = context.contentResolver.openOutputStream(uri, "wt")
                ?: return FileResult.Error("Не вдалося відкрити файл для запису")
            stream.use { output ->
                if (withBom) output.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
                output.write(text.toByteArray(Charsets.UTF_8))
            }
            FileResult.Ok(Unit)
        } catch (e: FileNotFoundException) {
            FileResult.Error("Файл не знайдено")
        } catch (e: SecurityException) {
            FileResult.Error("Немає доступу до файлу")
        } catch (e: IOException) {
            FileResult.Error("Помилка запису файлу")
        } catch (e: Exception) {
            FileResult.Error("Не вдалося записати файл")
        }
    }

    fun copyFile(context: Context, source: File, target: Uri): FileResult<Unit> {
        return try {
            val stream = context.contentResolver.openOutputStream(target, "wt")
                ?: return FileResult.Error("Не вдалося відкрити файл для запису")
            stream.use { output -> source.inputStream().use { input -> input.copyTo(output) } }
            FileResult.Ok(Unit)
        } catch (e: FileNotFoundException) {
            FileResult.Error("Файл не знайдено")
        } catch (e: SecurityException) {
            FileResult.Error("Немає доступу до файлу")
        } catch (e: IOException) {
            FileResult.Error("Помилка запису файлу")
        } catch (e: Exception) {
            FileResult.Error("Не вдалося скопіювати файл")
        }
    }

    fun displayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (column >= 0 && cursor.moveToFirst()) cursor.getString(column) else null
            }
        } catch (e: Exception) {
            null
        }
    }
}
