package ua.kpi.dataexchange

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.dataexchange.csv.CsvCodec
import ua.kpi.dataexchange.csv.CsvParseResult
import ua.kpi.dataexchange.csv.CsvTable
import ua.kpi.dataexchange.json.JsonParseResult
import ua.kpi.dataexchange.json.StationJson
import ua.kpi.stations.data.SampleStations
import ua.kpi.stations.data.SimulatedStationRepository
import ua.kpi.stations.model.StationType

class StationExchangeTest {

    private val stations = SampleStations.all

    private fun reparse(table: CsvTable, delimiter: Char = ','): CsvTable {
        val result = CsvCodec.parse(CsvCodec.write(table, delimiter), delimiter)
        assertTrue(result is CsvParseResult.Success)
        return (result as CsvParseResult.Success).table
    }

    private fun imported(station: ua.kpi.stations.model.LightingStation) = ImportedStation(
        name = station.name,
        district = station.district,
        type = station.type,
        lampCount = station.lampCount,
        ratedPowerKw = station.ratedPowerKw,
        latitude = station.location.latitude,
        longitude = station.location.longitude
    )

    @Test
    fun csvExportHasOneRowPerStationAndAllColumns() {
        val table = StationCsv.toTable(stations)
        assertEquals(StationCsv.HEADER, table.header)
        assertEquals(stations.size, table.rows.size)
        assertTrue(table.rows.all { it.size == StationCsv.HEADER.size })
        val first = table.rows.first()
        assertEquals(stations.first().code, first[table.columnIndex("code")])
        assertEquals(stations.first().type.name, first[table.columnIndex("type")])
    }

    @Test
    fun csvRoundTripRestoresEveryImportableField() {
        for (delimiter in listOf(',', ';')) {
            val batch = StationCsv.fromTable(reparse(StationCsv.toTable(stations), delimiter))
            assertTrue(batch.issues.isEmpty())
            assertEquals(stations.map { imported(it) }, batch.stations)
        }
    }

    @Test
    fun missingRequiredColumnsAreReportedOnce() {
        val batch = StationCsv.fromTable(CsvTable(listOf("name", "district"), listOf(listOf("A", "B"))))
        assertTrue(batch.stations.isEmpty())
        assertEquals(1, batch.issues.size)
        assertEquals(0, batch.issues[0].row)
        assertTrue(batch.issues[0].message.contains("type"))
        assertTrue(batch.issues[0].message.contains("lamp_count"))
    }

    @Test
    fun invalidRowsAreReportedWithTheirNumberAndAllProblems() {
        val header = listOf("name", "district", "type", "latitude", "longitude", "lamp_count", "rated_power_kw")
        val table = CsvTable(
            header,
            listOf(
                listOf("Добра станція", "Печерський", "STREET", "50.45", "30.52", "10", "2.5"),
                listOf("X", "", "космос", "95", "30", "0", "-1")
            )
        )
        val batch = StationCsv.fromTable(table)
        assertEquals(1, batch.stations.size)
        assertEquals(1, batch.issues.size)
        assertEquals(2, batch.issues[0].row)
        val message = batch.issues[0].message
        assertTrue(message.contains("Назва"))
        assertTrue(message.contains("район"))
        assertTrue(message.contains("космос"))
        assertTrue(message.contains("Широта"))
        assertTrue(message.contains("світильників"))
        assertTrue(message.contains("Потужність"))
    }

    @Test
    fun ukrainianTitlesAndDecimalCommasAreAccepted() {
        val header = listOf("Name", "District", "Type", "Latitude", "Longitude", "Lamp_Count", "Rated_Power_KW")
        val table = CsvTable(header, listOf(listOf("Парк Шевченка", "Шевченківський", "парк", "50,4433", "30,5122", "24", "3,6")))
        val batch = StationCsv.fromTable(table)
        assertTrue(batch.issues.isEmpty())
        val station = batch.stations.single()
        assertEquals(StationType.PARK, station.type)
        assertEquals(50.4433, station.latitude, 1e-9)
        assertEquals(3.6, station.ratedPowerKw, 1e-9)
    }

