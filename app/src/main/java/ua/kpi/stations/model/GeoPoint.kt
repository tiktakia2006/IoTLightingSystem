package ua.kpi.stations.model

data class GeoPoint(val latitude: Double, val longitude: Double) {
    init {
        require(latitude in -90.0..90.0) { "Широта має бути в межах від -90 до 90" }
        require(longitude in -180.0..180.0) { "Довгота має бути в межах від -180 до 180" }
    }
}

data class GeoBounds(
    val south: Double,
    val west: Double,
    val north: Double,
    val east: Double
) {
    val center: GeoPoint
        get() = GeoPoint((south + north) / 2.0, (west + east) / 2.0)

    operator fun contains(point: GeoPoint): Boolean =
        point.latitude in south..north && point.longitude in west..east

    companion object {
        fun of(points: Collection<GeoPoint>): GeoBounds? {
            if (points.isEmpty()) return null
            return GeoBounds(
                south = points.minOf { it.latitude },
                west = points.minOf { it.longitude },
                north = points.maxOf { it.latitude },
                east = points.maxOf { it.longitude }
            )
        }
    }
}
