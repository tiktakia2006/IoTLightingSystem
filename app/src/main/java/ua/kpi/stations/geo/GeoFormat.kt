package ua.kpi.stations.geo

import java.util.Locale
import ua.kpi.stations.model.GeoPoint

private val UK: Locale = Locale.forLanguageTag("uk-UA")

fun formatDistance(meters: Double): String = when {
    meters < 1.0 -> "менше 1 м"
    meters < 1_000.0 -> "${meters.toInt()} м"
    meters < 10_000.0 -> String.format(UK, "%.1f км", meters / 1_000.0)
    else -> String.format(UK, "%.0f км", meters / 1_000.0)
}

fun formatCoordinates(point: GeoPoint): String =
    String.format(UK, "%.5f° пн. ш., %.5f° сх. д.", point.latitude, point.longitude)

fun formatAccuracy(meters: Float?): String =
    if (meters == null) "точність невідома" else "±${meters.toInt()} м"

fun formatScale(meters: Int): String = if (meters >= 1_000) "${meters / 1_000} км" else "$meters м"
