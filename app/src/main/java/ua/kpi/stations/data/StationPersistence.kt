package ua.kpi.stations.data

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.stations.model.GeoPoint
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.model.StationStatus
import ua.kpi.stations.model.StationType

data class StoredStations(val stations: List<LightingStation>, val nextId: Long)

interface StationPersistence {
    fun load(): StoredStations?
    fun save(data: StoredStations): Boolean
}

class FileStationPersistence(private val file: File) : StationPersistence {

    private val lock = Any()
    private var unsafeExistingFile = false

    override fun load(): StoredStations? = synchronized(lock) {
        if (!file.exists()) return@synchronized null
        if (!file.isFile) {
            unsafeExistingFile = !preserveExistingFile()
            return@synchronized null
        }
        val loaded = try {
            parseFile(file.readLines(Charsets.UTF_8))
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
        if (loaded == null) unsafeExistingFile = !preserveExistingFile()
        loaded
    }

    override fun save(data: StoredStations): Boolean = synchronized(lock) {
        if (!isValid(data)) return@synchronized false

        val parent = file.absoluteFile.parentFile ?: return@synchronized false
        if (!parent.exists() && !parent.mkdirs()) return@synchronized false
        if (!parent.isDirectory) return@synchronized false
        if (unsafeExistingFile && file.exists()) return@synchronized false
        if (file.exists()) {
            if (!file.isFile) return@synchronized false
            val currentFileIsValid = try {
                parseFile(file.readLines(Charsets.UTF_8)) != null
            } catch (_: IOException) {
                false
            } catch (_: SecurityException) {
                false
            }
            if (!currentFileIsValid && !preserveExistingFile()) return@synchronized false
        }

        val temp = File(parent, ".${file.name}.${UUID.randomUUID()}.tmp")
        val text = buildString {
            append(HEADER).append('\t').append(data.nextId)
            data.stations.forEach { append('\n').append(serialize(it)) }
        }

        try {
            FileOutputStream(temp).use { output ->
                output.write(text.toByteArray(Charsets.UTF_8))
                output.fd.sync()
            }
            replaceFile(temp, file)
            true
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        } finally {
            temp.delete()
        }
    }

    private fun parseFile(lines: List<String>): StoredStations? {
        val header = lines.firstOrNull()?.split('\t') ?: return null
        if (header.size != 2 || header[0] != HEADER) return null
        val nextId = header[1].toLongOrNull()?.takeIf { it > 0L } ?: return null
        val stations = ArrayList<LightingStation>()
        val ids = HashSet<Long>()
        for (line in lines.drop(1).filter { it.isNotBlank() }) {
            val station = parse(line) ?: return null
            if (!isValid(station) || !ids.add(station.id)) return null
            stations += station
        }
        val maximumId = stations.maxOfOrNull { it.id } ?: 0L
        if (maximumId == Long.MAX_VALUE || nextId <= maximumId) return null
        return StoredStations(stations, nextId)
    }

    private fun preserveExistingFile(): Boolean {
        if (!file.exists()) return true
        val parent = file.absoluteFile.parentFile ?: return false
        if (!parent.isDirectory) return false
        val backup = File(parent, ".${file.name}.corrupt.${System.currentTimeMillis()}.${UUID.randomUUID()}")
        return try {
            Files.move(file.toPath(), backup.toPath(), StandardCopyOption.ATOMIC_MOVE)
            true
        } catch (_: AtomicMoveNotSupportedException) {
            try {
                Files.move(file.toPath(), backup.toPath())
                true
            } catch (_: IOException) {
                false
            } catch (_: SecurityException) {
                false
            }
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    private fun replaceFile(source: File, destination: File) {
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

    private fun isValid(data: StoredStations): Boolean {
        if (data.nextId <= 0L) return false
        if (data.stations.map { it.id }.toSet().size != data.stations.size) return false
        if (data.nextId <= (data.stations.maxOfOrNull { it.id } ?: 0L)) return false
        return data.stations.all(::isValid)
    }

    private fun isValid(station: LightingStation): Boolean =
        station.id > 0L &&
            station.name.isNotBlank() &&
            station.district.isNotBlank() &&
            station.lampCount > 0 &&
            station.ratedPowerKw.isFinite() && station.ratedPowerKw > 0.0 &&
            station.loadPercent in 0..100 &&
            station.lastSeenMinutesAgo >= 0 &&
            station.location.latitude.isFinite() && station.location.latitude in -90.0..90.0 &&
            station.location.longitude.isFinite() && station.location.longitude in -180.0..180.0

    private fun serialize(s: LightingStation): String = listOf(
        s.id.toString(),
        escape(s.code),
        escape(s.name),
        escape(s.district),
        escape(s.address),
        s.type.name,
        s.status.name,
        number(s.location.latitude),
        number(s.location.longitude),
        s.lampCount.toString(),
        number(s.ratedPowerKw),
        s.loadPercent.toString(),
        s.mode.name,
        s.lastSeenMinutesAgo.toString()
    ).joinToString("\t")

    private fun parse(line: String): LightingStation? {
        val p = line.split('\t')
        if (p.size != FIELDS) return null
        return try {
            LightingStation(
                id = p[0].toLong(),
                code = unescape(p[1]),
                name = unescape(p[2]),
                district = unescape(p[3]),
                address = unescape(p[4]),
                type = StationType.valueOf(p[5]),
                status = StationStatus.valueOf(p[6]),
                location = GeoPoint(p[7].toDouble(), p[8].toDouble()),
                lampCount = p[9].toInt(),
                ratedPowerKw = p[10].toDouble(),
                loadPercent = p[11].toInt(),
                mode = LightingMode.valueOf(p[12]),
                lastSeenMinutesAgo = p[13].toInt()
            )
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun number(value: Double): String = value.toString()

    private fun escape(value: String): String = buildString {
        for (c in value) {
            when (c) {
                '\\' -> append("\\\\")
                '\t' -> append("\\t")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                else -> append(c)
            }
        }
    }

    private fun unescape(value: String): String = buildString {
        var i = 0
        while (i < value.length) {
            val c = value[i]
            if (c == '\\' && i + 1 < value.length) {
                when (value[i + 1]) {
                    't' -> append('\t')
                    'n' -> append('\n')
                    'r' -> append('\r')
                    '\\' -> append('\\')
                    else -> {
                        append('\\')
                        append(value[i + 1])
                    }
                }
                i += 2
            } else {
                append(c)
                i++
            }
        }
    }

    companion object {
        private const val HEADER = "stations-v1"
        private const val FIELDS = 14
    }
}
