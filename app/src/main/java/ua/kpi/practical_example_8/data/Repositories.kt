package ua.kpi.practical_example_8.data

import kotlin.random.Random
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.practical_example_7.repository.LampRepository
import ua.kpi.practical_example_7.repository.SampleLamps

class RoomLampRepository(private val dao: LampDao) : LampRepository {
    override val lamps: Flow<List<Lamp>> = dao.observeAll().map { list -> list.map { it.toModel() } }

    override suspend fun add(lamp: Lamp) {
        dao.insert(lamp.toEntity().copy(id = 0))
    }

    override suspend fun update(lamp: Lamp) {
        dao.update(lamp.toEntity())
    }

    override suspend fun delete(id: Long) {
        dao.deleteById(id)
    }

    override suspend fun applyMode(mode: LightingMode) {
        dao.applyMode(mode, mode.brightness)
    }

    override suspend fun seedIfEmpty() {
        if (dao.count() == 0) {
            dao.insertAll(SampleLamps.all.map { it.toEntity().copy(id = 0) })
        }
    }
}

class MeasurementRepository(
    private val lampDao: LampDao,
    private val measurementDao: MeasurementDao,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val noise: () -> Double = { Random.nextDouble(0.97, 1.03) }
) {
    val records: Flow<List<MeasurementRecord>> = measurementDao.observeRecords()
    val stats: Flow<MeasurementStats> = measurementDao.observeSamples().map { MeasurementEnergy.stats(it) }

    suspend fun recordAll() {
        val now = clock()
        val items = lampDao.getAll().filter { it.isOn }.map { lamp ->
            MeasurementEntity(
                lampId = lamp.id,
                timestamp = now,
                powerW = lamp.nominalPowerW * lamp.brightnessPercent / 100.0 * noise(),
                brightnessPercent = lamp.brightnessPercent
            )
        }
        measurementDao.insertAll(items)
    }

    suspend fun clear() {
        measurementDao.clear()
    }
}
