package ua.kpi.practical_example_7.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ua.kpi.practical_example_7.model.LightingMode

class BasicLightingViewModel : ViewModel() {
    var brightness by mutableStateOf(50)
        private set
    var isOn by mutableStateOf(false)
        private set

    val powerW: Double
        get() = if (isOn) NOMINAL_POWER_W * brightness / 100.0 else 0.0

    fun toggle() {
        isOn = !isOn
    }

    fun increase() {
        brightness = (brightness + STEP).coerceAtMost(100)
    }

    fun decrease() {
        brightness = (brightness - STEP).coerceAtLeast(0)
    }

    private companion object {
        const val NOMINAL_POWER_W = 60.0
        const val STEP = 10
    }
}

data class MediumUiState(
    val brightness: Int = 50,
    val isOn: Boolean = false,
    val mode: LightingMode = LightingMode.DAY
) {
    val powerW: Double
        get() = if (isOn) 60.0 * brightness / 100.0 else 0.0
}

class MediumLightingViewModel : ViewModel() {
    private val _state = MutableStateFlow(MediumUiState())
    val state: StateFlow<MediumUiState> = _state.asStateFlow()

    private val _modeLive = MutableLiveData(LightingMode.DAY)
    val modeLive: LiveData<LightingMode> = _modeLive

    fun toggle() {
        _state.update { it.copy(isOn = !it.isOn) }
    }

    fun setBrightness(value: Int) {
        _state.update { it.copy(brightness = value.coerceIn(0, 100)) }
    }

    fun applyMode(mode: LightingMode) {
        _modeLive.value = mode
        _state.update { it.copy(mode = mode, brightness = mode.brightness, isOn = true) }
    }
}
