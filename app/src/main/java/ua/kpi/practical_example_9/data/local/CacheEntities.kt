package ua.kpi.practical_example_9.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_9.domain.parseMode

@Entity(tableName = "lamp_cache")
data class LampCacheEntity(
    @PrimaryKey val id: Long,
    val name: String,
    val zone: String,
    val nominalPowerW: Double,
    val brightnessPercent: Int,
    val isOn: Boolean,
    val hoursPerDay: Double,
    val motionSensor: Boolean,
    val mode: String
)

@Entity(tableName = "cache_meta")
data class CacheMetaEntity(
    @PrimaryKey val name: String,
    val longValue: Long
)

fun Lamp.toCacheEntity(): LampCacheEntity = LampCacheEntity(
    id = id,
    name = name,
    zone = zone,
    nominalPowerW = nominalPowerW,
    brightnessPercent = brightnessPercent,
    isOn = isOn,
    hoursPerDay = hoursPerDay,
    motionSensor = motionSensor,
    mode = mode.name
)

fun LampCacheEntity.toLamp(): Lamp = Lamp(
    id = id,
    name = name,
    zone = zone,
    nominalPowerW = nominalPowerW,
    brightnessPercent = brightnessPercent,
    isOn = isOn,
    hoursPerDay = hoursPerDay,
    motionSensor = motionSensor,
    mode = parseMode(mode)
)
