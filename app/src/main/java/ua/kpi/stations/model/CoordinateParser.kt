package ua.kpi.stations.model

sealed interface CoordinateInput {
    object Auto : CoordinateInput
    data class Valid(val point: GeoPoint) : CoordinateInput
    data class Invalid(val message: String) : CoordinateInput
}

object CoordinateParser {
    fun parse(latitude: String, longitude: String): CoordinateInput {
        if (latitude.isBlank() && longitude.isBlank()) return CoordinateInput.Auto
        val lat = latitude.trim().replace(',', '.').toDoubleOrNull()
        val lon = longitude.trim().replace(',', '.').toDoubleOrNull()
        return when {
            lat == null || lon == null || lat.isNaN() || lon.isNaN() ->
                CoordinateInput.Invalid("Введіть обидві координати числами")
            lat < -90.0 || lat > 90.0 -> CoordinateInput.Invalid("Широта має бути в межах від -90 до 90")
            lon < -180.0 || lon > 180.0 -> CoordinateInput.Invalid("Довгота має бути в межах від -180 до 180")
            else -> CoordinateInput.Valid(GeoPoint(lat, lon))
        }
    }
}
