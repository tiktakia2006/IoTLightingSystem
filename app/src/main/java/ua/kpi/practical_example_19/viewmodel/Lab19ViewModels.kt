package ua.kpi.practical_example_19.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import ua.kpi.charts.DailyPoint
import ua.kpi.charts.DaySummary
import ua.kpi.charts.EnergyAnalytics
import ua.kpi.charts.HourlyPoint
import ua.kpi.practical_example_13.telemetry.TelemetryEnvironment
import ua.kpi.practical_example_13.telemetry.aggregate
import ua.kpi.stations.data.StationRepository
import ua.kpi.stations.model.StationStatus
import ua.kpi.stations.model.StationType
import ua.kpi.stations.query.summary

enum class ChartPeriod(val title: String) {
    DAY("Доба"),
    WEEK("Тиждень")
}

enum class Distribution(val title: String) {
    STATUS("За станом"),
    TYPE("За типом")
}

data class LivePoint(val seconds: Double, val powerKw: Double)

data class ChartsState(
    val period: ChartPeriod = ChartPeriod.DAY,
    val distribution: Distribution = Distribution.STATUS,
    val hourly: List<HourlyPoint> = emptyList(),
    val weekly: List<DailyPoint> = emptyList(),
    val summary: DaySummary = EnergyAnalytics.summary(emptyList()),
    val byDistrict: List<Pair<String, Double>> = emptyList(),
    val statusCounts: Map<StationStatus, Int> = emptyMap(),
    val typeCounts: Map<StationType, Int> = emptyMap(),
    val liveRunning: Boolean = false,
    val live: List<LivePoint> = emptyList()
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class ChartsViewModel(
    private val repository: StationRepository,
    private val environment: TelemetryEnvironment,
    private val liveSampleMs: Long = 500
) : ViewModel() {

    private data class Local(
        val period: ChartPeriod = ChartPeriod.DAY,
        val distribution: Distribution = Distribution.STATUS,
        val liveRunning: Boolean = false,
        val live: List<LivePoint> = emptyList()
    )

    private val local = MutableStateFlow(Local())
    private var liveJob: Job? = null
    private var resumeLiveAfterPause = false

    val state: StateFlow<ChartsState> = combine(repository.stations, local) { stations, current ->
        val summary = stations.summary()
        ChartsState(
            period = current.period,
            distribution = current.distribution,
            hourly = EnergyAnalytics.hourly(stations),
            weekly = EnergyAnalytics.weekly(stations),
            summary = EnergyAnalytics.summary(stations),
            byDistrict = EnergyAnalytics.byDistrict(stations),
            statusCounts = summary.byStatus,
            typeCounts = summary.byType,
            liveRunning = current.liveRunning,
            live = current.live
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChartsState())

    fun setPeriod(period: ChartPeriod) {
        local.update { it.copy(period = period) }
    }

    fun setDistribution(distribution: Distribution) {
        local.update { it.copy(distribution = distribution) }
    }

    fun startLive() {
        if (liveJob?.isActive == true) return
        val active = repository.stations.value.filter { it.status == StationStatus.ONLINE }
        if (active.isEmpty()) return
        local.update { it.copy(liveRunning = true, live = emptyList()) }
        val started = System.nanoTime()
        liveJob = aggregate(active.map { it to environment.source.stream(it) })
            .map { it.totalPowerKw }
            .sample(liveSampleMs)
            .onEach { power ->
                val seconds = (System.nanoTime() - started) / 1_000_000_000.0
                local.update { it.copy(live = (it.live + LivePoint(seconds, power)).takeLast(MAX_LIVE)) }
            }
            .catch { _ -> local.update { it.copy(liveRunning = false) } }
            .launchIn(viewModelScope)
    }

    fun stopLive() {
        resumeLiveAfterPause = false
        pauseLive()
    }

    fun onBackground() {
        if (liveJob?.isActive != true) return
        pauseLive()
        resumeLiveAfterPause = true
    }

    fun onForeground() {
        if (!resumeLiveAfterPause) return
        resumeLiveAfterPause = false
        startLive()
    }

    private fun pauseLive() {
        liveJob?.cancel()
        liveJob = null
        local.update { it.copy(liveRunning = false) }
    }

    private companion object {
        const val MAX_LIVE = 60
    }
}
