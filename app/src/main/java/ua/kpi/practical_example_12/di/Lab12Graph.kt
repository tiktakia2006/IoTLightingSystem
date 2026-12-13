package ua.kpi.practical_example_12.di

import android.app.Application
import ua.kpi.practical_example_10.network.RetrofitLampRemoteDataSource
import ua.kpi.practical_example_11.di.Lab11Environment
import ua.kpi.practical_example_11.di.Lab11Graph
import ua.kpi.practical_example_11.viewmodel.AuthViewModel
import ua.kpi.practical_example_12.error.AndroidConnectivityMonitor
import ua.kpi.practical_example_12.error.ConnectivityMonitor
import ua.kpi.practical_example_12.error.ErrorLabApis
import ua.kpi.practical_example_12.error.RetryPolicy
import ua.kpi.practical_example_12.error.RetryTracker
import ua.kpi.practical_example_12.error.RetryingRemoteDataSource
import ua.kpi.practical_example_12.error.SimulatedConnectivity
import ua.kpi.practical_example_12.viewmodel.ErrorLabViewModel
import ua.kpi.practical_example_12.viewmodel.RetryDemoViewModel
import ua.kpi.practical_example_9.data.local.IotCacheDatabase
import ua.kpi.practical_example_9.data.local.RoomLampLocalDataSource
import ua.kpi.practical_example_9.data.repository.LightingRepositoryImpl
import ua.kpi.practical_example_9.viewmodel.LampsViewModel

class Lab12Environment(
    val base: Lab11Environment,
    val tracker: RetryTracker,
    val connectivity: ConnectivityMonitor
)

object Lab12Graph {
    @Volatile
    private var cached: Lab12Environment? = null

    fun environment(application: Application): Lab12Environment =
        cached ?: synchronized(this) {
            cached ?: create(application).also { cached = it }
        }

    private fun create(application: Application): Lab12Environment {
        val base = Lab11Graph.create(application)
        val device = AndroidConnectivityMonitor(application)
        return Lab12Environment(
            base = base,
            tracker = RetryTracker(),
            connectivity = SimulatedConnectivity(device, base.server)
        )
    }

    fun authViewModel(application: Application): AuthViewModel {
        val env = environment(application).base
        return AuthViewModel(env.authRepository, env.session, env.auth, env.log)
    }

    fun errorLabViewModel(application: Application): ErrorLabViewModel {
        val env = environment(application).base
        return ErrorLabViewModel(env.server, ErrorLabApis(env.lightingApi, env.probeApi), env.client.callLog)
    }

    fun retryDemoViewModel(application: Application): RetryDemoViewModel {
        val env = environment(application).base
        return RetryDemoViewModel(env.server, env.lightingApi)
    }

    fun lampsViewModel(application: Application): LampsViewModel {
        val env = environment(application)
        val local = RoomLampLocalDataSource(IotCacheDatabase.get(application))
        val remote = RetryingRemoteDataSource(
            delegate = RetrofitLampRemoteDataSource(env.base.lightingApi),
            policy = RetryPolicy(),
            tracker = env.tracker,
            log = env.base.log
        )
        return LampsViewModel(
            repository = LightingRepositoryImpl(local, remote, env.base.log),
            log = env.base.log,
            autoRefresh = false
        )
    }
}
