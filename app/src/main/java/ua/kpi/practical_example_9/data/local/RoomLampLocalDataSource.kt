package ua.kpi.practical_example_9.data.local

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ua.kpi.practical_example_7.model.Lamp

class RoomLampLocalDataSource(private val database: IotCacheDatabase) : LampLocalDataSource {
    private val lampDao = database.lampCacheDao()
    private val metaDao = database.cacheMetaDao()

    override fun observeAll(): Flow<List<Lamp>> =
        lampDao.observeAll().map { list -> list.map { it.toLamp() } }

    override suspend fun getById(id: Long): Lamp? = lampDao.getById(id)?.toLamp()

    override suspend fun upsert(lamp: Lamp) {
        lampDao.upsert(lamp.toCacheEntity())
    }

    override suspend fun replaceAll(lamps: List<Lamp>) {
        database.withTransaction {
            lampDao.clear()
            lampDao.upsertAll(lamps.map { it.toCacheEntity() })
        }
    }

    override suspend fun delete(id: Long) {
        lampDao.deleteById(id)
    }

    override suspend fun clear() {
        lampDao.clear()
    }

    override suspend fun lastSyncedAt(): Long? = metaDao.get(LAST_SYNC_KEY)

    override suspend fun saveLastSyncedAt(time: Long) {
        metaDao.put(CacheMetaEntity(LAST_SYNC_KEY, time))
    }

    private companion object {
        const val LAST_SYNC_KEY = "last_synced_at"
    }
}
