package ua.kpi.practical_example_16.location

import kotlinx.coroutines.flow.Flow
import ua.kpi.stations.geo.GeoMath
import ua.kpi.stations.model.GeoPoint

data class UserLocation(
    val point: GeoPoint,
    val accuracyM: Float? = null,
    val speedMps: Float? = null,
    val timestamp: Long = 0L,
    val simulated: Boolean = false
)

interface LocationSource {
    val title: String

    fun updates(intervalMs: Long): Flow<UserLocation>

    suspend fun lastKnown(): UserLocation?
}

class RouteWalker(private val route: List<GeoPoint>, private val speedMps: Double) {
    private var index = 0
    private var position: GeoPoint

    init {
        require(route.size >= 2) { "Маршрут має містити щонайменше дві точки" }
        require(speedMps > 0.0) { "Швидкість має бути додатною" }
        position = route.first()
    }

    val current: GeoPoint
        get() = position

    fun step(dtSeconds: Double): GeoPoint {
        var remaining = speedMps * dtSeconds
        var guard = 0
        while (remaining > 0.0 && guard < route.size * 2) {
            guard++
            val target = route[(index + 1) % route.size]
            val distance = GeoMath.distanceMeters(position, target)
            if (distance <= remaining) {
                position = target
                remaining -= distance
                index = (index + 1) % route.size
            } else {
                position = GeoMath.interpolate(position, target, remaining / distance)
                remaining = 0.0
            }
        }
        return position
    }
}
