package ua.kpi.stations.geo

import ua.kpi.stations.model.GeoPoint
import ua.kpi.stations.model.LightingStation

data class StationDistance(
    val station: LightingStation,
    val distanceM: Double,
    val bearingDeg: Double
) {
    val direction: String
        get() = GeoMath.compassDirection(bearingDeg)
}

object Proximity {

    fun distances(origin: GeoPoint, stations: List<LightingStation>): List<StationDistance> =
        stations
            .map { station ->
                StationDistance(
                    station = station,
                    distanceM = GeoMath.distanceMeters(origin, station.location),
                    bearingDeg = GeoMath.bearingDegrees(origin, station.location)
                )
            }
            .sortedBy { it.distanceM }

    fun nearest(origin: GeoPoint, stations: List<LightingStation>): StationDistance? =
        distances(origin, stations).firstOrNull()

    fun within(origin: GeoPoint, stations: List<LightingStation>, radiusM: Double): List<StationDistance> =
        distances(origin, stations).filter { it.distanceM <= radiusM }
}

enum class GeofenceKind(val title: String) {
    ENTER("Ви біля станції"),
    EXIT("Ви віддалилися від станції")
}

data class GeofenceEvent(
    val kind: GeofenceKind,
    val station: LightingStation,
    val timestamp: Long,
    val distanceM: Double
)

class GeofenceMonitor(
    private val enterRadiusM: Double = 150.0,
    private val exitRadiusM: Double = 200.0
) {
    private val inside = HashSet<Long>()

    init {
        require(exitRadiusM >= enterRadiusM) { "Радіус виходу не може бути меншим за радіус входу" }
    }

    val insideIds: Set<Long>
        get() = inside.toSet()

    fun update(location: GeoPoint, stations: List<LightingStation>, timestamp: Long): List<GeofenceEvent> {
        val events = ArrayList<GeofenceEvent>()
        for (station in stations) {
            val distance = GeoMath.distanceMeters(location, station.location)
            val wasInside = station.id in inside
            if (!wasInside && distance <= enterRadiusM) {
                inside.add(station.id)
                events.add(GeofenceEvent(GeofenceKind.ENTER, station, timestamp, distance))
            } else if (wasInside && distance > exitRadiusM) {
                inside.remove(station.id)
                events.add(GeofenceEvent(GeofenceKind.EXIT, station, timestamp, distance))
            }
        }
        inside.retainAll(stations.map { it.id }.toSet())
        return events
    }

    fun reset() {
        inside.clear()
    }
}
