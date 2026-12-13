package ua.kpi.dataexchange

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import ua.kpi.dataexchange.csv.CsvCodec
import ua.kpi.dataexchange.csv.CsvTable
import ua.kpi.stations.model.LightingStation

enum class ExchangeFormat(val title: String, val mime: String, val extension: String) {
    CSV("CSV", "text/csv", "csv"),
    JSON("JSON", "application/json", "json")
}

object ExportNames {
    private val PATTERN: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")

    fun fileName(prefix: String, format: ExchangeFormat, timestampMs: Long, zone: ZoneId): String =
        prefix + "_" + PATTERN.withZone(zone).format(Instant.ofEpochMilli(timestampMs)) + "." + format.extension
}

fun LightingStation.toImported(): ImportedStation = ImportedStation(
    name = name,
    district = district,
    type = type,
    lampCount = lampCount,
    ratedPowerKw = ratedPowerKw,
    latitude = location.latitude,
    longitude = location.longitude
)

object ExchangeSamples {
    private val header = listOf("name", "district", "type", "latitude", "longitude", "lamp_count", "rated_power_kw")

    private val rows = listOf(
        listOf("Тестова вулиця А", "Подільський", "STREET", "50.4601", "30.5102", "10", "2.5"),
        listOf("Тестовий парк Б", "Шевченківський", "PARK", "50.4452", "30.5043", "16", "3.2"),
        listOf("Помилковий рядок", "", "космос", "200", "30.5", "0", "-1")
    )

    fun csv(delimiter: Char): String = CsvCodec.write(CsvTable(header, rows), delimiter)

    val json: String = """{
  "schema": 1,
  "stations": [
    {"name": "Тестова вулиця А", "district": "Подільський", "type": "STREET", "latitude": 50.4601, "longitude": 30.5102, "lampCount": 10, "ratedPowerKw": 2.5},
    {"name": "Тестовий парк Б", "district": "Шевченківський", "type": "PARK", "latitude": 50.4452, "longitude": 30.5043, "lampCount": 16, "ratedPowerKw": 3.2},
    {"name": "Помилковий запис", "district": "", "type": "космос", "latitude": 200, "longitude": 30.5, "lampCount": 0, "ratedPowerKw": -1}
  ]
}"""
}
