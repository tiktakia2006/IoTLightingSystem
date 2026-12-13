package ua.kpi.attachments

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Locale
import java.util.UUID

data class Attachment(
    val id: String,
    val stationId: Long,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val addedAtMs: Long,
    val fileName: String
) {
    val kind: AttachmentKind
        get() = FileTypes.kindOf(mimeType, displayName)
}

data class StoreLimits(val maxFileBytes: Long, val maxTotalBytes: Long) {
    companion object {
        val DEFAULT = StoreLimits(maxFileBytes = 10L * 1024 * 1024, maxTotalBytes = 100L * 1024 * 1024)
    }
}

sealed interface AddResult {
    data class Added(val attachment: Attachment) : AddResult
    data class Rejected(val reason: String) : AddResult
}

interface AttachmentStore {
    val limits: StoreLimits
    fun list(stationId: Long? = null): List<Attachment>
    fun add(stationId: Long, displayName: String, mimeType: String, bytes: ByteArray): AddResult
    fun delete(id: String): Boolean
    fun fileOf(attachment: Attachment): File
    fun totalBytes(): Long
}

class FileAttachmentStore(
    private val root: File,
    override val limits: StoreLimits = StoreLimits.DEFAULT,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val newId: () -> String = { UUID.randomUUID().toString().replace("-", "") }
) : AttachmentStore {

    private val lock = Any()
    private val index = File(root, INDEX_NAME)
    private val items = ArrayList<Attachment>()
    private var indexNeedsBackup = false

    init {
        synchronized(lock) { load() }
    }

    override fun list(stationId: Long?): List<Attachment> = synchronized(lock) {
        items
            .filter { stationId == null || it.stationId == stationId }
            .sortedWith(compareByDescending<Attachment> { it.addedAtMs }.thenBy { it.id })
    }

    override fun totalBytes(): Long = synchronized(lock) { items.sumOf { it.sizeBytes } }

    override fun fileOf(attachment: Attachment): File = synchronized(lock) {
        require(isValidPayloadName(attachment.id, attachment.fileName)) {
            "Некоректний ідентифікатор або шлях вкладення"
        }
        require(items.any { it == attachment }) { "Вкладення не належить цьому сховищу" }
        val base = root.canonicalFile
        val result = File(base, attachment.fileName).canonicalFile
        require(result.parentFile == base) { "Шлях вкладення виходить за межі сховища" }
        result
    }

    override fun add(stationId: Long, displayName: String, mimeType: String, bytes: ByteArray): AddResult =
        synchronized(lock) {
            val name = FileTypes.sanitizeName(displayName)
            val normalizedMime = normalizeMimeType(mimeType)
            val usedBytes = items.sumOf { it.sizeBytes }
            when {
                stationId <= 0L -> AddResult.Rejected("Некоректний ідентифікатор станції")
                !FileTypes.isAllowed(normalizedMime, name) ->
                    AddResult.Rejected("Цей тип файлів не підтримується")
                bytes.isEmpty() -> AddResult.Rejected("Файл порожній")
                limits.maxFileBytes < 0L || bytes.size.toLong() > limits.maxFileBytes ->
                    AddResult.Rejected("Файл завеликий: дозволено до ${FileTypes.formatSize(limits.maxFileBytes.coerceAtLeast(0L))}")
                limits.maxTotalBytes < 0L || usedBytes > limits.maxTotalBytes - bytes.size.toLong() ->
                    AddResult.Rejected("Сховище заповнене: ліміт ${FileTypes.formatSize(limits.maxTotalBytes.coerceAtLeast(0L))}")
                else -> store(stationId, name, normalizedMime, bytes)
            }
        }

    private fun store(stationId: Long, name: String, mimeType: String, bytes: ByteArray): AddResult {
        if (!root.exists() && !root.mkdirs()) return AddResult.Rejected("Не вдалося створити папку сховища")
        if (!root.isDirectory) return AddResult.Rejected("Шлях сховища не є папкою")

        val id = newId()
        if (!ID_PATTERN.matches(id) || items.any { it.id == id }) {
            return AddResult.Rejected("Не вдалося створити унікальний ідентифікатор файлу")
        }
        val fileName = "$id.${FileTypes.extensionFor(mimeType, name)}"
        if (!isValidPayloadName(id, fileName)) {
            return AddResult.Rejected("Некоректний тип файлу")
        }
        val target = File(root, fileName)
        if (target.exists()) return AddResult.Rejected("Файл із таким ідентифікатором уже існує")

        val attachment = Attachment(
            id = id,
            stationId = stationId,
            displayName = name,
            mimeType = mimeType,
            sizeBytes = bytes.size.toLong(),
            addedAtMs = clock(),
            fileName = fileName
        )
        val temp = File(root, ".$fileName.tmp")

        return try {
            writeBytesDurably(temp, bytes)
            moveIntoPlace(temp, target)
            val updated = items + attachment
            if (!saveIndex(updated)) {
                target.delete()
                AddResult.Rejected("Не вдалося оновити індекс сховища")
            } else {
                items.clear()
                items.addAll(updated)
                AddResult.Added(attachment)
            }
        } catch (_: IOException) {
            temp.delete()
            target.delete()
            AddResult.Rejected("Не вдалося записати файл")
        } catch (_: SecurityException) {
            temp.delete()
            target.delete()
            AddResult.Rejected("Недостатньо прав для запису файлу")
        } finally {
            temp.delete()
        }
    }

    override fun delete(id: String): Boolean = synchronized(lock) {
        val position = items.indexOfFirst { it.id == id }
        if (position < 0) return@synchronized false
        val found = items[position]
        val payload = safePayloadFile(found) ?: return@synchronized false
        val tombstone = File(root, ".${found.fileName}.delete")

        if (tombstone.exists()) return@synchronized false
        if (payload.exists() && !renameInStore(payload, tombstone)) return@synchronized false

        val updated = items.toMutableList().apply { removeAt(position) }
        if (!saveIndex(updated)) {
            if (tombstone.exists()) renameInStore(tombstone, payload)
            return@synchronized false
        }

        items.clear()
        items.addAll(updated)

        if (tombstone.exists()) tombstone.delete()
        true
    }

    private fun load() {
        if (!root.exists() || !root.isDirectory) return

        val lines: List<String>
        val trustedIndex: Boolean
        if (!index.exists()) {
            lines = emptyList()

            trustedIndex = false
        } else if (!index.isFile) {
            lines = emptyList()
            trustedIndex = false
            indexNeedsBackup = true
        } else {
            val read = try {
                index.readLines(Charsets.UTF_8)
            } catch (_: IOException) {
                null
            } catch (_: SecurityException) {
                null
            }
            lines = read ?: emptyList()
            trustedIndex = read != null && read.all { it.isBlank() || parseRecord(it) != null }
            indexNeedsBackup = !trustedIndex
        }

        val parsed = lines.mapNotNull(::parseRecord)
        val referencedNames = parsed.mapTo(HashSet()) { it.fileName }
        recoverTombstones(referencedNames, trustedIndex)

        val usedIds = HashSet<String>()
        val usedNames = HashSet<String>()
        for (attachment in parsed) {
            if (!usedIds.add(attachment.id) || !usedNames.add(attachment.fileName)) continue
            val payload = safePayloadFile(attachment) ?: continue
            if (!payload.isFile || payload.length() != attachment.sizeBytes) continue
            items.add(attachment)
        }

        cleanupTemporaryFiles()

        if (trustedIndex) cleanupOrphanPayloads(items.mapTo(HashSet()) { it.fileName })
    }

    private fun parseRecord(line: String): Attachment? {
        val parts = line.split('\t')
        if (parts.size != FIELDS) return null
        val id = parts[0]
        val stationId = parts[1].toLongOrNull()?.takeIf { it > 0L } ?: return null
        val size = parts[3].toLongOrNull()?.takeIf { it > 0L } ?: return null
        val added = parts[4].toLongOrNull()?.takeIf { it >= 0L } ?: return null
        val displayName = parts[6]
        val attachment = Attachment(id, stationId, displayName, normalizeMimeType(parts[2]), size, added, parts[5])
        if (!isValidPayloadName(id, attachment.fileName)) return null
        if (displayName.isBlank() || FileTypes.sanitizeName(displayName) != displayName) return null
        return attachment
    }

    private fun recoverTombstones(referencedNames: Set<String>, trustedIndex: Boolean) {
        val tombstones = root.listFiles { _, name -> name.startsWith(".") && name.endsWith(DELETE_SUFFIX) }
            ?: return
        for (tombstone in tombstones) {
            val originalName = tombstone.name.removePrefix(".").removeSuffix(DELETE_SUFFIX)
            val id = originalName.substringBeforeLast('.', missingDelimiterValue = "")
            if (!isValidPayloadName(id, originalName)) {
                tombstone.delete()
                continue
            }
            val original = File(root, originalName)
            val shouldRestore = !trustedIndex || originalName in referencedNames
            if (shouldRestore && !original.exists()) {
                renameInStore(tombstone, original)
            } else {
                tombstone.delete()
            }
        }
    }

    private fun cleanupTemporaryFiles() {
        root.listFiles { _, name -> name.startsWith(".") && name.endsWith(".tmp") }
            ?.forEach { it.delete() }
    }

    private fun cleanupOrphanPayloads(referencedNames: Set<String>) {
        root.listFiles { _, name -> PAYLOAD_PATTERN.matches(name) && name !in referencedNames }
            ?.forEach { it.delete() }
    }

    private fun saveIndex(entries: List<Attachment>): Boolean {
        if (!root.exists() && !root.mkdirs()) return false
        if (!root.isDirectory) return false
        val existingIndexIsTrusted = isCurrentIndexTrusted()
        val backup = if ((indexNeedsBackup || !existingIndexIsTrusted) && index.exists()) {
            preserveIndex() ?: return false
        } else {
            null
        }
        val temp = File(root, ".$INDEX_NAME.${UUID.randomUUID()}.tmp")
        val text = entries.joinToString("\n") { attachment ->
            listOf(
                attachment.id,
                attachment.stationId.toString(),
                attachment.mimeType,
                attachment.sizeBytes.toString(),
                attachment.addedAtMs.toString(),
                attachment.fileName,
                attachment.displayName
            ).joinToString("\t")
        }
        var saved = false
        return try {
            writeTextDurably(temp, text)
            moveIntoPlace(temp, index)
            indexNeedsBackup = false
            saved = true
            true
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        } finally {
            temp.delete()
            if (!saved && backup != null && !index.exists()) {
                renameInStore(backup, index)
            }
        }
    }


    private fun isCurrentIndexTrusted(): Boolean {
        if (!index.exists()) return true
        if (!index.isFile) return false
        val lines = try {
            index.readLines(Charsets.UTF_8)
        } catch (_: IOException) {
            return false
        } catch (_: SecurityException) {
            return false
        }
        return lines.all { it.isBlank() || parseRecord(it) != null }
    }

    private fun preserveIndex(): File? {
        if (!index.exists()) return null
        val backup = File(root, ".$INDEX_NAME.corrupt.${System.currentTimeMillis()}.${UUID.randomUUID()}")
        return backup.takeIf { renameInStore(index, it) }
    }

    private fun safePayloadFile(attachment: Attachment): File? {
        if (!isValidPayloadName(attachment.id, attachment.fileName)) return null
        return try {
            val base = root.canonicalFile
            val payload = File(base, attachment.fileName).canonicalFile
            payload.takeIf { it.parentFile == base }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    private fun isValidPayloadName(id: String, fileName: String): Boolean {
        if (!ID_PATTERN.matches(id)) return false
        if (!fileName.startsWith("$id.")) return false
        val extension = fileName.substringAfterLast('.', missingDelimiterValue = "")
        return extension.matches(EXTENSION_PATTERN) && fileName == "$id.$extension"
    }

    private fun normalizeMimeType(value: String): String {
        val candidate = value.substringBefore(';').trim().lowercase(Locale.ROOT)
        return if (MIME_PATTERN.matches(candidate)) candidate else "application/octet-stream"
    }

    private fun writeBytesDurably(file: File, bytes: ByteArray) {
        FileOutputStream(file).use { output ->
            output.write(bytes)
            output.fd.sync()
        }
    }

    private fun writeTextDurably(file: File, text: String) = writeBytesDurably(file, text.toByteArray(Charsets.UTF_8))

    private fun moveIntoPlace(source: File, destination: File) {
        try {
            Files.move(
                source.toPath(),
                destination.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(source.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun renameInStore(source: File, destination: File): Boolean = try {
        if (destination.exists()) {
            false
        } else {
            moveIntoPlace(source, destination)
            true
        }
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        false
    }

    companion object {
        const val INDEX_NAME = "index.tsv"
        private const val FIELDS = 7
        private const val DELETE_SUFFIX = ".delete"
        private val ID_PATTERN = Regex("[A-Za-z0-9_-]{1,80}")
        private val EXTENSION_PATTERN = Regex("[A-Za-z0-9]{1,8}")
        private val MIME_PATTERN = Regex("[A-Za-z0-9!#$&^_.+-]+/[A-Za-z0-9!#$&^_.+-]+")
        private val PAYLOAD_PATTERN = Regex("[A-Za-z0-9_-]{1,80}\\.[A-Za-z0-9]{1,8}")
    }
}
