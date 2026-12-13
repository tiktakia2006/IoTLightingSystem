package ua.kpi.practical_example_11.di

import android.app.Application
import ua.kpi.practical_example_10.network.ApiClient
import ua.kpi.practical_example_10.network.LightingApi
import ua.kpi.practical_example_10.network.RetrofitLampRemoteDataSource
import ua.kpi.practical_example_10.network.fake.FakeLightingServer
import ua.kpi.practical_example_10.network.service
import ua.kpi.practical_example_11.auth.AuthApi
import ua.kpi.practical_example_11.auth.AuthApiTokenRefresher
import ua.kpi.practical_example_11.auth.AuthInterceptor
import ua.kpi.practical_example_11.auth.AuthRepository
import ua.kpi.practical_example_11.auth.EncryptedTokenStorage
import ua.kpi.practical_example_11.auth.ProbeApi
import ua.kpi.practical_example_11.auth.SessionManager
import ua.kpi.practical_example_11.auth.TokenRefresher
import ua.kpi.practical_example_11.auth.dto.RefreshRequestDto
import ua.kpi.practical_example_11.auth.fake.FakeAuthService
import ua.kpi.practical_example_11.auth.fake.JwtGuard
import ua.kpi.practical_example_11.viewmodel.AuthViewModel
import ua.kpi.practical_example_11.viewmodel.ProbeViewModel
import ua.kpi.practical_example_9.data.local.IotCacheDatabase
import ua.kpi.practical_example_9.data.local.RoomLampLocalDataSource
import ua.kpi.practical_example_9.data.repository.LightingRepositoryImpl
import ua.kpi.practical_example_9.domain.OperationLog
import ua.kpi.practical_example_9.viewmodel.LampsViewModel

class Lab11Environment(
    val auth: FakeAuthService,
    val server: FakeLightingServer,
    val client: ApiClient,
    val lightingApi: LightingApi,
    val authApi: AuthApi,
    val probeApi: ProbeApi,
    val session: SessionManager,
    val authRepository: AuthRepository,
    val log: OperationLog
)

object Lab11Graph {
    @Volatile
    private var cached: Lab11Environment? = null

    fun environment(application: Application): Lab11Environment =
        cached ?: synchronized(this) {
            cached ?: create(application).also { cached = it }
        }

    fun create(application: Application): Lab11Environment {
        val log = OperationLog()
        val auth = FakeAuthService()
        val server = FakeLightingServer(guard = JwtGuard(auth), handlers = listOf(auth))
        val session = SessionManager(EncryptedTokenStorage(application))
        lateinit var refresher: TokenRefresher
        val client = ApiClient(
            server = server,
            interceptors = listOf(AuthInterceptor(session) { refresher })
        )
        val authApi: AuthApi = client.service()
        refresher = AuthApiTokenRefresher(
            session = session,
            callRefresh = { token -> authApi.refresh(RefreshRequestDto(token)).execute() },
            log = log
        )
        return Lab11Environment(
            auth = auth,
            server = server,
            client = client,
            lightingApi = client.service(),
            authApi = authApi,
            probeApi = client.service(),
            session = session,
            authRepository = AuthRepository(authApi, session, refresher, log),
            log = log
        )
    }

    fun authViewModel(application: Application): AuthViewModel {
        val env = environment(application)
        return AuthViewModel(env.authRepository, env.session, env.auth, env.log)
    }

    fun probeViewModel(application: Application): ProbeViewModel {
        val env = environment(application)
        return ProbeViewModel(env.lightingApi, env.probeApi, env.session, env.auth, env.client.callLog)
    }

    fun lampsViewModel(application: Application): LampsViewModel {
        val env = environment(application)
        val local = RoomLampLocalDataSource(IotCacheDatabase.get(application))
        val remote = RetrofitLampRemoteDataSource(env.lightingApi)
        return LampsViewModel(
            repository = LightingRepositoryImpl(local, remote, env.log),
            log = env.log,
            autoRefresh = false
        )
    }
}
