package ua.kpi.stations.geo

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import ua.kpi.stations.model.GeoPoint

object GeoMath {
    const val EARTH_RADIUS_M = 6_371_008.8

    fun distanceMeters(from: GeoPoint, to: GeoPoint): Double {
        val lat1 = Math.toRadians(from.latitude)
        val lat2 = Math.toRadians(to.latitude)
        val dLat = lat2 - lat1
        val dLon = Math.toRadians(to.longitude - from.longitude)
        val a = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS_M * atan2(sqrt(a), sqrt(1 - a))
    }

    fun bearingDegrees(from: GeoPoint, to: GeoPoint): Double {
        val lat1 = Math.toRadians(from.latitude)
        val lat2 = Math.toRadians(to.latitude)
        val dLon = Math.toRadians(to.longitude - from.longitude)
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    fun compassDirection(bearing: Double): String {
        val names = listOf(
            "північ", "північний схід", "схід", "південний схід",
            "південь", "південний захід", "захід", "північний захід"
        )
        val normalized = ((bearing % 360.0) + 360.0) % 360.0
        return names[((normalized + 22.5) / 45.0).toInt() % names.size]
    }

    fun interpolate(from: GeoPoint, to: GeoPoint, fraction: Double): GeoPoint {
        val t = fraction.coerceIn(0.0, 1.0)
        return GeoPoint(
            latitude = from.latitude + (to.latitude - from.latitude) * t,
            longitude = from.longitude + (to.longitude - from.longitude) * t
        )
    }

    fun metersPerPixel(latitude: Double, zoom: Double, tileSizePx: Double): Double {
        val circumference = 2 * PI * EARTH_RADIUS_M
        return circumference * cos(Math.toRadians(latitude)) / (tileSizePx * 2.0.pow(zoom))
    }

    fun roundScaleMeters(maxMeters: Double): Int {
        if (maxMeters < 1.0) return 1
        val magnitude = 10.0.pow(floor(log10(maxMeters)))
        val step = listOf(5.0, 2.0, 1.0).firstOrNull { it * magnitude <= maxMeters } ?: 1.0
        return (step * magnitude).roundToInt().coerceAtLeast(1)
    }
}
