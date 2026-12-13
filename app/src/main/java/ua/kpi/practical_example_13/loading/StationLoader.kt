package ua.kpi.practical_example_13.loading

import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import ua.kpi.practical_example_13.telemetry.SimulatedTelemetrySource
import ua.kpi.practical_example_13.telemetry.TelemetrySample
import ua.kpi.stations.model.LightingStation

enum class LoadStrategy(val title: String, val description: String) {
    SEQUENTIAL("Послідовно", "Один запит за одним"),
    PARALLEL("Паралельно (async)", "Усі запити одночасно, результати збирає awaitAll"),
    LIMITED("До 3 одночасно", "Semaphore обмежує навантаження на сервер"),
    FAIL_FAST("coroutineScope", "Перша помилка скасовує всі інші запити"),
    SUPERVISED("supervisorScope", "Збій однієї станції не зачіпає решту")
}

data class LoadReport(
    val strategy: LoadStrategy,
    val requested: Int,
    val loaded: Int,
    val failed: Int,
    val elapsedMs: Long
) {
    val cancelled: Int
        get() = (requested - loaded - failed).coerceAtLeast(0)
}

class StationReadingApi(
    private val latencyMs: Long = 300,
    private val failing: Set<Long> = emptySet(),
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    suspend fun read(station: LightingStation): TelemetrySample {
        delay(latencyMs)
        if (station.id in failing) throw IOException("Станція ${station.code} не відповіла")
        return SimulatedTelemetrySource.sampleAt(station, tick = 0, noise = 0.0, timestamp = clock())
    }
}

class StationLoader(
    private val read: suspend (LightingStation) -> TelemetrySample,
    private val now: () -> Long = { System.currentTimeMillis() },
    private val parallelLimit: Int = 3
) {

    suspend fun load(stations: List<LightingStation>, strategy: LoadStrategy): LoadReport {
        val started = now()
        val loaded = AtomicInteger()
        val failed = AtomicInteger()

        suspend fun attempt(station: LightingStation) {
            try {
                read(station)
                loaded.incrementAndGet()
            } catch (e: IOException) {
                failed.incrementAndGet()
            }
        }

        when (strategy) {
            LoadStrategy.SEQUENTIAL -> stations.forEach { attempt(it) }
            LoadStrategy.PARALLEL -> coroutineScope {
                stations.map { station -> async { attempt(station) } }.awaitAll()
            }
            LoadStrategy.LIMITED -> {
                val gate = Semaphore(parallelLimit)
                coroutineScope {
                    stations.map { station -> async { gate.withPermit { attempt(station) } } }.awaitAll()
                }
            }
            LoadStrategy.FAIL_FAST -> try {
                coroutineScope {
                    stations.map { station ->
                        async {
                            read(station)
                            loaded.incrementAndGet()
                        }
                    }.awaitAll()
                }
            } catch (e: IOException) {
                failed.incrementAndGet()
            }
            LoadStrategy.SUPERVISED -> supervisorScope {
                val jobs = stations.map { station -> async { read(station) } }
                for (job in jobs) {
                    try {
                        job.await()
                        loaded.incrementAndGet()
                    } catch (e: IOException) {
                        failed.incrementAndGet()
                    }
                }
            }
        }
        return LoadReport(strategy, stations.size, loaded.get(), failed.get(), now() - started)
    }
}