    @Test
    fun jsonRoundTripRestoresEveryImportableField() {
        val text = StationJson.write(stations, "2026-01-01T00:00:00Z", "6.0")
        assertTrue(text.contains("\"schema\": 1"))
        assertTrue(text.contains("Київ") || text.contains(stations.first().name))
        val result = StationJson.parse(text)
        assertTrue(result is JsonParseResult.Success)
        val success = result as JsonParseResult.Success
        assertEquals(1, success.schema)
        assertTrue(success.batch.issues.isEmpty())
        assertEquals(stations.map { imported(it) }, success.batch.stations)
    }

    @Test
    fun jsonAcceptsABareArray() {
        val text = """[{"name":"Двір 1","district":"Оболонський","type":"COURTYARD","lampCount":6,"ratedPowerKw":1.2,"latitude":50.5,"longitude":30.5}]"""
        val result = StationJson.parse(text) as JsonParseResult.Success
        assertEquals(1, result.batch.stations.size)
        assertEquals(StationType.COURTYARD, result.batch.stations[0].type)
    }

    @Test
    fun jsonProblemsAreReportedInsteadOfCrashing() {
        assertTrue(StationJson.parse("") is JsonParseResult.Failure)
        assertTrue(StationJson.parse("це не JSON") is JsonParseResult.Failure)
        assertTrue(StationJson.parse("{\"schema\": 1, \"stations\": [") is JsonParseResult.Failure)
        val newer = StationJson.parse("{\"schema\": 99, \"stations\": []}") as JsonParseResult.Failure
        assertTrue(newer.message.contains("99"))
        val noArray = StationJson.parse("{\"schema\": 1}") as JsonParseResult.Failure
        assertTrue(noArray.message.contains("stations"))
    }

    @Test
    fun jsonInvalidStationsBecomeRowIssues() {
        val text = """{"schema":1,"stations":[{"name":"Ok станція","district":"Д","type":"PARK","lampCount":3,"ratedPowerKw":1.0,"latitude":50,"longitude":30},{"name":"","type":"?"}]}"""
        val success = StationJson.parse(text) as JsonParseResult.Success
        assertEquals(1, success.batch.stations.size)
        assertEquals(2, success.batch.issues.single().row)
    }

    @Test
    fun importerAddsNewStationsAndSkipsDuplicates() = runTest {
        val repository = SimulatedStationRepository(latencyMs = 0)
        val existing = repository.stations.value.first()
        val batch = ImportBatch(
            stations = listOf(
                ImportedStation("Нова вулиця 1", "Подільський", StationType.STREET, 12, 2.0, 50.46, 30.5),
                ImportedStation("Нова вулиця 2", "Подільський", StationType.STREET, 8, 1.5, 50.47, 30.51),
                ImportedStation(" ${existing.name.uppercase()} ", existing.district.lowercase(), existing.type, 5, 1.0, 50.4, 30.4)
            ),
            issues = listOf(RowIssue(4, "щось не так"))
        )
        val before = repository.stations.value.size
        val report = StationImporter.import(repository, batch)
        assertEquals(2, report.added)
        assertEquals(1, report.skippedDuplicates)
        assertEquals(1, report.rejected)
        assertTrue(report.failures.isEmpty())
        assertEquals(before + 2, repository.stations.value.size)
    }

    @Test
    fun importingTheSameBatchTwiceAddsNothingTheSecondTime() = runTest {
        val repository = SimulatedStationRepository(latencyMs = 0)
        val batch = ImportBatch(listOf(ImportedStation("Унікальна", "Район", StationType.SQUARE, 4, 1.0, 50.0, 30.0)), emptyList())
        assertEquals(1, StationImporter.import(repository, batch).added)
        val second = StationImporter.import(repository, batch)
        assertEquals(0, second.added)
        assertEquals(1, second.skippedDuplicates)
    }

    @Test
    fun telemetryLogKeepsTheNewestRowsAndExportsThem() {
        val log = TelemetryLog(capacity = 3)
        (1L..5L).forEach { log.add(LogRow(it, "ШК-0$it", it * 1.5, 230.0, 40.0)) }
        assertEquals(3, log.size)
        assertEquals(listOf(3L, 4L, 5L), log.snapshot().map { it.timestampMs })
        val table = log.toTable()
        assertEquals(TelemetryLog.HEADER, table.header)
        assertEquals(listOf("3", "ШК-03", "4.500", "230.000", "40.000"), table.rows[0])
        log.clear()
        assertEquals(0, log.size)
    }
}
