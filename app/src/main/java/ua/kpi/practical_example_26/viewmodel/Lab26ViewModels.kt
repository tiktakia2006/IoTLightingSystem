package ua.kpi.practical_example_26.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.kpi.dataexchange.csv.CsvCodec
import ua.kpi.resources.AdaptiveController
import ua.kpi.resources.FrameStats
import ua.kpi.resources.LoadScenario
import ua.kpi.resources.ResourceExport
import ua.kpi.resources.ResourceLimits
import ua.kpi.resources.ResourceSnapshot
import ua.kpi.resources.ResourceSource
import ua.kpi.resources.SimulatedResourceSource
import ua.kpi.resources.UiProfile
import ua.kpi.sensors.model.ThresholdStatus

data class ResourceState(
    val running: Boolean = false,
    val simulation: Boolean = false,
    val scenario: LoadScenario = LoadScenario.NORMAL,
    val latest: ResourceSnapshot? = null,
    val history: List<ResourceSnapshot> = emptyList(),
    val frames: FrameStats? = null,
    val profile: UiProfile = UiProfile.FULL,
    val manualProfile: UiProfile? = null,
    val averageCpu: Double = 0.0,
    val peakCpu: Double = 0.0,
    val peakHeapMb: Double = 0.0,
    val worst: ThresholdStatus = ThresholdStatus.NORMAL,
    val error: String? = null
)

class ResourceViewModel(
    private val realSource: () -> ResourceSource,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val sampler: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    private val local = MutableStateFlow(ResourceState())
    val state: StateFlow<ResourceState> = local.asStateFlow()

    private val simulated = SimulatedResourceSource()
    private val controller = AdaptiveController()
    private var job: Job? = null
    private var runToken = 0L
    private var resumeAfterPause = false

    fun start(resetHistory: Boolean = true) {
        if (job?.isActive == true) return
        val source = try {
            if (local.value.simulation) {
                simulated.also { it.scenario = local.value.scenario }
            } else {
                realSource()
            }
        } catch (error: Exception) {
            local.update {
                it.copy(running = false, error = error.message ?: "Не вдалося ініціалізувати моніторинг ресурсів")
            }
            return
        }
        controller.reset()
        local.update {
            it.copy(
                running = true,
                error = null,
                history = if (resetHistory) emptyList() else it.history,
                latest = if (resetHistory) null else it.latest,
                profile = it.manualProfile ?: UiProfile.FULL
            )
        }
        val token = if (runToken == Long.MAX_VALUE) 1L else runToken + 1L
        runToken = token
        job = viewModelScope.launch {
            try {
                while (isActive) {
                    publish(withContext(sampler) { source.sample(clock()) })
                    delay(local.value.profile.refreshMs)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (token == runToken) {
                    local.update {
                        it.copy(
                            running = false,
                            error = error.message ?: "Не вдалося отримати показники ресурсів"
                        )
                    }
                }
            } finally {
                if (token == runToken) {
                    job = null
                    local.update { it.copy(running = false) }
                }
            }
        }
    }

    fun stop() {
        resumeAfterPause = false
        pause()
    }

    fun onBackground() {
        if (job?.isActive != true) return
        pause()
        resumeAfterPause = true
    }

    fun onForeground() {
        if (!resumeAfterPause) return
        resumeAfterPause = false
        start(resetHistory = false)
    }

    private fun pause() {
        runToken = if (runToken == Long.MAX_VALUE) 1L else runToken + 1L
        job?.cancel()
        job = null
        local.update { it.copy(running = false) }
    }

    private fun restartIfRunning() {
        if (job?.isActive == true) {
            pause()
            start()
        }
    }

    fun setSimulation(enabled: Boolean) {
        if (local.value.simulation == enabled) return
        local.update { it.copy(simulation = enabled) }
        restartIfRunning()
    }

    fun setScenario(scenario: LoadScenario) {
        simulated.scenario = scenario
        local.update { it.copy(scenario = scenario) }
    }

    fun setManualProfile(profile: UiProfile?) {
        local.update { it.copy(manualProfile = profile, profile = profile ?: it.profile) }
    }

    fun onFrameStats(stats: FrameStats) {
        local.update { it.copy(frames = stats) }
    }

    fun csv(): String = CsvCodec.write(ResourceExport.toTable(local.value.history))

    private fun publish(sample: ResourceSnapshot) {
        val current = local.value
        val profile = controller.update(sample, current.frames, current.manualProfile)
        local.update { state ->
            val history = (state.history + sample).takeLast(MAX_HISTORY)
            state.copy(
                latest = sample,
                history = history,
                profile = profile,
                averageCpu = history.map { it.cpuPercent }.average(),
                peakCpu = history.maxOf { it.cpuPercent },
                peakHeapMb = history.maxOf { it.heapUsedMb },
                worst = ResourceLimits.worst(sample),
                error = null
            )
        }
    }

    companion object {
        const val MAX_HISTORY = 120
    }
}
