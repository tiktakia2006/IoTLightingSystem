package ua.kpi.resources

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.Process
import android.os.SystemClock
import android.view.Choreographer
import kotlin.math.sin
import kotlin.random.Random

interface ResourceSource {
    fun sample(nowMs: Long): ResourceSnapshot
}

enum class LoadScenario(val title: String) {
    NORMAL("Звичайний режим"),
    LOW_BATTERY("Низький заряд"),
    HIGH_LOAD("Високе навантаження")
}

class SimulatedResourceSource(
    @Volatile var scenario: LoadScenario = LoadScenario.NORMAL,
    seed: Long = 26L
) : ResourceSource {

    private val random = Random(seed)
    private var tick = 0

    override fun sample(nowMs: Long): ResourceSnapshot {
        tick++
        val wave = sin(tick / 6.0)
        val noise = random.nextDouble()
        val cpu = when (scenario) {
            LoadScenario.NORMAL -> 22.0 + 10.0 * wave + 4.0 * noise
            LoadScenario.LOW_BATTERY -> 26.0 + 8.0 * wave
            LoadScenario.HIGH_LOAD -> 90.0 + 5.0 * wave
        }
        val heapUsed = when (scenario) {
            LoadScenario.NORMAL -> 90.0 + 15.0 * wave
            LoadScenario.LOW_BATTERY -> 100.0 + 10.0 * wave
            LoadScenario.HIGH_LOAD -> 225.0 + 8.0 * wave
        }
        val system = when (scenario) {
            LoadScenario.HIGH_LOAD -> 93.0
            else -> 55.0 + 5.0 * wave
        }
        val battery = when (scenario) {
            LoadScenario.LOW_BATTERY -> (12 - tick / 20).coerceAtLeast(3)
            else -> 78
        }
        return ResourceSnapshot(
            timestampMs = nowMs,
            cpuPercent = cpu.coerceIn(0.0, 100.0),
            heapUsedMb = heapUsed,
            heapMaxMb = 256.0,
            systemMemoryPercent = system,
            lowMemory = scenario == LoadScenario.HIGH_LOAD,
            batteryPercent = battery,
            charging = false,
            network = NetworkKind.WIFI,
            rxKbps = 300.0 + 250.0 * (1.0 + wave),
            txKbps = 40.0 + 30.0 * (1.0 + wave)
        )
    }
}

class AndroidResourceSource(context: Context) : ResourceSource {

    private val app = context.applicationContext
    private val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
    private var lastCpuMs = Process.getElapsedCpuTime()
    private var lastWallMs = SystemClock.elapsedRealtime()
    private var lastRx = TrafficStats.getUidRxBytes(Process.myUid())
    private var lastTx = TrafficStats.getUidTxBytes(Process.myUid())

    override fun sample(nowMs: Long): ResourceSnapshot {
        val cpuNow = Process.getElapsedCpuTime()
        val wallNow = SystemClock.elapsedRealtime()
        val wallDelta = wallNow - lastWallMs
        val cpu = ResourceMath.cpuPercent(cpuNow - lastCpuMs, wallDelta, cores)
        lastCpuMs = cpuNow
        lastWallMs = wallNow

        val rxNow = TrafficStats.getUidRxBytes(Process.myUid())
        val txNow = TrafficStats.getUidTxBytes(Process.myUid())
        val rx = if (rxNow == TrafficStats.UNSUPPORTED.toLong() || lastRx == TrafficStats.UNSUPPORTED.toLong()) 0.0 else ResourceMath.kbps(rxNow - lastRx, wallDelta)
        val tx = if (txNow == TrafficStats.UNSUPPORTED.toLong() || lastTx == TrafficStats.UNSUPPORTED.toLong()) 0.0 else ResourceMath.kbps(txNow - lastTx, wallDelta)
        lastRx = rxNow
        lastTx = txNow

        val runtime = Runtime.getRuntime()
        val memory = ActivityManager.MemoryInfo()
        (app.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.getMemoryInfo(memory)
        val systemPercent = if (memory.totalMem > 0L) (memory.totalMem - memory.availMem) * 100.0 / memory.totalMem else 0.0

        val sticky = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = sticky?.getIntExtra("level", -1) ?: -1
        val scale = sticky?.getIntExtra("scale", 100) ?: 100
        val status = sticky?.getIntExtra("status", -1) ?: -1
        val percent = if (level >= 0 && scale > 0) level * 100 / scale else null
        val charging = status == 2 || status == 5

        return ResourceSnapshot(
            timestampMs = nowMs,
            cpuPercent = cpu,
            heapUsedMb = ResourceMath.megabytes(runtime.totalMemory() - runtime.freeMemory()),
            heapMaxMb = ResourceMath.megabytes(runtime.maxMemory()),
            systemMemoryPercent = systemPercent,
            lowMemory = memory.lowMemory,
            batteryPercent = percent,
            charging = charging,
            network = networkKind(),
            rxKbps = rx,
            txKbps = tx
        )
    }

    private fun networkKind(): NetworkKind {
        val manager = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return NetworkKind.NONE
        val network = manager.activeNetwork ?: return NetworkKind.NONE
        val capabilities = manager.getNetworkCapabilities(network) ?: return NetworkKind.NONE
        return when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkKind.WIFI
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkKind.CELLULAR
            else -> NetworkKind.OTHER
        }
    }
}

class FrameMeter(
    private val windowFrames: Int = 30,
    private val onStats: (FrameStats) -> Unit
) : Choreographer.FrameCallback {

    private val intervals = ArrayList<Long>()
    private var last = 0L
    private var running = false

    fun start() {
        if (running) return
        running = true
        last = 0L
        intervals.clear()
        Choreographer.getInstance().postFrameCallback(this)
    }

    fun stop() {
        running = false
        Choreographer.getInstance().removeFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        if (last != 0L) {
            intervals.add(frameTimeNanos - last)
            if (intervals.size >= windowFrames) {
                onStats(FrameMath.stats(intervals))
                intervals.clear()
            }
        }
        last = frameTimeNanos
        Choreographer.getInstance().postFrameCallback(this)
    }
}
