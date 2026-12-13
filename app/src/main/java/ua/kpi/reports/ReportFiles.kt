package ua.kpi.reports

import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object ReportFiles {
    private val STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")
    private const val PREFIX = "report_"
    private const val SUFFIX = ".pdf"

    fun fileName(kind: ReportKind, timestampMs: Long, zone: ZoneId): String =
        PREFIX + kind.name.lowercase() + "_" + STAMP.withZone(zone).format(Instant.ofEpochMilli(timestampMs)) + SUFFIX

    @Synchronized
    fun uniqueFile(directory: File, name: String): File {
        val stem = name.removeSuffix(SUFFIX)
        var counter = 1
        while (counter > 0) {
            val candidateName = if (counter == 1) name else "${stem}_${counter}${SUFFIX}"
            val candidate = File(directory, candidateName)
            if (candidate.createNewFile()) return candidate
            counter = if (counter == Int.MAX_VALUE) 0 else counter + 1
        }
        throw IOException("Не вдалося зарезервувати унікальне ім'я PDF-файлу")
    }

    fun kindOf(fileName: String): ReportKind? {
        if (!fileName.startsWith(PREFIX) || !fileName.endsWith(SUFFIX)) return null
        val key = fileName.removePrefix(PREFIX).substringBefore('_')
        return ReportKind.values().firstOrNull { it.name.equals(key, ignoreCase = true) }
    }

    fun list(directory: File): List<File> {
        if (!directory.exists()) return emptyList()
        if (!directory.isDirectory) throw IOException("Каталог звітів не є папкою")
        val files = directory.listFiles { file -> file.isFile && file.name.startsWith(PREFIX) && file.name.endsWith(SUFFIX) }
            ?: throw IOException("Не вдалося прочитати каталог звітів")
        return files.sortedWith(compareByDescending<File> { it.lastModified() }.thenByDescending { it.name })
    }

    fun totalBytes(directory: File): Long = list(directory).sumOf { it.length() }

    fun clear(directory: File): Int = list(directory).count { it.delete() }
}
