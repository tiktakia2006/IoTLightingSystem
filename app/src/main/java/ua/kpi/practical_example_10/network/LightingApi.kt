package ua.kpi.practical_example_10.network

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import ua.kpi.practical_example_10.network.dto.ApplyModeDto
import ua.kpi.practical_example_10.network.dto.LampDto
import ua.kpi.practical_example_10.network.dto.LampListDto
import ua.kpi.practical_example_10.network.dto.LampRequestDto
import ua.kpi.practical_example_10.network.dto.LampStatePatchDto
import ua.kpi.practical_example_10.network.dto.TelemetryDto

interface LightingApi {

    @GET("lamps")
    suspend fun getLamps(@Query("zone") zone: String?): Response<LampListDto>

    @GET("lamps")
    suspend fun getLampsRaw(): Response<ResponseBody>

    @GET("lamps/{id}")
    suspend fun getLamp(@Path("id") id: Long): Response<LampDto>

    @POST("lamps")
    suspend fun createLamp(@Body body: LampRequestDto): Response<LampDto>

    @PUT("lamps/{id}")
    suspend fun updateLamp(@Path("id") id: Long, @Body body: LampRequestDto): Response<LampDto>

    @PATCH("lamps/{id}/state")
    suspend fun patchState(@Path("id") id: Long, @Body body: LampStatePatchDto): Response<LampDto>

    @DELETE("lamps/{id}")
    suspend fun deleteLamp(@Path("id") id: Long): Response<Unit>

    @POST("modes/apply")
    suspend fun applyMode(@Body body: ApplyModeDto): Response<LampListDto>

    @GET("lamps/telemetry")
    suspend fun getTelemetry(): Response<TelemetryDto>
}
