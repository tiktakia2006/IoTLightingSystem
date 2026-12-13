package ua.kpi.practical_example_10.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.gson.GsonBuilder
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ua.kpi.practical_example_10.network.LightingApi
import ua.kpi.practical_example_10.network.Telemetry
import ua.kpi.practical_example_10.network.dto.ApplyModeDto
import ua.kpi.practical_example_10.network.dto.LampStatePatchDto
import ua.kpi.practical_example_10.network.log.CallLog
import ua.kpi.practical_example_10.network.safeApiCall
import ua.kpi.practical_example_10.network.toLamp
import ua.kpi.practical_example_10.network.toLamps
import ua.kpi.practical_example_10.network.toTelemetry
import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.Outcome
import ua.kpi.practical_example_9.domain.flatMap

data class RawJsonState(
    val loading: Boolean = false,
    val json: String? = null,
    val parseError: String? = null,
    val millis: Long? = null,
    val error: AppError? = null
)

data class ParsedState(
    val loading: Boolean = false,
    val lamps: List<Lamp> = emptyList(),
    val zone: String? = null,
    val error: AppError? = null,
    val info: String? = null
)

data class TelemetryState(
    val loading: Boolean = false,
    val telemetry: Telemetry? = null,
    val error: AppError? = null
)

class ApiDemoViewModel(
    private val api: LightingApi,
    val callLog: CallLog
) : ViewModel() {

    private val prettyGson = GsonBuilder().setPrettyPrinting().create()

    private val rawState = MutableStateFlow(RawJsonState())
    val raw: StateFlow<RawJsonState> = rawState.asStateFlow()

    private val parsedState = MutableStateFlow(ParsedState())
    val parsed: StateFlow<ParsedState> = parsedState.asStateFlow()

    private val telemetryState = MutableStateFlow(TelemetryState())
    val telemetry: StateFlow<TelemetryState> = telemetryState.asStateFlow()

    fun loadRaw() {
        viewModelScope.launch {
            rawState.value = RawJsonState(loading = true)
            val startedAt = System.nanoTime()
            val result = safeApiCall { api.getLampsRaw() }
            val millis = (System.nanoTime() - startedAt) / 1_000_000
            rawState.value = when (result) {
                is Outcome.Success -> {
                    val text = result.value.string()
                    try {
                        RawJsonState(json = prettyGson.toJson(JsonParser.parseString(text)), millis = millis)
                    } catch (e: JsonParseException) {
                        RawJsonState(json = text, parseError = e.message.orEmpty(), millis = millis)
                    }
                }
                is Outcome.Failure -> RawJsonState(error = result.error, millis = millis)
            }
        }
    }

    fun loadParsed(zone: String? = parsedState.value.zone) {
        viewModelScope.launch {
            parsedState.value = parsedState.value.copy(loading = true, zone = zone, error = null, info = null)
            val result = safeApiCall { api.getLamps(zone) }.flatMap { it.toLamps() }
            parsedState.value = when (result) {
                is Outcome.Success -> parsedState.value.copy(
                    loading = false,
                    lamps = result.value,
                    info = "Отримано світильників: ${result.value.size}"
                )
                is Outcome.Failure -> parsedState.value.copy(loading = false, error = result.error)
            }
        }
    }

    fun selectZone(zone: String?) {
        loadParsed(zone)
    }

    fun toggle(lamp: Lamp) {
        viewModelScope.launch {
            parsedState.value = parsedState.value.copy(loading = true, error = null, info = null)
            val result = safeApiCall { api.patchState(lamp.id, LampStatePatchDto(isOn = !lamp.isOn)) }
                .flatMap { it.toLamp() }
            parsedState.value = when (result) {
                is Outcome.Success -> {
                    val current = parsedState.value
                    current.copy(
                        loading = false,
                        lamps = current.lamps.map { if (it.id == result.value.id) result.value else it },
                        info = "PATCH: «${result.value.name}» ${if (result.value.isOn) "увімкнено" else "вимкнено"}"
                    )
                }
                is Outcome.Failure -> parsedState.value.copy(loading = false, error = result.error)
            }
        }
    }

    fun applyMode(mode: LightingMode) {
        viewModelScope.launch {
            parsedState.value = parsedState.value.copy(loading = true, error = null, info = null)
            val result = safeApiCall { api.applyMode(ApplyModeDto(mode.name)) }.flatMap { it.toLamps() }
            parsedState.value = when (result) {
                is Outcome.Success -> parsedState.value.copy(
                    loading = false,
                    lamps = result.value.filter { parsedState.value.zone == null || it.zone == parsedState.value.zone },
                    info = "POST: режим «${mode.title}» застосовано"
                )
                is Outcome.Failure -> parsedState.value.copy(loading = false, error = result.error)
            }
        }
    }

    fun loadTelemetry() {
        viewModelScope.launch {
            telemetryState.value = telemetryState.value.copy(loading = true, error = null)
            val result = safeApiCall { api.getTelemetry() }.flatMap { it.toTelemetry() }
            telemetryState.value = when (result) {
                is Outcome.Success -> TelemetryState(telemetry = result.value)
                is Outcome.Failure -> telemetryState.value.copy(loading = false, error = result.error)
            }
        }
    }
}

class ApiDemoViewModelFactory(private val builder: () -> ApiDemoViewModel) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = builder() as T
}
