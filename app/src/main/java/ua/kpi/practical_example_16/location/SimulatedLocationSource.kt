package ua.kpi.practical_example_16.location

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import ua.kpi.stations.model.GeoPoint

class SimulatedLocationSource(
    private val route: List<GeoPoint>,
    private val speedMps: Double = 35.0,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : LocationSource {

    override val title: String = "Симуляція маршруту"

    override fun updates(intervalMs: Long): Flow<UserLocation> = flow {
        val walker = RouteWalker(route, speedMps)
        while (true) {
            val point = walker.step(intervalMs / 1000.0)
            emit(
                UserLocation(
                    point = point,
                    accuracyM = SIMULATED_ACCURACY_M,
                    speedMps = speedMps.toFloat(),
                    timestamp = clock(),
                    simulated = true
                )
            )
            delay(intervalMs)
        }
    }

    override suspend fun lastKnown(): UserLocation =
        UserLocation(route.first(), SIMULATED_ACCURACY_M, 0f, clock(), simulated = true)

    private companion object {
        const val SIMULATED_ACCURACY_M = 8f
    }
}
