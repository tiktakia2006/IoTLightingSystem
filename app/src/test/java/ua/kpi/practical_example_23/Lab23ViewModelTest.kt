package ua.kpi.practical_example_23

import java.io.File
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ua.kpi.attachments.AddResult
import ua.kpi.attachments.FileAttachmentStore
import ua.kpi.attachments.ImageProcessor
import ua.kpi.attachments.ProcessedImage
import ua.kpi.attachments.StoreLimits
import ua.kpi.practical_example_23.viewmodel.AttachmentFilter
import ua.kpi.practical_example_23.viewmodel.AttachmentsViewModel
import ua.kpi.stations.data.SimulatedStationRepository

@OptIn(ExperimentalCoroutinesApi::class)
class Lab23ViewModelTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val repository = SimulatedStationRepository(latencyMs = 0)
    private var ids = 0

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(
        processor: ImageProcessor = ImageProcessor { ProcessedImage(it, "image/jpeg", "jpg") }
    ): AttachmentsViewModel {
        val store = FileAttachmentStore(
            root = File(folder.root, "attachments"),
            limits = StoreLimits(maxFileBytes = 1_000, maxTotalBytes = 5_000),
            newId = { "id${++ids}" }
        )
        val vm = AttachmentsViewModel(
            repository = repository,
            store = store,
            imageProcessor = processor,
            io = UnconfinedTestDispatcher(testScheduler),
            clock = { 1_700_000_000_000L },
            zone = ZoneOffset.UTC
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect { } }
        return vm
    }

    @Test
    fun attachmentsOfDeletedStationsAreRemovedOnStart() = runTest {
        val store = FileAttachmentStore(
            root = File(folder.root, "orphans"),
            newId = { "o${++ids}" }
        )
        store.add(999_999L, "old.txt", "text/plain", ByteArray(5))
        store.add(repository.stations.value.first().id, "keep.txt", "text/plain", ByteArray(5))

        val vm = AttachmentsViewModel(
            repository = repository,
            store = store,
            io = UnconfinedTestDispatcher(testScheduler),
            clock = { 1_700_000_000_000L },
            zone = ZoneOffset.UTC
        )

        assertEquals(listOf("keep.txt"), store.list(null).map { it.displayName })
        assertEquals(0, vm.purgeOrphans())
    }

    @Test
    fun firstStationIsSelectedAndNothingIsStored() = runTest {
        val vm = viewModel()
        val state = vm.state.value
        assertEquals(repository.stations.value.first().id, state.selectedStationId)
        assertTrue(state.items.isEmpty())
        assertEquals(0, state.totalCount)
        assertEquals(0f, state.usedFraction, 0f)
    }

    @Test
    fun addedFilesAppearInTheStateWithTotals() = runTest {
        val vm = viewModel()
        val result = vm.addFile("Акт.pdf", "application/pdf", ByteArray(500))
        assertTrue(result is AddResult.Added)
        val state = vm.state.value
        assertEquals(listOf("Акт.pdf"), state.items.map { it.displayName })
        assertEquals(1, state.totalCount)
        assertEquals(500L, state.totalBytes)
        assertEquals(0.1f, state.usedFraction, 1e-6f)
        assertEquals(1, state.perStation[state.selectedStationId])
        assertEquals("Додано: Акт.pdf", state.message)
    }

    @Test
    fun imagesGoThroughTheProcessorAndGetTheNewExtension() = runTest {
        val vm = viewModel(ImageProcessor { ProcessedImage(it.copyOf(it.size / 2), "image/jpeg", "jpg") })
        val result = vm.addFile("Щиток.png", "image/png", ByteArray(400)) as AddResult.Added
        assertEquals("Щиток.jpg", result.attachment.displayName)
        assertEquals("image/jpeg", result.attachment.mimeType)
        assertEquals(200L, result.attachment.sizeBytes)
    }

    @Test
    fun unreadableImagesAreRejectedWithAMessage() = runTest {
        val vm = viewModel(ImageProcessor { null })
        val result = vm.addFile("broken.jpg", "image/jpeg", ByteArray(10))
        assertTrue(result is AddResult.Rejected)
        assertEquals("Не вдалося обробити зображення", vm.state.value.message)
        assertEquals(0, vm.state.value.totalCount)
    }

    @Test
    fun limitsAreReportedToTheUser() = runTest {
        val vm = viewModel()
        vm.addFile("big.bin", "application/octet-stream", ByteArray(1_001))
        assertTrue(vm.state.value.message.contains("завеликий"))
    }

    @Test
    fun filtersSeparatePhotosFromDocuments() = runTest {
        val vm = viewModel()
        vm.addFile("a.jpg", "image/jpeg", ByteArray(10))
        vm.addFile("b.pdf", "application/pdf", ByteArray(10))
        vm.addFile("c.txt", "text/plain", ByteArray(10))
        assertEquals(3, vm.state.value.items.size)
        vm.setFilter(AttachmentFilter.PHOTOS)
        assertEquals(listOf("a.jpg"), vm.state.value.items.map { it.displayName })
        vm.setFilter(AttachmentFilter.DOCUMENTS)
        assertEquals(setOf("b.pdf", "c.txt"), vm.state.value.items.map { it.displayName }.toSet())
        assertEquals(3, vm.state.value.totalCount)
    }

    @Test
    fun eachStationHasItsOwnFiles() = runTest {
        val vm = viewModel()
        val stations = repository.stations.value
        vm.addFile("one.txt", "text/plain", ByteArray(5))
        vm.select(stations[1].id)
        assertTrue(vm.state.value.items.isEmpty())
        vm.addFile("two.txt", "text/plain", ByteArray(5))
        assertEquals(listOf("two.txt"), vm.state.value.items.map { it.displayName })
        vm.select(stations[0].id)
        assertEquals(listOf("one.txt"), vm.state.value.items.map { it.displayName })
        assertEquals(1, vm.state.value.perStation[stations[0].id])
        assertEquals(1, vm.state.value.perStation[stations[1].id])
    }

    @Test
    fun deletingRemovesTheFileFromTheStateAndTheDisk() = runTest {
        val vm = viewModel()
        val added = vm.addFile("gone.txt", "text/plain", ByteArray(5)) as AddResult.Added
        val file = vm.fileOf(added.attachment)
        assertTrue(file.exists())
        vm.delete(added.attachment.id)
        assertTrue(vm.state.value.items.isEmpty())
        assertEquals("Вкладення видалено", vm.state.value.message)
        assertTrue(!file.exists())
        vm.delete(added.attachment.id)
        assertEquals("Вкладення не знайдено", vm.state.value.message)
    }

    @Test
    fun messageCanBeCleared() = runTest {
        val vm = viewModel()
        vm.addFile("x.txt", "text/plain", ByteArray(5))
        vm.clearMessage()
        assertEquals("", vm.state.value.message)
    }

    @Test
    fun photoNamesAndCsvFollowTheClockAndTheData() = runTest {
        val vm = viewModel()
        assertEquals("Фото_20231114_221320.jpg", vm.photoName())
        vm.addFile("Акт.pdf", "application/pdf", ByteArray(2_048))
        val csv = vm.csv()
        assertTrue(csv.startsWith("station_code,name,kind,mime,size_bytes,added_at_ms"))
        assertTrue(csv.contains("Акт.pdf,PDF,application/pdf,2048"))
    }
    @Test
    fun allAttachmentsArePurgedWhenThereAreNoStations() = runTest {
        val emptyRepository = SimulatedStationRepository(seed = emptyList(), latencyMs = 0)
        val store = FileAttachmentStore(
            root = File(folder.root, "no-stations"),
            newId = { "empty${++ids}" }
        )
        assertTrue(store.add(1L, "orphan.txt", "text/plain", ByteArray(5)) is AddResult.Added)
        val vm = AttachmentsViewModel(
            repository = emptyRepository,
            store = store,
            io = kotlinx.coroutines.test.StandardTestDispatcher(testScheduler)
        )

        assertEquals(1, vm.purgeOrphans())
        assertTrue(store.list().isEmpty())
    }

}
