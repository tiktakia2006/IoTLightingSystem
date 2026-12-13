package ua.kpi.resources

import ua.kpi.dataexchange.csv.CsvTable
import ua.kpi.sensors.model.SensorLimits
import ua.kpi.sensors.model.ThresholdStatus
import java.util.Locale

enum class NetworkKind(val title: String) {
    NONE("Немає"),
    WIFI("Wi-Fi"),
    CELLULAR("Мобільна"),
    OTHER("Інша")
}

data class ResourceSnapshot(
    val timestampMs: Long,
    val cpuPercent: Double,
    val heapUsedMb: Double,
    val heapMaxMb: Double,
    val systemMemoryPercent: Double,
    val lowMemory: Boolean,
    val batteryPercent: Int?,
    val charging: Boolean,
    val network: NetworkKind,
    val rxKbps: Double,
    val txKbps: Double
) {
    val heapPercent: Double
        get() = if (heapMaxMb <= 0.0) 0.0 else heapUsedMb / heapMaxMb * 100.0
}

object ResourceLimits {
    val cpu = SensorLimits(warningHigh = 60.0, criticalHigh = 85.0)
    val heap = SensorLimits(warningHigh = 70.0, criticalHigh = 85.0)
    val systemMemory = SensorLimits(warningHigh = 80.0, criticalHigh = 92.0)

    fun batteryStatus(percent: Int?, charging: Boolean): ThresholdStatus = when {
        percent == null || charging -> ThresholdStatus.NORMAL
        percent <= 15 -> ThresholdStatus.CRITICAL
        percent <= 30 -> ThresholdStatus.WARNING
        else -> ThresholdStatus.NORMAL
    }

    fun worst(snapshot: ResourceSnapshot): ThresholdStatus = listOf(
        cpu.evaluate(snapshot.cpuPercent),
        heap.evaluate(snapshot.heapPercent),
        systemMemory.evaluate(snapshot.systemMemoryPercent),
        batteryStatus(snapshot.batteryPercent, snapshot.charging)
    ).maxByOrNull { it.severity } ?: ThresholdStatus.NORMAL
}

object ResourceMath {
    fun cpuPercent(cpuDeltaMs: Long, wallDeltaMs: Long, cores: Int): Double {
        if (wallDeltaMs <= 0L || cores <= 0) return 0.0
        return (cpuDeltaMs.toDouble() / wallDeltaMs / cores * 100.0).coerceIn(0.0, 100.0)
    }

    fun kbps(bytesDelta: Long, wallDeltaMs: Long): Double {
        if (bytesDelta < 0L || wallDeltaMs <= 0L) return 0.0
        return bytesDelta * 8.0 / 1000.0 / (wallDeltaMs / 1000.0)
    }

    fun megabytes(bytes: Long): Double = bytes / (1024.0 * 1024.0)
}

data class FrameStats(val fps: Double, val jankPercent: Double, val frames: Int)

object FrameMath {
    const val REFRESH_NANOS = 16_666_667L

    fun stats(intervalsNanos: List<Long>, refreshNanos: Long = REFRESH_NANOS): FrameStats {
        val valid = intervalsNanos.filter { it > 0L }
        if (valid.isEmpty()) return FrameStats(0.0, 0.0, 0)
        val seconds = valid.sum() / 1_000_000_000.0
        val janky = valid.count { it > refreshNanos * 3 / 2 }
        return FrameStats(
            fps = valid.size / seconds,
            jankPercent = janky * 100.0 / valid.size,
            frames = valid.size
        )
    }
}

object ResourceExport {
    val HEADER = listOf(
        "timestamp_ms", "cpu_percent", "heap_used_mb", "heap_percent", "system_memory_percent",
        "battery_percent", "network", "rx_kbps", "tx_kbps"
    )

    private fun number(value: Double): String = String.format(Locale.ROOT, "%.2f", value)

    fun toTable(history: List<ResourceSnapshot>): CsvTable = CsvTable(
        header = HEADER,
        rows = history.map {
            listOf(
                it.timestampMs.toString(),
                number(it.cpuPercent),
                number(it.heapUsedMb),
                number(it.heapPercent),
                number(it.systemMemoryPercent),
                it.batteryPercent?.toString() ?: "",
                it.network.name,
                number(it.rxKbps),
                number(it.txKbps)
            )
        }
    )
}
