package ua.kpi.practical_example_20.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import ua.kpi.sensors.MonitorState
import ua.kpi.sensors.SensorMonitor
import ua.kpi.sensors.processing.BubbleOffset
import ua.kpi.sensors.processing.Orientation
import ua.kpi.sensors.processing.OrientationMath
import ua.kpi.sensors.processing.Tilt
import ua.kpi.sensors.processing.Vector3
import ua.kpi.sensors.source.BatteryInfo
import ua.kpi.sensors.source.MotionSource
import ua.kpi.sensors.source.SensorSourceFactory
import ua.kpi.stations.data.StationRepository
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.model.StationStatus

data class MotionState(
    val acceleration: Vector3? = null,
    val orientation: Orientation? = null,
    val tilt: Tilt? = null,
    val bubble: BubbleOffset = BubbleOffset(0.0, 0.0),
    val isLevel: Boolean = false,
    val accelerometerAvailable: Boolean = true,
    val orientationAvailable: Boolean = true,
    val calibrated: Boolean = false,
    val error: String? = null
)

data class ComponentsUiState(
    val monitor: MonitorState = MonitorState(),
    val motion: MotionState = MotionState(),
    val battery: BatteryInfo? = null
) {
    val running: Boolean
        get() = monitor.running
}

class ComponentsViewModel(
    private val repository: StationRepository,
    factory: SensorSourceFactory,
    private val realMotion: MotionSource,
    private val simulatedMotion: MotionSource,
    private val readBattery: () -> BatteryInfo?,
    private val motionIntervalMs: Long = 80L,
    private val batteryPollMs: Long = 4_000L
) : ViewModel() {

    private val monitor = SensorMonitor(viewModelScope, repository, factory)
    private val motion = MutableStateFlow(MotionState())
    private val battery = MutableStateFlow<BatteryInfo?>(null)
    private var motionJobs = emptyList<Job>()
    private var batteryJob: Job? = null
    private var lastAcceleration: Vector3? = null
    private var calibrationX = 0.0
    private var calibrationY = 0.0
    private var resumeAfterPause = false

    val state: StateFlow<ComponentsUiState> = combine(monitor.state, motion, battery) { m, mo, b ->
        ComponentsUiState(m, mo, b)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ComponentsUiState())

    val stations: StateFlow<List<LightingStation>> = repository.stations

    val stationChoices: List<LightingStation>
        get() = repository.stations.value
            .filter { it.status == StationStatus.ONLINE || it.status == StationStatus.MAINTENANCE }
            .take(MAX_CHOICES)

    private val source: MotionSource
        get() = if (monitor.state.value.useSimulation) simulatedMotion else realMotion

    fun start() {
        monitor.start()
        startMotion()
        startBattery()
    }

    fun stop() {
        monitor.stop()
        stopMotion()
        batteryJob?.cancel()
        batteryJob = null
        resumeAfterPause = false
    }

    fun onBackground() {
        if (!monitor.isRunning) return
        stop()
        resumeAfterPause = true
    }

    fun onForeground() {
        if (!resumeAfterPause) return
        resumeAfterPause = false
        start()
    }

    fun setSimulation(enabled: Boolean) {
        monitor.setSimulation(enabled)
        if (monitor.isRunning) {
            stopMotion()
            startMotion()
        }
    }

    fun selectStation(stationId: Long?) = monitor.selectStation(stationId)

    fun calibrateLevel() {
        val acceleration = lastAcceleration ?: return
        calibrationX = acceleration.x / OrientationMath.GRAVITY
        calibrationY = -acceleration.y / OrientationMath.GRAVITY
        motion.update { it.copy(calibrated = true) }
        onAcceleration(acceleration)
    }

    fun resetCalibration() {
        calibrationX = 0.0
        calibrationY = 0.0
        motion.update { it.copy(calibrated = false) }
        lastAcceleration?.let { onAcceleration(it) }
    }

    override fun onCleared() {
        stop()
    }

    private fun startMotion() {
        stopMotion()
        val current = source
        motion.update {
            it.copy(
                accelerometerAvailable = current.accelerometerAvailable,
                orientationAvailable = current.orientationAvailable,
                error = null
            )
        }
        val jobs = ArrayList<Job>()
        if (current.accelerometerAvailable) {
            jobs.add(
                current.acceleration(motionIntervalMs)
                    .onEach { onAcceleration(it) }
                    .catch { error -> motion.update { it.copy(error = error.message) } }
                    .launchIn(viewModelScope)
            )
        }
        if (current.orientationAvailable) {
            jobs.add(
                current.orientation(motionIntervalMs)
                    .onEach { orientation -> motion.update { it.copy(orientation = orientation) } }
                    .catch { error -> motion.update { it.copy(error = error.message) } }
                    .launchIn(viewModelScope)
            )
        }
        motionJobs = jobs
    }

    private fun stopMotion() {
        motionJobs.forEach { it.cancel() }
        motionJobs = emptyList()
    }

    private fun startBattery() {
        batteryJob?.cancel()
        batteryJob = flow {
            while (true) {
                emit(readBattery())
                delay(batteryPollMs)
            }
        }.onEach { battery.value = it }.launchIn(viewModelScope)
    }

    private fun onAcceleration(vector: Vector3) {
        lastAcceleration = vector
        val bubble = OrientationMath.bubbleOffset(vector.x, vector.y, calibrationX, calibrationY)
        motion.update {
            it.copy(
                acceleration = vector,
                tilt = OrientationMath.tiltFromGravity(vector.x, vector.y, vector.z),
                bubble = bubble,
                isLevel = OrientationMath.isLevelOffset(bubble)
            )
        }
    }

    private companion object {
        const val MAX_CHOICES = 10
    }
}
