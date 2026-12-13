package ua.kpi.notifications.push.dto

import com.google.gson.annotations.SerializedName

data class PushDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("topic") val topic: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("body") val body: String? = null,
    @SerializedName("stationId") val stationId: Long? = null,
    @SerializedName("priority") val priority: String? = null
)
