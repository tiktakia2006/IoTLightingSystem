package ua.kpi.sensors.processing

object BatteryUnits {
    fun currentToAmperes(raw: Int): Double? {
        if (raw == Int.MIN_VALUE || raw == 0) return null
        val magnitude = kotlin.math.abs(raw.toLong()).toDouble()
        return if (magnitude >= MICRO_THRESHOLD) magnitude / 1_000_000.0 else magnitude / 1_000.0
    }

    fun voltageToVolts(millivolts: Int): Double? =
        if (millivolts in 1..MAX_MILLIVOLTS) millivolts / 1_000.0 else null

    fun temperatureToCelsius(tenths: Int): Double? =
        if (tenths == Int.MIN_VALUE) null else tenths / 10.0

    private const val MICRO_THRESHOLD = 10_000.0
    private const val MAX_MILLIVOLTS = 20_000
}
