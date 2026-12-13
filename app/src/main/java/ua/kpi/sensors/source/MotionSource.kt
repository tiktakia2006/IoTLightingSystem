package ua.kpi.sensors.source

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import ua.kpi.sensors.processing.Orientation
import ua.kpi.sensors.processing.OrientationMath
import ua.kpi.sensors.processing.Vector3

interface MotionSource {
    val title: String
    val accelerometerAvailable: Boolean
    val orientationAvailable: Boolean

    fun acceleration(intervalMs: Long): Flow<Vector3>

    fun orientation(intervalMs: Long): Flow<Orientation>
}

class AndroidMotionSource(context: Context) : MotionSource {
    private val manager = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer: Sensor? = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val rotation: Sensor? = manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

    override val title: String = "Акселерометр і вектор обертання"

    override val accelerometerAvailable: Boolean
        get() = accelerometer != null

    override val orientationAvailable: Boolean
        get() = rotation != null

    override fun acceleration(intervalMs: Long): Flow<Vector3> =
        sensorFlow(accelerometer, intervalMs, "акселерометр") { values ->
            Vector3(values[0].toDouble(), values[1].toDouble(), values[2].toDouble())
        }

    override fun orientation(intervalMs: Long): Flow<Orientation> =
        sensorFlow(rotation, intervalMs, "вектор обертання") { values ->
            OrientationMath.fromRotationVector(DoubleArray(values.size) { values[it].toDouble() })
        }

    private fun <T> sensorFlow(sensor: Sensor?, intervalMs: Long, name: String, map: (FloatArray) -> T): Flow<T> =
        callbackFlow {
            if (sensor == null) {
                close(IllegalStateException("Датчик «$name» недоступний на цьому пристрої"))
                return@callbackFlow
            }
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    trySend(map(event.values))
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            val samplingUs = (intervalMs * 1_000L).coerceIn(MIN_SAMPLING_US, MAX_SAMPLING_US).toInt()
            if (!manager.registerListener(listener, sensor, samplingUs)) {
                close(IllegalStateException("Не вдалося підписатися на датчик «$name»"))
                return@callbackFlow
            }
            awaitClose { manager.unregisterListener(listener) }
        }

    private companion object {
        const val MIN_SAMPLING_US = 16_000L
        const val MAX_SAMPLING_US = 2_000_000L
    }
}

class SimulatedMotionSource : MotionSource {
    override val title: String = "Симуляція руху"
    override val accelerometerAvailable: Boolean = true
    override val orientationAvailable: Boolean = true

    override fun acceleration(intervalMs: Long): Flow<Vector3> = flow {
        var tick = 0
        while (true) {
            emit(vector(tick))
            tick++
            delay(intervalMs)
        }
    }

    override fun orientation(intervalMs: Long): Flow<Orientation> = flow {
        var tick = 0
        while (true) {
            emit(Orientation((tick * AZIMUTH_STEP) % 360.0, pitch(tick), roll(tick)))
            tick++
            delay(intervalMs)
        }
    }

    companion object {
        private const val AZIMUTH_STEP = 3.0

        fun pitch(tick: Int): Double = 8.0 * sin(tick / 27.0)

        fun roll(tick: Int): Double = 12.0 * sin(tick / 20.0)

        fun vector(tick: Int): Vector3 {
            val pitch = Math.toRadians(pitch(tick))
            val roll = Math.toRadians(roll(tick))
            val g = OrientationMath.GRAVITY
            return Vector3(-g * sin(pitch), g * sin(roll) * cos(pitch), g * cos(roll) * cos(pitch))
        }
    }
}
