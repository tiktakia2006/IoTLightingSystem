package ua.kpi.practical_example_12

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.practical_example_10.network.fake.NetworkMode
import ua.kpi.practical_example_12.error.ScreenState
import ua.kpi.practical_example_12.error.effectiveOnline
import ua.kpi.practical_example_12.error.screenStateOf
import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.SyncState

class ScreenStateTest {

    private val lamp = Lamp(id = 1, name = "А", zone = "Б", nominalPowerW = 1.0, brightnessPercent = 1)

    @Test
    fun emptyAndNeverSynced_isLoading() {
        assertEquals(ScreenState.Loading, screenStateOf(emptyList(), SyncState()))
    }

    @Test
    fun emptyWhileSyncing_isLoading() {
        assertEquals(ScreenState.Loading, screenStateOf(emptyList(), SyncState(isSyncing = true, lastSyncedAt = 5)))
    }

    @Test
    fun emptyAfterSuccessfulSync_isEmpty() {
        assertEquals(ScreenState.Empty, screenStateOf(emptyList(), SyncState(lastSyncedAt = 5)))
    }

    @Test
    fun emptyWithError_isFailed() {
        assertEquals(
            ScreenState.Failed(AppError.NoConnection),
            screenStateOf(emptyList(), SyncState(lastError = AppError.NoConnection))
        )
    }

    @Test
    fun withLamps_isContent_andRemembersWhyDataMayBeStale() {
        assertEquals(ScreenState.Content(null), screenStateOf(listOf(lamp), SyncState(lastSyncedAt = 5)))
        assertEquals(
            ScreenState.Content(AppError.Timeout),
            screenStateOf(listOf(lamp), SyncState(lastSyncedAt = 5, lastError = AppError.Timeout))
        )
        assertEquals(ScreenState.Content(null), screenStateOf(listOf(lamp), SyncState(isSyncing = true)))
    }

    @Test
    fun effectiveOnline_combinesDeviceAndSimulation() {
        assertTrue(effectiveOnline(true, NetworkMode.NORMAL))
        assertTrue(effectiveOnline(true, null))
        assertTrue(effectiveOnline(true, NetworkMode.SERVER_ERROR))
        assertFalse(effectiveOnline(true, NetworkMode.OFFLINE))
        assertFalse(effectiveOnline(false, NetworkMode.NORMAL))
    }
}
