package ua.kpi.practical_example_11.auth

import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Path
import ua.kpi.practical_example_11.auth.dto.LoginRequestDto
import ua.kpi.practical_example_11.auth.dto.RefreshRequestDto
import ua.kpi.practical_example_11.auth.dto.TokenResponseDto
import ua.kpi.practical_example_11.auth.dto.UserDto

interface AuthApi {

    @Headers("No-Auth: true")
    @POST("auth/login")
    suspend fun login(@Body body: LoginRequestDto): Response<TokenResponseDto>

    @Headers("No-Auth: true")
    @POST("auth/refresh")
    fun refresh(@Body body: RefreshRequestDto): Call<TokenResponseDto>

    @Headers("No-Auth: true")
    @POST("auth/logout")
    suspend fun logout(@Body body: RefreshRequestDto): Response<Unit>

    @GET("auth/me")
    suspend fun me(): Response<UserDto>
}

interface ProbeApi {

    @GET("lamps")
    suspend fun lampsWithToken(@Header("Authorization") bearer: String): Response<ResponseBody>

    @Headers("No-Auth: true")
    @GET("lamps")
    suspend fun lampsWithoutToken(): Response<ResponseBody>

    @DELETE("lamps/{id}")
    suspend fun deleteLamp(@Path("id") id: Long): Response<Unit>
}
