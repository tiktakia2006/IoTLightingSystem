package ua.kpi.practical_example_8.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import ua.kpi.practical_example_7.model.LightingMode

@Dao
interface LampDao {
    @Query("SELECT * FROM lamps ORDER BY zone, name")
    fun observeAll(): Flow<List<LampEntity>>

    @Query("SELECT * FROM lamps")
    suspend fun getAll(): List<LampEntity>

    @Query("SELECT COUNT(*) FROM lamps")
    suspend fun count(): Int

    @Insert
    suspend fun insert(lamp: LampEntity): Long

    @Insert
    suspend fun insertAll(lamps: List<LampEntity>)

    @Update
    suspend fun update(lamp: LampEntity)

    @Query("UPDATE lamps SET mode = :mode, brightnessPercent = :brightness, isOn = 1")
    suspend fun applyMode(mode: LightingMode, brightness: Int)

    @Query("DELETE FROM lamps WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface MeasurementDao {
    @Insert
    suspend fun insertAll(items: List<MeasurementEntity>)

    @Query("DELETE FROM measurements")
    suspend fun clear()

    @Query(
        "SELECT m.id AS id, l.name AS lampName, m.timestamp AS timestamp, " +
            "m.powerW AS powerW, m.brightnessPercent AS brightnessPercent " +
            "FROM measurements m INNER JOIN lamps l ON l.id = m.lampId " +
            "ORDER BY m.timestamp DESC, m.id DESC"
    )
    fun observeRecords(): Flow<List<MeasurementRecord>>

    @Query("SELECT lampId AS lampId, timestamp AS timestamp, powerW AS powerW FROM measurements ORDER BY lampId, timestamp, id")
    fun observeSamples(): Flow<List<MeasurementSample>>
}
