package ua.kpi.dataexchange.dto

data class StationDto(
    val id: Long? = null,
    val code: String? = null,
    val name: String? = null,
    val district: String? = null,
    val address: String? = null,
    val type: String? = null,
    val status: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val lampCount: Int? = null,
    val ratedPowerKw: Double? = null,
    val loadPercent: Int? = null,
    val mode: String? = null,
    val lastSeenMinutes: Int? = null
)

data class StationExportDto(
    val schema: Int? = null,
    val exportedAt: String? = null,
    val app: String? = null,
    val count: Int? = null,
    val stations: List<StationDto>? = null
)
