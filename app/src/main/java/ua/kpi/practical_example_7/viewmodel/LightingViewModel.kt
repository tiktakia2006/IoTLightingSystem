package ua.kpi.practical_example_7.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ua.kpi.practical_example_2.data.LightingCalculator
import ua.kpi.practical_example_7.model.EnergySettings
import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_7.model.LampEnergy
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.practical_example_7.model.LightingUiState
import ua.kpi.practical_example_7.repository.LampRepository

class LightingViewModel(
    private val repository: LampRepository,
    private val calculator: LightingCalculator = LightingCalculator()
) : ViewModel() {

    private val settings = MutableStateFlow(EnergySettings())
    private val message = MutableStateFlow<String?>(null)

    val uiState: StateFlow<LightingUiState> =
        combine(repository.lamps, settings, message) { lamps, config, text ->
            LightingUiState(
                lamps = lamps,
                settings = config,
                items = lamps.map { energyOf(it, config) },
                message = text
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LightingUiState())

    init {
        viewModelScope.launch { repository.seedIfEmpty() }
    }

    private fun energyOf(lamp: Lamp, config: EnergySettings): LampEnergy {
        val energy = calculator.dailyEnergyKwh(lamp.currentPowerW, lamp.hoursPerDay)
        val savings = if (lamp.motionSensor) {
            calculator.savingsWithMotionSensor(energy, config.occupancyPercent)
        } else {
            0.0
        }
        return LampEnergy(lamp, energy, savings, calculator.cost(energy - savings, config.tariff))
    }

    fun toggleLamp(lamp: Lamp) {
        viewModelScope.launch { repository.update(lamp.copy(isOn = !lamp.isOn)) }
    }

    fun setBrightness(lamp: Lamp, value: Int) {
        viewModelScope.launch { repository.update(lamp.copy(brightnessPercent = value.coerceIn(0, 100))) }
    }

    fun applyMode(mode: LightingMode) {
        viewModelScope.launch {
            repository.applyMode(mode)
            message.value = "Режим «${mode.title}» застосовано"
        }
    }

    fun addLamp(lamp: Lamp) {
        viewModelScope.launch {
            repository.add(lamp)
            message.value = "Світильник «${lamp.name}» додано"
        }
    }

    fun deleteLamp(lamp: Lamp) {
        viewModelScope.launch {
            repository.delete(lamp.id)
            message.value = "Світильник «${lamp.name}» видалено"
        }
    }

    fun setTariff(value: Double) {
        settings.update { it.copy(tariff = value) }
    }

    fun setOccupancy(value: Double) {
        settings.update { it.copy(occupancyPercent = value) }
    }

    fun messageShown() {
        message.value = null
    }
}

class LightingViewModelFactory(
    private val createRepository: () -> LampRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        LightingViewModel(createRepository()) as T
}
