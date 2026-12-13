package ua.kpi.attachments

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class AttachmentKind(val title: String) {
    PHOTO("Фото"),
    PDF("PDF"),
    TEXT("Текст і дані"),
    DOCUMENT("Документ")
}

object FileTypes {
    private val BLOCKED_EXTENSIONS = setOf("apk", "exe", "bat", "cmd", "sh", "msi", "dll", "jar", "scr", "com", "vbs")
    private val BLOCKED_MIME = setOf(
        "application/vnd.android.package-archive",
        "application/x-msdownload",
        "application/x-sh",
        "application/x-executable",
        "application/x-dosexec"
    )
    private val TEXT_EXTENSIONS = setOf("txt", "csv", "json", "log", "md", "xml")
    private val MIME_EXTENSIONS = mapOf(
        "image/jpeg" to "jpg",
        "image/png" to "png",
        "image/webp" to "webp",
        "image/heic" to "heic",
        "application/pdf" to "pdf",
        "text/plain" to "txt",
        "text/csv" to "csv",
        "application/json" to "json",
        "application/msword" to "doc",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document" to "docx",
        "application/vnd.ms-excel" to "xls",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" to "xlsx"
    )
    private val NAME_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")

    fun extensionOf(name: String): String {
        val dot = name.lastIndexOf('.')
        if (dot < 0 || dot == name.length - 1) return ""
        return name.substring(dot + 1).lowercase()
    }

    fun kindOf(mimeType: String, name: String): AttachmentKind {
        val mime = mimeType.lowercase()
        val extension = extensionOf(name)
        return when {
            mime.startsWith("image/") -> AttachmentKind.PHOTO
            mime == "application/pdf" || extension == "pdf" -> AttachmentKind.PDF
            mime.startsWith("text/") || mime == "application/json" || extension in TEXT_EXTENSIONS -> AttachmentKind.TEXT
            else -> AttachmentKind.DOCUMENT
        }
    }

    fun isAllowed(mimeType: String, name: String): Boolean =
        mimeType.lowercase() !in BLOCKED_MIME && extensionOf(name) !in BLOCKED_EXTENSIONS

    fun extensionFor(mimeType: String, name: String): String {
        val fromName = extensionOf(name)
        if (fromName.isNotEmpty() && fromName.length <= 8 && fromName.all { it.isLetterOrDigit() }) return fromName
        return MIME_EXTENSIONS[mimeType.lowercase()] ?: "bin"
    }

    fun sanitizeName(raw: String): String {
        val lastPart = raw.substringAfterLast('/').substringAfterLast('\\')
        val cleaned = lastPart
            .filter { !it.isISOControl() && it !in "<>:\"|?*" }
            .trim()
            .trimStart('.')
        if (cleaned.isEmpty()) return "файл"
        if (cleaned.length <= MAX_NAME_LENGTH) return cleaned
        val extension = extensionOf(cleaned)
        if (extension.isEmpty() || extension.length > 8) return cleaned.take(MAX_NAME_LENGTH)
        val base = cleaned.dropLast(extension.length + 1).take(MAX_NAME_LENGTH - extension.length - 1)
        return "$base.$extension"
    }

    fun withExtension(name: String, extension: String): String {
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        return "$base.$extension"
    }

    fun timestampedName(prefix: String, extension: String, timestampMs: Long, zone: ZoneId): String =
        prefix + "_" + NAME_TIME.withZone(zone).format(Instant.ofEpochMilli(timestampMs)) + "." + extension

    fun formatSize(bytes: Long): String {
        val locale = Locale.forLanguageTag("uk-UA")
        return when {
            bytes < 1024L -> "$bytes Б"
            bytes < 1024L * 1024L -> String.format(locale, "%.1f КБ", bytes / 1024.0)
            else -> String.format(locale, "%.1f МБ", bytes / (1024.0 * 1024.0))
        }
    }

    const val MAX_NAME_LENGTH = 80
}
