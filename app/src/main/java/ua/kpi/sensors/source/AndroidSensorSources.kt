package ua.kpi.sensors.source

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import ua.kpi.practical_example_13.telemetry.SimulatedTelemetrySource
import ua.kpi.sensors.model.SensorChannel
import ua.kpi.sensors.model.SensorChannels
import ua.kpi.sensors.model.SensorReading
import ua.kpi.sensors.processing.BatteryUnits
import ua.kpi.stations.model.LightingStation

data class BatteryInfo(val levelPercent: Int, val charging: Boolean)

class BatteryReader(context: Context) {
    private val app = context.applicationContext

    fun sticky(): Intent? = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))

    fun info(): BatteryInfo? {
        val intent = sticky() ?: return null
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return null
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        return BatteryInfo((level * 100f / scale).toInt().coerceIn(0, 100), charging)
    }

    fun currentRaw(): Int {
        val manager = app.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return Int.MIN_VALUE
        return manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
    }
}

class BatterySensorSource(context: Context) : SensorSource {
    private val reader = BatteryReader(context)

    override val title: String = "Акумулятор телефону"

    override val channels: List<SensorChannel> = SensorChannels.PHONE_BATTERY_CHANNELS

    override val isAvailable: Boolean = true

    override fun readings(intervalMs: Long): Flow<SensorReading> = flow {
        while (true) {
            val now = System.currentTimeMillis()
            val intent = reader.sticky()
            if (intent != null) {
                BatteryUnits.temperatureToCelsius(intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE))
                    ?.let { emit(SensorReading(SensorChannels.PHONE_TEMPERATURE.id, it, now)) }
                BatteryUnits.voltageToVolts(intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0))
                    ?.let { emit(SensorReading(SensorChannels.PHONE_VOLTAGE.id, it, now)) }
            }
            BatteryUnits.currentToAmperes(reader.currentRaw())
                ?.let { emit(SensorReading(SensorChannels.PHONE_CURRENT.id, it, now)) }
            delay(intervalMs)
        }
    }
}

class HardwareSensorSource(
    context: Context,
    sensorType: Int,
    private val channel: SensorChannel,
    override val title: String
) : SensorSource {
    private val manager = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val sensor: Sensor? = manager.getDefaultSensor(sensorType)

    override val channels: List<SensorChannel> = listOf(channel)

    override val isAvailable: Boolean
        get() = sensor != null

    override fun readings(intervalMs: Long): Flow<SensorReading> = callbackFlow {
        val target = sensor
        if (target == null) {
            close(IllegalStateException("Датчик «$title» недоступний на цьому пристрої"))
            return@callbackFlow
        }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                trySend(
                    SensorReading(
                        this@HardwareSensorSource.channel.id,
                        event.values[0].toDouble(),
                        System.currentTimeMillis()
                    )
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        val samplingUs = (intervalMs * 1_000L).coerceIn(MIN_SAMPLING_US, MAX_SAMPLING_US).toInt()
        val registered = manager.registerListener(listener, target, samplingUs)
        if (!registered) {
            close(IllegalStateException("Не вдалося підписатися на датчик «$title»"))
            return@callbackFlow
        }
        awaitClose { manager.unregisterListener(listener) }
    }

    private companion object {
        const val MIN_SAMPLING_US = 20_000L
        const val MAX_SAMPLING_US = 5_000_000L
    }
}

data class DeviceSensorSummary(
    val total: Int = 0,
    val accelerometer: Boolean = false,
    val magnetometer: Boolean = false,
    val gyroscope: Boolean = false,
    val light: Boolean = false,
    val ambientTemperature: Boolean = false,
    val pressure: Boolean = false,
    val humidity: Boolean = false,
    val proximity: Boolean = false
) {
    val available: List<String>
        get() = listOfNotNull(
            "Акселерометр".takeIf { accelerometer },
            "Магнітометр".takeIf { magnetometer },
            "Гіроскоп".takeIf { gyroscope },
            "Датчик світла".takeIf { light },
            "Температура повітря".takeIf { ambientTemperature },
            "Барометр".takeIf { pressure },
            "Вологість".takeIf { humidity },
            "Наближення".takeIf { proximity }
        )
}

interface SensorSourceFactory {
    fun phone(): List<SensorSource>
    fun simulatedPhone(): List<SensorSource>
    fun station(station: LightingStation, intervalMs: Long): SensorSource
    fun summary(): DeviceSensorSummary
}

class AndroidSensorSourceFactory(context: Context) : SensorSourceFactory {
    private val app = context.applicationContext

    override fun phone(): List<SensorSource> = listOf(
        BatterySensorSource(app),
        HardwareSensorSource(app, Sensor.TYPE_LIGHT, SensorChannels.PHONE_LIGHT, "Датчик світла"),
        HardwareSensorSource(
            app,
            Sensor.TYPE_AMBIENT_TEMPERATURE,
            SensorChannels.PHONE_AMBIENT_TEMPERATURE,
            "Датчик температури повітря"
        )
    )

    override fun simulatedPhone(): List<SensorSource> = listOf(
        SimulatedSensorSource(
            channels = SensorChannels.PHONE_BATTERY_CHANNELS +
                SensorChannels.PHONE_LIGHT + SensorChannels.PHONE_AMBIENT_TEMPERATURE,
            title = "Симуляція датчиків телефону"
        )
    )

    override fun station(station: LightingStation, intervalMs: Long): SensorSource =
        StationSensorSource(station, SimulatedTelemetrySource(intervalMs = { intervalMs }))

    override fun summary(): DeviceSensorSummary {
        val manager = app.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return DeviceSensorSummary()
        fun has(type: Int) = manager.getDefaultSensor(type) != null
        return DeviceSensorSummary(
            total = manager.getSensorList(Sensor.TYPE_ALL).size,
            accelerometer = has(Sensor.TYPE_ACCELEROMETER),
            magnetometer = has(Sensor.TYPE_MAGNETIC_FIELD),
            gyroscope = has(Sensor.TYPE_GYROSCOPE),
            light = has(Sensor.TYPE_LIGHT),
            ambientTemperature = has(Sensor.TYPE_AMBIENT_TEMPERATURE),
            pressure = has(Sensor.TYPE_PRESSURE),
            humidity = has(Sensor.TYPE_RELATIVE_HUMIDITY),
            proximity = has(Sensor.TYPE_PROXIMITY)
        )
    }
}
