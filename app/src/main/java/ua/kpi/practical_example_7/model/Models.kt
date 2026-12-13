package ua.kpi.practical_example_7.model

enum class LightingMode(val title: String, val brightness: Int) {
    DAY("День", 30),
    EVENING("Вечір", 80),
    NIGHT("Ніч", 15)
}

data class Lamp(
    val id: Long = 0,
    val name: String,
    val zone: String,
    val nominalPowerW: Double,
    val brightnessPercent: Int,
    val isOn: Boolean = true,
    val hoursPerDay: Double = 6.0,
    val motionSensor: Boolean = false,
    val mode: LightingMode = LightingMode.DAY
) {
    val currentPowerW: Double
        get() = if (isOn) nominalPowerW * brightnessPercent.coerceIn(0, 100) / 100.0 else 0.0
}

data class EnergySettings(
    val tariff: Double = 4.32,
    val occupancyPercent: Double = 40.0
)

data class LampEnergy(
    val lamp: Lamp,
    val energyKwh: Double,
    val savingsKwh: Double,
    val cost: Double
)

data class LightingUiState(
    val lamps: List<Lamp> = emptyList(),
    val settings: EnergySettings = EnergySettings(),
    val items: List<LampEnergy> = emptyList(),
    val message: String? = null
) {
    val activeCount: Int get() = lamps.count { it.isOn }
    val powerW: Double get() = lamps.sumOf { it.currentPowerW }
    val energyKwh: Double get() = items.sumOf { it.energyKwh }
    val savingsKwh: Double get() = items.sumOf { it.savingsKwh }
    val cost: Double get() = items.sumOf { it.cost }
}
