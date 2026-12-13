package ua.kpi.integration

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.practical_example_10.network.ApiClient
import ua.kpi.practical_example_10.network.LightingApi
import ua.kpi.practical_example_10.network.RetrofitLampRemoteDataSource
import ua.kpi.practical_example_10.network.dto.LampRequestDto
import ua.kpi.practical_example_10.network.fake.FakeLightingServer
import ua.kpi.practical_example_10.network.fake.NetworkMode
import ua.kpi.practical_example_10.network.safeApiCall
import ua.kpi.practical_example_10.network.safeUnitCall
import ua.kpi.practical_example_10.network.service
import ua.kpi.practical_example_10.network.toLamps
import ua.kpi.practical_example_11.auth.AuthApi
import ua.kpi.practical_example_11.auth.AuthApiTokenRefresher
import ua.kpi.practical_example_11.auth.AuthInterceptor
import ua.kpi.practical_example_11.auth.AuthRepository
import ua.kpi.practical_example_11.auth.InMemoryTokenStorage
import ua.kpi.practical_example_11.auth.SessionManager
import ua.kpi.practical_example_11.auth.SessionState
import ua.kpi.practical_example_11.auth.TokenRefresher
import ua.kpi.practical_example_11.auth.dto.RefreshRequestDto
import ua.kpi.practical_example_11.auth.fake.FakeAuthService
import ua.kpi.practical_example_11.auth.fake.JwtGuard
import ua.kpi.practical_example_9.data.local.InMemoryLampLocalDataSource
import ua.kpi.practical_example_9.data.repository.LightingRepositoryImpl
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.Outcome
import ua.kpi.practical_example_9.domain.errorOrNull
import ua.kpi.practical_example_9.domain.flatMap

class NetworkIntegrationTest {

    private fun openServer() = FakeLightingServer(baseLatencyMs = 0, timeoutDelayMs = 0, slowDelayMs = 0)

    private class Secured(
        val auth: FakeAuthService,
        val server: FakeLightingServer,
        val session: SessionManager,
        val client: ApiClient,
        val api: LightingApi,
        val authApi: AuthApi,
        val repository: AuthRepository
    )

    private fun secured(): Secured {
        val auth = FakeAuthService()
        val server = FakeLightingServer(
            guard = JwtGuard(auth),
            handlers = listOf(auth),
            baseLatencyMs = 0,
            timeoutDelayMs = 0,
            slowDelayMs = 0
        )
        val session = SessionManager(InMemoryTokenStorage())
        lateinit var refresher: TokenRefresher
        val client = ApiClient(server = server, interceptors = listOf(AuthInterceptor(session) { refresher }))
        val authApi: AuthApi = client.service()
        refresher = AuthApiTokenRefresher(session, { token -> authApi.refresh(RefreshRequestDto(token)).execute() })
        return Secured(auth, server, session, client, client.service(), authApi, AuthRepository(authApi, session, refresher))
    }

    @Test
    fun retrofit_parsesLampListThroughGson(): Unit = runBlocking<Unit> {
        val client = ApiClient(server = openServer())
        val api: LightingApi = client.service()

        val result = safeApiCall { api.getLamps(null) }.flatMap { it.toLamps() }

        assertEquals(6, (result as Outcome.Success).value.size)
        assertEquals("GET", client.callLog.records.value.first().method)
        assertEquals(200, client.callLog.records.value.first().code)
    }

    @Test
    fun retrofit_returnsRawJsonWhenAsked(): Unit = runBlocking<Unit> {
        val api: LightingApi = ApiClient(server = openServer()).service()
        val text = (safeApiCall { api.getLampsRaw() } as Outcome.Success).value.string()
        assertTrue(text.contains("nominal_power_w"))
    }

    @Test
    fun retrofit_handlesNoContentOnDelete(): Unit = runBlocking<Unit> {
        val server = openServer()
        val api: LightingApi = ApiClient(server = server).service()

        assertEquals(Outcome.Success(Unit), safeUnitCall { api.deleteLamp(1) })
        assertEquals(5, server.snapshot().size)
        assertTrue(safeUnitCall { api.deleteLamp(1) }.errorOrNull() is AppError.NotFound)
    }

    @Test
    fun retrofit_mapsValidationFailureWithFieldMessages(): Unit = runBlocking<Unit> {
        val api: LightingApi = ApiClient(server = openServer()).service()

        val error = safeApiCall {
            api.createLamp(LampRequestDto(name = "A", zone = "Підвал", nominalPowerW = 0.0, brightnessPercent = 120))
        }.errorOrNull() as AppError.Validation

        assertTrue(error.fields.containsKey("name"))
        assertTrue(error.fields.containsKey("zone"))
    }

