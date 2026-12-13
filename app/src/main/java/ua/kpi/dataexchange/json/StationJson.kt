package ua.kpi.dataexchange.json

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonParseException
import ua.kpi.dataexchange.ImportBatch
import ua.kpi.dataexchange.StationBuild
import ua.kpi.dataexchange.StationValidation
import ua.kpi.dataexchange.dto.StationDto
import ua.kpi.dataexchange.dto.StationExportDto
import ua.kpi.stations.model.LightingStation

sealed interface JsonParseResult {
    data class Success(val batch: ImportBatch, val schema: Int) : JsonParseResult
    data class Failure(val message: String) : JsonParseResult
}

object StationJson {
    const val SCHEMA = 1

    private val gson: Gson = GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create()

    private class Decoded(val schema: Int, val stations: List<StationDto>)

    fun toDto(station: LightingStation): StationDto = StationDto(
        id = station.id,
        code = station.code,
        name = station.name,
        district = station.district,
        address = station.address,
        type = station.type.name,
        status = station.status.name,
        latitude = station.location.latitude,
        longitude = station.location.longitude,
        lampCount = station.lampCount,
        ratedPowerKw = station.ratedPowerKw,
        loadPercent = station.loadPercent,
        mode = station.mode.name,
        lastSeenMinutes = station.lastSeenMinutesAgo
    )

    fun write(stations: List<LightingStation>, exportedAt: String, appVersion: String): String {
        val export = StationExportDto(
            schema = SCHEMA,
            exportedAt = exportedAt,
            app = "IoT Lighting System $appVersion",
            count = stations.size,
            stations = stations.map { toDto(it) }
        )
        return gson.toJson(export)
    }

    fun parse(text: String): JsonParseResult {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return JsonParseResult.Failure("Порожній вміст")
        val decoded = try {
            decode(trimmed)
        } catch (e: JsonParseException) {
            return JsonParseResult.Failure("Некоректний JSON. Перевірте дужки, лапки та коми")
        } catch (e: IllegalArgumentException) {
            return JsonParseResult.Failure(e.message ?: "Некоректний вміст")
        }
        val builds: List<StationBuild> = decoded.stations.map { dto ->
            StationValidation.build(
                name = dto.name,
                district = dto.district,
                type = dto.type,
                lampCount = dto.lampCount,
                ratedPowerKw = dto.ratedPowerKw,
                latitude = dto.latitude,
                longitude = dto.longitude
            )
        }
        return JsonParseResult.Success(StationValidation.batchOf(builds), decoded.schema)
    }

    private fun decode(text: String): Decoded {
        if (text.startsWith("[")) {
            val list = gson.fromJson(text, Array<StationDto>::class.java)
            require(list != null) { "Порожній масив" }
            return Decoded(SCHEMA, list.toList())
        }
        val export = gson.fromJson(text, StationExportDto::class.java)
        require(export != null) { "Порожній вміст" }
        val schema = export.schema ?: SCHEMA
        require(schema in 1..SCHEMA) { "Непідтримувана версія схеми: $schema" }
        val stations = export.stations
        require(stations != null) { "У файлі немає масиву stations" }
        return Decoded(schema, stations)
    }
}
