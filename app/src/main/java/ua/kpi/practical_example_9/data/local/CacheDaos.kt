package ua.kpi.practical_example_9.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LampCacheDao {
    @Query("SELECT * FROM lamp_cache ORDER BY zone, name")
    fun observeAll(): Flow<List<LampCacheEntity>>

    @Query("SELECT * FROM lamp_cache WHERE id = :id")
    suspend fun getById(id: Long): LampCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LampCacheEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<LampCacheEntity>)

    @Query("DELETE FROM lamp_cache WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM lamp_cache")
    suspend fun clear()
}

@Dao
interface CacheMetaDao {
    @Query("SELECT longValue FROM cache_meta WHERE name = :name")
    suspend fun get(name: String): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entity: CacheMetaEntity)
}
