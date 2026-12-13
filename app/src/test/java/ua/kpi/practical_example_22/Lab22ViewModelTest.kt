package ua.kpi.practical_example_22

import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ua.kpi.dataexchange.ExchangeFormat
import ua.kpi.practical_example_13.telemetry.SimulatedTelemetrySource
import ua.kpi.practical_example_22.viewmodel.DataExchangeViewModel
import ua.kpi.stations.data.SimulatedStationRepository

@OptIn(ExperimentalCoroutinesApi::class)
class Lab22ViewModelTest {

    private val repository = SimulatedStationRepository(latencyMs = 0)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel() = DataExchangeViewModel(
        repository = repository,
        telemetry = SimulatedTelemetrySource(intervalMs = { 100L }),
        appVersion = "6.0",
        clock = { 1_700_000_000_000L },
        zone = ZoneOffset.UTC,
        parser = Dispatchers.Main
    )

    private val twoNewStations =
        "name,district,type,latitude,longitude,lamp_count,rated_power_kw\n" +
            "Тест А,Подільський,STREET,50.46,30.50,10,2.5\n" +
            "Тест Б,Подільський,PARK,50.47,30.51,8,1.5\n"

    @Test
    fun csvExportFillsTheTextAndValidatesIt() {
        val vm = viewModel()
        vm.export()
        val state = vm.state.value
        assertTrue(state.text.startsWith("id,code,name"))
        assertEquals(repository.stations.value.size, state.batch!!.stations.size)
        assertTrue(state.parseMessage.startsWith("Розпізнано станцій: ${repository.stations.value.size}"))
        assertTrue(state.columns.contains("lamp_count"))
    }

    @Test
    fun jsonExportUsesTheClockAndTheVersion() {
        val vm = viewModel()
        vm.setFormat(ExchangeFormat.JSON)
        vm.export()
        val text = vm.state.value.text
        assertTrue(text.contains("\"exportedAt\": \"2023-11-14T22:13:20Z\""))
        assertTrue(text.contains("IoT Lighting System 6.0"))
        assertNotNull(vm.state.value.batch)
        assertTrue(vm.state.value.columns.isEmpty())
    }

    @Test
    fun brokenCsvReportsTheLineAndClearsThePreview() {
        val vm = viewModel()
        vm.export()
        vm.setText("a,b\n1")
        vm.validate()
        assertTrue(vm.state.value.parseMessage.contains("Рядок 2"))
        assertNull(vm.state.value.batch)
        assertNull(vm.state.value.stats)
    }

    @Test
    fun semicolonDelimiterIsUsedForExport() {
        val vm = viewModel()
        vm.setDelimiter(';')
        vm.export()
        assertTrue(vm.state.value.text.lineSequence().first().contains(";"))
        assertTrue(vm.state.value.batch!!.issues.isEmpty())
    }

    @Test
    fun importAddsStationsOnceAndReportsDuplicatesAfterwards() = runTest {
        val vm = viewModel()
        val before = repository.stations.value.size
        vm.setText(twoNewStations)
        vm.validate()
        vm.importBatch()
        runCurrent()
        assertEquals(2, vm.state.value.report!!.added)
        assertEquals(before + 2, repository.stations.value.size)

        vm.importBatch()
        runCurrent()
        assertEquals(0, vm.state.value.report!!.added)
        assertEquals(2, vm.state.value.report!!.skippedDuplicates)
    }

    @Test
    fun editingTheTextDropsTheOldReport() = runTest {
        val vm = viewModel()
        vm.setText(twoNewStations)
        vm.validate()
        vm.importBatch()
        runCurrent()
        assertNotNull(vm.state.value.report)
        vm.setText(twoNewStations + "\n")
        assertNull(vm.state.value.report)
        assertNull(vm.state.value.batch)
    }

    @Test
    fun columnStatisticsFollowTheSelection() {
        val vm = viewModel()
        vm.export()
        vm.selectColumn("lamp_count")
        val stats = vm.state.value.stats!!
        assertEquals("lamp_count", vm.state.value.selectedColumn)
        assertEquals(repository.stations.value.size, stats.count)
        assertTrue(stats.min <= stats.mean && stats.mean <= stats.max)
        vm.selectColumn("rated_power_kw")
        assertEquals("rated_power_kw", vm.state.value.stats!!.column)
    }

    @Test
    fun roundTripVerificationPassesForBothFormats() {
        val vm = viewModel()
        vm.verifyRoundTrip()
        val message = vm.state.value.verification
        assertTrue(message, message.contains("CSV: збігається"))
        assertTrue(message, message.contains("JSON: збігається"))
    }

    @Test
    fun recordingCollectsRowsAndExportsThem() = runTest {
        val vm = viewModel()
        vm.startRecording()
        assertTrue(vm.state.value.recording)
        advanceTimeBy(600L)
        runCurrent()
        assertTrue(vm.state.value.logSize > 0)
        vm.stopRecording()
        assertFalse(vm.state.value.recording)
        assertTrue(vm.logCsv().startsWith("timestamp_ms,station_code,power_kw"))
        vm.clearLog()
        assertEquals(0, vm.state.value.logSize)
    }

    @Test
    fun fileNamesFollowTheClockAndTheFormat() {
        val vm = viewModel()
        assertEquals("stations_20231114_221320.csv", vm.exportFileName())
        vm.setFormat(ExchangeFormat.JSON)
        assertEquals("stations_20231114_221320.json", vm.exportFileName())
        assertEquals("telemetry_20231114_221320.csv", vm.logFileName())
    }

    @Test
    fun sampleShowsTwoValidStationsAndOneProblem() {
        val vm = viewModel()
        vm.loadSample()
        val batch = vm.state.value.batch!!
        assertEquals(2, batch.stations.size)
        assertEquals(1, batch.issues.size)
        vm.setFormat(ExchangeFormat.JSON)
        vm.loadSample()
        val jsonBatch = vm.state.value.batch!!
        assertEquals(2, jsonBatch.stations.size)
        assertEquals(1, jsonBatch.issues.size)
    }

    @Test
    fun openedCsvFileGetsItsDelimiterDetected() {
        val vm = viewModel()
        vm.loadFile("stations.csv", twoNewStations.replace(',', ';'))
        val state = vm.state.value
        assertEquals(ExchangeFormat.CSV, state.format)
        assertEquals(';', state.delimiter)
        assertEquals(2, state.batch!!.stations.size)
        assertEquals("Відкрито: stations.csv", state.fileMessage)
    }

    @Test
    fun openedJsonIsRecognisedByNameAndByContent() {
        val vm = viewModel()
        vm.loadSample()
        vm.setFormat(ExchangeFormat.JSON)
        vm.loadSample()
        val json = vm.state.value.text
        val other = viewModel()
        other.loadFile("data.json", json)
        assertEquals(ExchangeFormat.JSON, other.state.value.format)
        val third = viewModel()
        third.loadFile(null, json)
        assertEquals(ExchangeFormat.JSON, third.state.value.format)
        assertEquals("Відкрито: файл", third.state.value.fileMessage)
    }

    @Test
    fun backgroundPausesRecordingAndForegroundResumesIt() = runTest {
        val vm = viewModel()
        vm.startRecording()
        advanceTimeBy(300L)
        runCurrent()
        vm.onBackground()
        assertFalse(vm.state.value.recording)
        vm.onForeground()
        assertTrue(vm.state.value.recording)
        vm.stopRecording()
        vm.onForeground()
        assertFalse(vm.state.value.recording)
    }
}
