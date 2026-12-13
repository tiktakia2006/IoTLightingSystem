package ua.kpi.practical_example_24

import java.io.File
import java.io.IOException
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ua.kpi.practical_example_24.viewmodel.PdfGenerator
import ua.kpi.practical_example_24.viewmodel.ReportViewModel
import ua.kpi.reports.EstimatedTextMeasurer
import ua.kpi.reports.PageSpec
import ua.kpi.reports.ReportBlock
import ua.kpi.reports.ReportDocument
import ua.kpi.reports.ReportKind
import ua.kpi.reports.ReportLayouter
import ua.kpi.stations.data.SimulatedStationRepository

@OptIn(ExperimentalCoroutinesApi::class)
class Lab24ViewModelTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val repository = SimulatedStationRepository(latencyMs = 0)
    private val documents = ArrayList<ReportDocument>()
    private var now = 1_700_000_000_000L

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val fakeGenerator = PdfGenerator { document, target ->
        documents.add(document)
        val pages = ReportLayouter(PageSpec(), EstimatedTextMeasurer()).layout(document)
        target.writeText("%PDF-fake pages=" + pages.size)
        pages.size
    }

    private fun viewModel(
        generator: PdfGenerator = fakeGenerator,
        counts: Map<Long, Int> = emptyMap()
    ) = ReportViewModel(
        repository = repository,
        attachmentCounts = { counts },
        directory = { File(folder.root, "reports") },
        generator = generator,
        io = UnconfinedTestDispatcher(),
        clock = { now.also { now += 250 } },
        zone = ZoneOffset.UTC
    )

    @Test
    fun generatingCreatesAFileAndRemembersIt() {
        val vm = viewModel()
        vm.generate()
        val state = vm.state.value
        val report = state.current!!
        assertFalse(state.generating)
        assertEquals("report_network_20231114_221320.pdf", report.file.name)
        assertTrue(report.file.exists())
        assertTrue(report.pageCount >= 1)
        assertEquals(report.file.length(), report.sizeBytes)
        assertEquals(250L, report.generationMs)
        assertEquals(listOf(report), state.history)
        assertEquals("Створено: ${report.file.name}", state.message)
        assertEquals(1, state.savedFiles)
        assertEquals(report.sizeBytes, state.savedBytes)
    }

    @Test
    fun failedCacheListingDoesNotEraseReportHistory() {
        val validDirectory = File(folder.root, "reports")
        val invalidDirectory = File(folder.root, "not-a-directory").apply { writeText("file") }
        var selectedDirectory = validDirectory
        val vm = ReportViewModel(
            repository = repository,
            attachmentCounts = { emptyMap() },
            directory = { selectedDirectory },
            generator = fakeGenerator,
            io = UnconfinedTestDispatcher(),
            clock = { now.also { now += 250 } },
            zone = ZoneOffset.UTC
        )
        vm.generate()
        val savedHistory = vm.state.value.history
        assertEquals(1, savedHistory.size)

        selectedDirectory = invalidDirectory
        vm.clearCache()

        assertEquals(savedHistory, vm.state.value.history)
        assertTrue(vm.state.value.message.isNotBlank())
        assertTrue(vm.state.value.current?.file?.exists() == true)
    }

    @Test
    fun optionsReachTheGeneratedDocument() {
        val vm = viewModel()
        vm.setKind(ReportKind.INCIDENTS)
        vm.setTitle("Тижневий огляд")
        vm.setAuthor("Інженер")
        vm.setIncludeChart(false)
        vm.generate()
        val document = documents.single()
        assertEquals("Тижневий огляд", document.title)
        assertEquals("Інженер", document.author)
        assertTrue(document.blocks.none { it is ReportBlock.BarChart })
        assertEquals("report_incidents_20231114_221320.pdf", vm.state.value.current!!.file.name)
    }

    @Test
    fun theAttachmentColumnIsAddedOnRequest() {
        val firstId = repository.stations.value.first().id
        val vm = viewModel(counts = mapOf(firstId to 2))
        vm.generate()
        val without = documents.last().blocks.filterIsInstance<ReportBlock.Table>().single()
        assertFalse(without.header.contains("Файли"))

        now += 5_000
        vm.setWithAttachments(true)
        vm.generate()
        val with = documents.last().blocks.filterIsInstance<ReportBlock.Table>().single()
        assertEquals("Файли", with.header.last())
        assertEquals("2", with.rows.first().last())
    }

    @Test
    fun theHistoryKeepsNewestFirstAndReplacesSameNames() {
        val vm = viewModel()
        vm.generate()
        now += 5_000
        vm.setKind(ReportKind.ENERGY)
        vm.generate()
        val names = vm.state.value.history.map { it.file.name }
        assertEquals(2, names.size)
        assertTrue(names[0].startsWith("report_energy_"))
        assertTrue(names[1].startsWith("report_network_"))
        assertEquals(2, vm.state.value.savedFiles)
    }

    @Test
    fun aWriteFailureIsReportedAndLeavesNoFile() {
        val vm = viewModel(generator = PdfGenerator { _, target ->
            target.writeText("partial")
            throw IOException("диск повний")
        })
        vm.generate()
        val state = vm.state.value
        assertNull(state.current)
        assertTrue(state.history.isEmpty())
        assertFalse(state.generating)
        assertEquals("Не вдалося записати PDF", state.message)
        assertEquals(0, state.savedFiles)
    }

    @Test
    fun deletingAReportRemovesItEverywhere() {
        val vm = viewModel()
        vm.generate()
        val report = vm.state.value.current!!
        vm.delete(report)
        val state = vm.state.value
        assertFalse(report.file.exists())
        assertNull(state.current)
        assertTrue(state.history.isEmpty())
        assertEquals(0, state.savedFiles)
        assertEquals("Звіт видалено", state.message)
    }

    @Test
    fun clearingTheCacheDeletesEveryReport() {
        val vm = viewModel()
        vm.generate()
        now += 5_000
        vm.setKind(ReportKind.ENERGY)
        vm.generate()
        vm.clearCache()
        val state = vm.state.value
        assertEquals("Видалено файлів: 2", state.message)
        assertEquals(0, state.savedFiles)
        assertTrue(state.history.isEmpty())
        assertNotNull(vm.state.value.options)
    }

    @Test
    fun theHistoryIsLimited() {
        val vm = viewModel()
        repeat(ReportViewModel.MAX_HISTORY + 3) {
            now += 2_000
            vm.generate()
        }
        assertEquals(ReportViewModel.MAX_HISTORY, vm.state.value.history.size)
    }
}