    @Test
    fun networkProblems_becomeDomainErrors(): Unit = runBlocking<Unit> {
        val server = openServer()
        val api: LightingApi = ApiClient(server = server).service()

        server.setMode(NetworkMode.OFFLINE)
        assertEquals(AppError.NoConnection, safeApiCall { api.getLamps(null) }.errorOrNull())

        server.setMode(NetworkMode.TIMEOUT)
        assertEquals(AppError.Timeout, safeApiCall { api.getLamps(null) }.errorOrNull())

        server.setMode(NetworkMode.SERVER_ERROR)
        assertTrue(safeApiCall { api.getLamps(null) }.errorOrNull() is AppError.Server)

        server.setMode(NetworkMode.BAD_JSON)
        assertTrue(safeApiCall { api.getLamps(null) }.flatMap { it.toLamps() }.errorOrNull() is AppError.Parsing)

        server.setMode(NetworkMode.NORMAL)
        assertTrue(safeApiCall { api.getLamps(null) } is Outcome.Success)
    }

    @Test
    fun repository_worksEndToEndOverRetrofit(): Unit = runBlocking<Unit> {
        val api: LightingApi = ApiClient(server = openServer()).service()
        val local = InMemoryLampLocalDataSource()
        val repository = LightingRepositoryImpl(local, RetrofitLampRemoteDataSource(api))

        repository.refresh()
        assertEquals(6, repository.lamps.first().size)

        val first = repository.lamps.first().first()
        repository.update(first.copy(brightnessPercent = 12))
        assertEquals(12, local.getById(first.id)?.brightnessPercent)

        repository.delete(first.id)
        assertEquals(5, repository.lamps.first().size)
    }

    @Test
    fun protectedApi_rejectsAnonymousUsers(): Unit = runBlocking<Unit> {
        val s = secured()
        assertEquals(AppError.Unauthorized, safeApiCall { s.api.getLamps(null) }.errorOrNull())
    }

    @Test
    fun login_attachesTokenToLaterRequests(): Unit = runBlocking<Unit> {
        val s = secured()

        val login = s.repository.login("user", "user123")
        assertTrue(login is Outcome.Success)

        assertTrue(safeApiCall { s.api.getLamps(null) } is Outcome.Success)
        assertTrue(s.client.callLog.records.value.first().hasToken)
    }

    @Test
    fun wrongPassword_isReportedAsValidation(): Unit = runBlocking<Unit> {
        val s = secured()
        val error = s.repository.login("user", "wrong").errorOrNull()
        assertTrue(error is AppError.Validation)
        assertEquals(SessionState.SignedOut, s.session.sessionState.value)
    }

    @Test
    fun expiredAccessToken_isRefreshedTransparently(): Unit = runBlocking<Unit> {
        val s = secured()
        s.repository.login("user", "user123")
        val before = s.session.accessToken()

        s.auth.advanceTime(600)
        val result = safeApiCall { s.api.getLamps(null) }

        assertTrue(result is Outcome.Success)
        assertNotEquals(before, s.session.accessToken())
        assertTrue(s.session.sessionState.value is SessionState.SignedIn)
    }

    @Test
    fun expiredRefreshToken_endsTheSession(): Unit = runBlocking<Unit> {
        val s = secured()
        s.repository.login("user", "user123")

        s.auth.advanceTime(10_000)
        val result = safeApiCall { s.api.getLamps(null) }

        assertEquals(AppError.Unauthorized, result.errorOrNull())
        assertEquals(SessionState.SignedOut, s.session.sessionState.value)
    }

    @Test
    fun deleting_isForbiddenForOperatorsAndAllowedForAdmins(): Unit = runBlocking<Unit> {
        val operator = secured()
        operator.repository.login("user", "user123")
        assertEquals(AppError.Forbidden, safeUnitCall { operator.api.deleteLamp(1) }.errorOrNull())
        assertEquals(6, operator.server.snapshot().size)

        val admin = secured()
        admin.repository.login("admin", "admin123")
        assertEquals(Outcome.Success(Unit), safeUnitCall { admin.api.deleteLamp(1) })
        assertEquals(5, admin.server.snapshot().size)
    }

    @Test
    fun logout_revokesTheRefreshTokenOnTheServer(): Unit = runBlocking<Unit> {
        val s = secured()
        s.repository.login("user", "user123")
        val refreshToken = s.session.refreshToken()

        s.repository.logout()

        assertEquals(SessionState.SignedOut, s.session.sessionState.value)
        assertEquals(1, s.auth.revokedCount())
        val reuse = s.authApi.refresh(RefreshRequestDto(refreshToken)).execute()
        assertEquals(401, reuse.code())
    }
}
