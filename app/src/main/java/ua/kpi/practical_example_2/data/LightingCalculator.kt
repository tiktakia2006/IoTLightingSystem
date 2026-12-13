package ua.kpi.practical_example_2.data

class LightingCalculator {
    fun currentPower(nominalPowerW: Double, brightnessPercent: Double): Double {
        val brightness = brightnessPercent.coerceIn(0.0, 100.0)
        return nominalPowerW * brightness / 100.0
    }

    fun dailyEnergyKwh(powerW: Double, hoursPerDay: Double): Double {
        val hours = hoursPerDay.coerceIn(0.0, 24.0)
        return powerW * hours / 1000.0
    }

    fun savingsWithMotionSensor(energyKwh: Double, occupancyPercent: Double): Double {
        val occupancy = occupancyPercent.coerceIn(0.0, 100.0)
        return energyKwh * (1.0 - occupancy / 100.0)
    }

    fun cost(energyKwh: Double, tariffPerKwh: Double): Double = energyKwh * tariffPerKwh
}

fun String.toDoubleOrZero(): Double = this.replace(',', '.').trim().toDoubleOrNull() ?: 0.0
