package ua.kpi.sensors.processing

import ua.kpi.sensors.model.SensorChannel
import ua.kpi.sensors.model.SensorReading
import ua.kpi.sensors.model.ThresholdStatus

enum class Trend(val symbol: String, val title: String) {
    RISING("↑", "зростає"),
    FALLING("↓", "спадає"),
    STABLE("→", "стабільно")
}

data class ChannelState(
    val channel: SensorChannel,
    val latest: Double? = null,
    val smoothed: Double? = null,
    val min: Double? = null,
    val max: Double? = null,
    val average: Double? = null,
    val count: Int = 0,
    val trend: Trend = Trend.STABLE,
    val status: ThresholdStatus = ThresholdStatus.NORMAL,
    val lastTimestamp: Long = 0L,
    val history: List<SensorReading> = emptyList()
) {
    val hasData: Boolean
        get() = latest != null
}

data class SensorAlert(
    val channelId: String,
    val title: String,
    val status: ThresholdStatus,
    val value: Double,
    val timestamp: Long
)

object SensorMath {
    fun movingAverage(values: List<Double>, window: Int): Double? {
        if (values.isEmpty()) return null
        return values.takeLast(window.coerceAtLeast(1)).average()
    }

    fun trend(values: List<Double>, window: Int, epsilon: Double): Trend {
        val size = window.coerceAtLeast(1)
        if (values.size < size * 2) return Trend.STABLE
        val recent = values.takeLast(size).average()
        val previous = values.dropLast(size).takeLast(size).average()
        val delta = recent - previous
        return when {
            delta > epsilon -> Trend.RISING
            delta < -epsilon -> Trend.FALLING
            else -> Trend.STABLE
        }
    }
}

fun ChannelState.accept(reading: SensorReading, capacity: Int = 120, window: Int = 5): ChannelState {
    val newHistory = (history + reading).takeLast(capacity.coerceAtLeast(2))
    val values = newHistory.map { it.value }
    val newCount = count + 1
    val previousAverage = average ?: reading.value
    val epsilon = (channel.displayMax - channel.displayMin) * TREND_SENSITIVITY
    return copy(
        latest = reading.value,
        smoothed = SensorMath.movingAverage(values, window),
        min = min?.let { minOf(it, reading.value) } ?: reading.value,
        max = max?.let { maxOf(it, reading.value) } ?: reading.value,
        average = previousAverage + (reading.value - previousAverage) / newCount,
        count = newCount,
        trend = SensorMath.trend(values, window, epsilon),
        status = channel.limits?.evaluate(reading.value) ?: ThresholdStatus.NORMAL,
        lastTimestamp = reading.timestamp,
        history = newHistory
    )
}

private const val TREND_SENSITIVITY = 0.01

data class SensorBoard(
    val states: Map<String, ChannelState> = emptyMap(),
    val lastAlerts: List<SensorAlert> = emptyList(),
    val readingsCount: Long = 0,
    val capacity: Int = 120,
    val window: Int = 5
) {
    fun state(channelId: String): ChannelState? = states[channelId]

    fun value(channelId: String): Double? = states[channelId]?.latest

    val worstStatus: ThresholdStatus
        get() = states.values.maxByOrNull { it.status.severity }?.status ?: ThresholdStatus.NORMAL

    fun accept(reading: SensorReading): SensorBoard {
        val current = states[reading.channelId] ?: return copy(lastAlerts = emptyList())
        val updated = current.accept(reading, capacity, window)
        val risen = updated.status.severity > current.status.severity && updated.status != ThresholdStatus.NORMAL
        val alerts = if (risen) {
            listOf(SensorAlert(reading.channelId, current.channel.title, updated.status, reading.value, reading.timestamp))
        } else {
            emptyList()
        }
        return copy(
            states = states + (reading.channelId to updated),
            lastAlerts = alerts,
            readingsCount = readingsCount + 1
        )
    }

    companion object {
        fun of(channels: List<SensorChannel>, capacity: Int = 120, window: Int = 5): SensorBoard =
            SensorBoard(
                states = channels.associate { it.id to ChannelState(it) },
                capacity = capacity,
                window = window
            )
    }
}
