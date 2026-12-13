package ua.kpi.practical_example_10.network.dto

import com.google.gson.annotations.SerializedName

data class LampDto(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("zone") val zone: String? = null,
    @SerializedName("nominal_power_w") val nominalPowerW: Double? = null,
    @SerializedName("brightness_percent") val brightnessPercent: Int? = null,
    @SerializedName("is_on") val isOn: Boolean? = null,
    @SerializedName("hours_per_day") val hoursPerDay: Double? = null,
    @SerializedName("motion_sensor") val motionSensor: Boolean? = null,
    @SerializedName("mode") val mode: String? = null
)

data class LampListDto(
    @SerializedName("lamps") val lamps: List<LampDto?>? = null,
    @SerializedName("total") val total: Int? = null,
    @SerializedName("updated_at") val updatedAt: String? = null
)

data class LampRequestDto(
    @SerializedName("name") val name: String? = null,
    @SerializedName("zone") val zone: String? = null,
    @SerializedName("nominal_power_w") val nominalPowerW: Double? = null,
    @SerializedName("brightness_percent") val brightnessPercent: Int? = null,
    @SerializedName("is_on") val isOn: Boolean? = null,
    @SerializedName("hours_per_day") val hoursPerDay: Double? = null,
    @SerializedName("motion_sensor") val motionSensor: Boolean? = null,
    @SerializedName("mode") val mode: String? = null
)

data class LampStatePatchDto(
    @SerializedName("is_on") val isOn: Boolean? = null,
    @SerializedName("brightness_percent") val brightnessPercent: Int? = null
)

data class ApplyModeDto(
    @SerializedName("mode") val mode: String? = null
)

data class TelemetryItemDto(
    @SerializedName("lamp_id") val lampId: Long? = null,
    @SerializedName("lamp_name") val lampName: String? = null,
    @SerializedName("power_w") val powerW: Double? = null,
    @SerializedName("brightness_percent") val brightnessPercent: Int? = null
)

data class TelemetryDto(
    @SerializedName("items") val items: List<TelemetryItemDto?>? = null,
    @SerializedName("total_power_w") val totalPowerW: Double? = null,
    @SerializedName("generated_at") val generatedAt: Long? = null
)

data class ErrorBodyDto(
    @SerializedName("code") val code: String? = null,
    @SerializedName("message") val message: String? = null,
    @SerializedName("fields") val fields: Map<String, String>? = null
)

data class ErrorEnvelopeDto(
    @SerializedName("error") val error: ErrorBodyDto? = null
)
