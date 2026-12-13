package ua.kpi.practical_example_10.di

import android.app.Application
import ua.kpi.practical_example_10.network.ApiClient
import ua.kpi.practical_example_10.network.LightingApi
import ua.kpi.practical_example_10.network.RetrofitLampRemoteDataSource
import ua.kpi.practical_example_10.network.fake.FakeLightingServer
import ua.kpi.practical_example_10.network.service
import ua.kpi.practical_example_10.viewmodel.ApiDemoViewModel
import ua.kpi.practical_example_9.data.local.IotCacheDatabase
import ua.kpi.practical_example_9.data.local.RoomLampLocalDataSource
import ua.kpi.practical_example_9.data.repository.LightingRepositoryImpl
import ua.kpi.practical_example_9.domain.OperationLog
import ua.kpi.practical_example_9.viewmodel.LampsViewModel

class Lab10Environment(
    val server: FakeLightingServer,
    val client: ApiClient,
    val api: LightingApi
)

object Lab10Graph {
    val environment: Lab10Environment by lazy {
        val server = FakeLightingServer()
        val client = ApiClient(server = server)
        Lab10Environment(server, client, client.service())
    }

    fun apiDemoViewModel(): ApiDemoViewModel =
        ApiDemoViewModel(environment.api, environment.client.callLog)

    fun lampsViewModel(application: Application): LampsViewModel {
        val log = OperationLog()
        val local = RoomLampLocalDataSource(IotCacheDatabase.get(application))
        val remote = RetrofitLampRemoteDataSource(environment.api)
        return LampsViewModel(LightingRepositoryImpl(local, remote, log), log)
    }
}
