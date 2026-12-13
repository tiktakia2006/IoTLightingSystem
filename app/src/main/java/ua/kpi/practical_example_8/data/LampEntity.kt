package ua.kpi.practical_example_8.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_7.model.LightingMode

@Entity(tableName = "lamps")
data class LampEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val zone: String,
    val nominalPowerW: Double,
    val brightnessPercent: Int,
    val isOn: Boolean,
    val hoursPerDay: Double,
    val motionSensor: Boolean,
    val mode: LightingMode
)

fun LampEntity.toModel(): Lamp = Lamp(
    id = id,
    name = name,
    zone = zone,
    nominalPowerW = nominalPowerW,
    brightnessPercent = brightnessPercent,
    isOn = isOn,
    hoursPerDay = hoursPerDay,
    motionSensor = motionSensor,
    mode = mode
)

fun Lamp.toEntity(): LampEntity = LampEntity(
    id = id,
    name = name,
    zone = zone,
    nominalPowerW = nominalPowerW,
    brightnessPercent = brightnessPercent,
    isOn = isOn,
    hoursPerDay = hoursPerDay,
    motionSensor = motionSensor,
    mode = mode
)
