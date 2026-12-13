package ua.kpi.practical_example_10.network

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import java.util.concurrent.TimeUnit
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import ua.kpi.practical_example_10.network.fake.FakeBackendInterceptor
import ua.kpi.practical_example_10.network.fake.FakeLightingServer
import ua.kpi.practical_example_10.network.log.CallLog
import ua.kpi.practical_example_10.network.log.CallLogInterceptor

data class NetworkConfig(
    val baseUrl: String = DEFAULT_BASE_URL,
    val useFakeBackend: Boolean = true,
    val connectTimeoutSec: Long = 10,
    val readTimeoutSec: Long = 15
) {
    companion object {
        const val DEFAULT_BASE_URL = "https://iot-hub.example/api/v1/"
        const val EMULATOR_BASE_URL = "http://10.0.2.2:8080/api/v1/"
    }
}

class ApiClient(
    config: NetworkConfig = NetworkConfig(),
    val server: FakeLightingServer? = FakeLightingServer(),
    interceptors: List<Interceptor> = emptyList(),
    val callLog: CallLog = CallLog()
) {
    val gson: Gson = GsonBuilder().create()
    val okHttp: OkHttpClient
    val retrofit: Retrofit

    init {
        val builder = OkHttpClient.Builder()
            .connectTimeout(config.connectTimeoutSec, TimeUnit.SECONDS)
            .readTimeout(config.readTimeoutSec, TimeUnit.SECONDS)
            .addInterceptor(CallLogInterceptor(callLog))
        interceptors.forEach { builder.addInterceptor(it) }
        if (config.useFakeBackend && server != null) {
            builder.addInterceptor(FakeBackendInterceptor(server))
        }
        okHttp = builder.build()
        retrofit = Retrofit.Builder()
            .baseUrl(config.baseUrl)
            .client(okHttp)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    fun <T> create(service: Class<T>): T = retrofit.create(service)
}

inline fun <reified T> ApiClient.service(): T = create(T::class.java)
