package ua.kpi.practical_example_9

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
import org.junit.Test
import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_9.data.local.InMemoryLampLocalDataSource
import ua.kpi.practical_example_9.data.remote.SimulatedLampRemoteDataSource
import ua.kpi.practical_example_9.data.repository.LightingRepositoryImpl
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.OperationLog
import ua.kpi.practical_example_9.viewmodel.LampsViewModel

@OptIn(ExperimentalCoroutinesApi::class)
class LampsViewModelTest {

    private val remote = SimulatedLampRemoteDataSource(latencyMs = 0)
    private val repository = LightingRepositoryImpl(InMemoryLampLocalDataSource(), remote, OperationLog())

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun newLamp() = Lamp(name = "Бра", zone = "Спальня", nominalPowerW = 8.0, brightnessPercent = 40)

    @Test
    fun autoRefresh_loadsLampsIntoRepository(): Unit = runBlocking<Unit> {
        LampsViewModel(repository, hub = remote)
        assertEquals(6, repository.lamps.first().size)
    }

    @Test
    fun failedOperation_publishesErrorEventAndKeepsItForRetry(): Unit = runBlocking<Unit> {
        val vm = LampsViewModel(repository, hub = remote)
        vm.setHubAvailable(false)

        vm.add(newLamp())

        val event = vm.event.value
        assertNotNull(event)
        assertTrue(event!!.isError)
        assertEquals(AppError.NoConnection, event.error)
        assertEquals("Додавання «Бра»", event.operation)
        assertFalse(vm.busy.value)
    }

    @Test
    fun retryLast_repeatsTheFailedOperationAfterRecovery(): Unit = runBlocking<Unit> {
        val vm = LampsViewModel(repository, hub = remote)
        vm.setHubAvailable(false)
        vm.add(newLamp())
        vm.setHubAvailable(true)

        vm.retryLast()

        assertEquals(7, repository.lamps.first().size)
        val event = vm.event.value
        assertNotNull(event)
        assertFalse(event!!.isError)
        assertEquals("Світильник «Бра» додано", event.text)
    }

    @Test
    fun eventShown_clearsOnlyTheMatchingEvent(): Unit = runBlocking<Unit> {
        val vm = LampsViewModel(repository, hub = remote)
        vm.setHubAvailable(false)
        vm.add(newLamp())
        val id = vm.event.value!!.id

        vm.eventShown(id + 1)
        assertNotNull(vm.event.value)
        vm.eventShown(id)
        assertNull(vm.event.value)
    }

    @Test
    fun hubSwitch_isForwardedToTheDataSource(): Unit = runBlocking<Unit> {
        val vm = LampsViewModel(repository, hub = remote, autoRefresh = false)
        vm.setHubAvailable(false)
        assertFalse(remote.available.value)
        vm.setHubAvailable(true)
        assertTrue(remote.available.value)
    }
}
