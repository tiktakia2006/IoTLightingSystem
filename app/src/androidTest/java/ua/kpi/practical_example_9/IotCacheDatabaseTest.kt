package ua.kpi.practical_example_9

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.practical_example_9.data.local.IotCacheDatabase
import ua.kpi.practical_example_9.data.local.RoomLampLocalDataSource

@RunWith(AndroidJUnit4::class)
class IotCacheDatabaseTest {

    private lateinit var database: IotCacheDatabase
    private lateinit var source: RoomLampLocalDataSource

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, IotCacheDatabase::class.java).build()
        source = RoomLampLocalDataSource(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun lamp(id: Long, name: String, zone: String = "Кухня") = Lamp(
        id = id,
        name = name,
        zone = zone,
        nominalPowerW = 12.0,
        brightnessPercent = 40,
        isOn = true,
        hoursPerDay = 5.0,
        motionSensor = true,
        mode = LightingMode.EVENING
    )

    @Test
    fun replaceAll_swapsTheWholeCache(): Unit = runBlocking<Unit> {
        source.replaceAll(listOf(lamp(1, "А"), lamp(2, "Б")))
        source.replaceAll(listOf(lamp(3, "В")))
        assertEquals(listOf(3L), source.observeAll().first().map { it.id })
    }

    @Test
    fun lamps_keepEveryFieldAndComeSortedByZoneThenName(): Unit = runBlocking<Unit> {
        source.replaceAll(listOf(lamp(1, "Б"), lamp(2, "А"), lamp(3, "В", zone = "Двір")))
        val list = source.observeAll().first()
        assertEquals(listOf(3L, 2L, 1L), list.map { it.id })
        assertEquals(lamp(2, "А"), list[1])
    }

    @Test
    fun upsert_replacesTheSameIdAndDeleteRemovesIt(): Unit = runBlocking<Unit> {
        source.upsert(lamp(1, "Стара"))
        source.upsert(lamp(1, "Нова"))
        assertEquals("Нова", source.getById(1)?.name)
        source.delete(1)
        assertNull(source.getById(1))
    }

    @Test
    fun syncTime_isStoredBetweenCalls(): Unit = runBlocking<Unit> {
        assertNull(source.lastSyncedAt())
        source.saveLastSyncedAt(1234L)
        assertEquals(1234L, source.lastSyncedAt())
        source.saveLastSyncedAt(5678L)
        assertEquals(5678L, source.lastSyncedAt())
    }

    @Test
    fun clear_removesLamps(): Unit = runBlocking<Unit> {
        source.replaceAll(listOf(lamp(1, "А")))
        source.clear()
        assertEquals(emptyList<Lamp>(), source.observeAll().first())
    }
}
