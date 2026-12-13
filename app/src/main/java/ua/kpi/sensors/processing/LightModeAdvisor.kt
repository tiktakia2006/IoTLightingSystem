package ua.kpi.sensors.processing

import ua.kpi.practical_example_7.model.LightingMode

class LightModeAdvisor(
    private val dayEnterLux: Double = 1_000.0,
    private val dayExitLux: Double = 800.0,
    private val nightEnterLux: Double = 40.0,
    private val nightExitLux: Double = 60.0,
    initial: LightingMode = LightingMode.EVENING
) {
    init {
        require(dayExitLux < dayEnterLux) { "Поріг виходу з режиму «День» має бути нижчим за поріг входу" }
        require(nightExitLux > nightEnterLux) { "Поріг виходу з режиму «Ніч» має бути вищим за поріг входу" }
        require(nightExitLux < dayExitLux) { "Нічні пороги мають бути нижчими за денні" }
    }

    var mode: LightingMode = initial
        private set

    fun advise(lux: Double): LightingMode {
        mode = when (mode) {
            LightingMode.DAY -> when {
                lux >= dayExitLux -> LightingMode.DAY
                lux < nightEnterLux -> LightingMode.NIGHT
                else -> LightingMode.EVENING
            }
            LightingMode.NIGHT -> when {
                lux <= nightExitLux -> LightingMode.NIGHT
                lux >= dayEnterLux -> LightingMode.DAY
                else -> LightingMode.EVENING
            }
            LightingMode.EVENING -> when {
                lux >= dayEnterLux -> LightingMode.DAY
                lux < nightEnterLux -> LightingMode.NIGHT
                else -> LightingMode.EVENING
            }
        }
        return mode
    }

    fun reset(to: LightingMode = LightingMode.EVENING) {
        mode = to
    }
}
