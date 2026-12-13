package ua.kpi.practical_example_8.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "measurements",
    foreignKeys = [
        ForeignKey(
            entity = LampEntity::class,
            parentColumns = ["id"],
            childColumns = ["lampId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["lampId"])]
)
data class MeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val lampId: Long,
    val timestamp: Long,
    val powerW: Double,
    val brightnessPercent: Int
)

data class MeasurementRecord(
    val id: Long,
    val lampName: String,
    val timestamp: Long,
    val powerW: Double,
    val brightnessPercent: Int
)

data class MeasurementStats(
    val records: Int,
    val avgPowerW: Double,
    val maxPowerW: Double,
    val totalEnergyKwh: Double
)

data class MeasurementSample(
    val lampId: Long,
    val timestamp: Long,
    val powerW: Double
)

object MeasurementEnergy {
    const val TRAILING_INTERVAL_MS = 15L * 60_000L
    const val MAX_GAP_MS = 60L * 60_000L
    private const val MS_PER_HOUR = 3_600_000.0

    fun kwh(samples: List<MeasurementSample>): Double {
        var wattMs = 0.0
        samples.groupBy { it.lampId }.values.forEach { group ->
            val sorted = group.sortedBy { it.timestamp }
            sorted.forEachIndexed { index, sample ->
                val next = sorted.getOrNull(index + 1)
                val interval = if (next == null) {
                    TRAILING_INTERVAL_MS
                } else {
                    (next.timestamp - sample.timestamp).coerceIn(0L, MAX_GAP_MS)
                }
                wattMs += sample.powerW * interval
            }
        }
        return wattMs / MS_PER_HOUR / 1000.0
    }

    fun stats(samples: List<MeasurementSample>): MeasurementStats = MeasurementStats(
        records = samples.size,
        avgPowerW = if (samples.isEmpty()) 0.0 else samples.sumOf { it.powerW } / samples.size,
        maxPowerW = samples.maxOfOrNull { it.powerW } ?: 0.0,
        totalEnergyKwh = kwh(samples)
    )
}
