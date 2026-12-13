package ua.kpi.dataexchange

import ua.kpi.dataexchange.csv.CsvAnalytics
import ua.kpi.dataexchange.csv.CsvTable
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.practical_example_9.domain.Outcome
import ua.kpi.practical_example_9.domain.brief
import ua.kpi.stations.data.StationRepository
import ua.kpi.stations.model.GeoPoint
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.model.NewStation
import ua.kpi.stations.model.StationStatus
import ua.kpi.stations.model.StationType

data class ImportedStation(
    val name: String,
    val district: String,
    val type: StationType,
    val lampCount: Int,
    val ratedPowerKw: Double,
    val latitude: Double,
    val longitude: Double
) {
    fun toNewStation(): NewStation = NewStation(
        name = name,
        district = district,
        type = type,
        lampCount = lampCount,
        ratedPowerKw = ratedPowerKw,
        location = GeoPoint(latitude, longitude)
    )
}

data class RowIssue(val row: Int, val message: String)

data class ImportBatch(val stations: List<ImportedStation>, val issues: List<RowIssue>) {
    val total: Int
        get() = stations.size + issues.size
}

data class ImportReport(
    val added: Int,
    val skippedDuplicates: Int,
    val rejected: Int,
    val failures: List<String>
)

object StationFieldParser {
    fun type(text: String): StationType? {
        val value = text.trim()
        return StationType.values().firstOrNull { it.name.equals(value, true) || it.title.equals(value, true) }
    }

    fun status(text: String): StationStatus? {
        val value = text.trim()
        return StationStatus.values().firstOrNull { it.name.equals(value, true) || it.title.equals(value, true) }
    }

    fun mode(text: String): LightingMode? {
        val value = text.trim()
        return LightingMode.values().firstOrNull { it.name.equals(value, true) || it.title.equals(value, true) }
    }
}

sealed interface StationBuild {
    data class Valid(val station: ImportedStation) : StationBuild
    data class Invalid(val problems: List<String>) : StationBuild
}

object StationValidation {
    fun build(
        name: String?,
        district: String?,
        type: String?,
        lampCount: Int?,
        ratedPowerKw: Double?,
        latitude: Double?,
        longitude: Double?
    ): StationBuild {
        val problems = ArrayList<String>()
        val cleanName = name?.trim().orEmpty()
        if (cleanName.length < 2) problems += "Назва має містити щонайменше 2 символи"
        val cleanDistrict = district?.trim().orEmpty()
        if (cleanDistrict.isEmpty()) problems += "Не вказано район"
        val parsedType = type?.let { StationFieldParser.type(it) }
        if (parsedType == null) problems += "Невідомий тип станції: «${type.orEmpty().trim()}»"
        if (lampCount == null || lampCount <= 0) problems += "Кількість світильників має бути цілим числом більше нуля"
        if (ratedPowerKw == null || ratedPowerKw <= 0.0) problems += "Потужність має бути числом більше нуля"
        if (latitude == null || latitude < -90.0 || latitude > 90.0) problems += "Широта має бути числом від -90 до 90"
        if (longitude == null || longitude < -180.0 || longitude > 180.0) problems += "Довгота має бути числом від -180 до 180"
        if (problems.isNotEmpty() || parsedType == null || lampCount == null || ratedPowerKw == null ||
            latitude == null || longitude == null
        ) {
            return StationBuild.Invalid(problems)
        }
        return StationBuild.Valid(
            ImportedStation(cleanName, cleanDistrict, parsedType, lampCount, ratedPowerKw, latitude, longitude)
        )
    }

    fun batchOf(builds: List<StationBuild>): ImportBatch {
        val stations = ArrayList<ImportedStation>()
        val issues = ArrayList<RowIssue>()
        builds.forEachIndexed { index, build ->
            when (build) {
                is StationBuild.Valid -> stations += build.station
                is StationBuild.Invalid -> issues += RowIssue(index + 1, build.problems.joinToString("; "))
            }
        }
        return ImportBatch(stations, issues)
    }
}

object StationCsv {
    val HEADER = listOf(
        "id", "code", "name", "district", "address", "type", "status", "latitude", "longitude",
        "lamp_count", "rated_power_kw", "load_percent", "mode", "last_seen_minutes"
    )

    val REQUIRED = listOf("name", "district", "type", "latitude", "longitude", "lamp_count", "rated_power_kw")

    fun toTable(stations: List<LightingStation>): CsvTable = CsvTable(
        header = HEADER,
        rows = stations.map { station ->
            listOf(
                station.id.toString(),
                station.code,
                station.name,
                station.district,
                station.address,
                station.type.name,
                station.status.name,
                station.location.latitude.toString(),
                station.location.longitude.toString(),
                station.lampCount.toString(),
                station.ratedPowerKw.toString(),
                station.loadPercent.toString(),
                station.mode.name,
                station.lastSeenMinutesAgo.toString()
            )
        }
    )

    fun fromTable(table: CsvTable): ImportBatch {
        val missing = REQUIRED.filter { table.columnIndex(it) < 0 }
        if (missing.isNotEmpty()) {
            return ImportBatch(
                emptyList(),
                listOf(RowIssue(0, "Немає обов'язкових колонок: ${missing.joinToString(", ")}"))
            )
        }
        val index = REQUIRED.associateWith { table.columnIndex(it) }
        val builds = table.rows.map { row ->
            fun cell(name: String): String = row.getOrElse(index.getValue(name)) { "" }
            StationValidation.build(
                name = cell("name"),
                district = cell("district"),
                type = cell("type"),
                lampCount = cell("lamp_count").trim().toIntOrNull(),
                ratedPowerKw = CsvAnalytics.parseNumber(cell("rated_power_kw")),
                latitude = CsvAnalytics.parseNumber(cell("latitude")),
                longitude = CsvAnalytics.parseNumber(cell("longitude"))
            )
        }
        return StationValidation.batchOf(builds)
    }
}

object StationImporter {
    suspend fun import(repository: StationRepository, batch: ImportBatch): ImportReport {
        var added = 0
        var duplicates = 0
        var failed = 0
        val failures = ArrayList<String>()
        val known = repository.stations.value.map { key(it.name, it.district) }.toMutableSet()
        for (station in batch.stations) {
            if (!known.add(key(station.name, station.district))) {
                duplicates++
                continue
            }
            when (val result = repository.add(station.toNewStation())) {
                is Outcome.Success -> added++
                is Outcome.Failure -> {
                    failed++
                    failures += "${station.name}: ${result.error.brief()}"
                }
            }
        }
        return ImportReport(
            added = added,
            skippedDuplicates = duplicates,
            rejected = batch.issues.size + failed,
            failures = failures
        )
    }

    private fun key(name: String, district: String): String =
        name.trim().lowercase() + "|" + district.trim().lowercase()
}
