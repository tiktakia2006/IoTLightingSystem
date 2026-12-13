package ua.kpi.practical_example_11

import java.io.IOException
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Call
import retrofit2.Response
import ua.kpi.practical_example_11.auth.AuthApi
import ua.kpi.practical_example_11.auth.AuthApiTokenRefresher
import ua.kpi.practical_example_11.auth.AuthRepository
import ua.kpi.practical_example_11.auth.InMemoryTokenStorage
import ua.kpi.practical_example_11.auth.JwtClaims
import ua.kpi.practical_example_11.auth.JwtCodec
import ua.kpi.practical_example_11.auth.SessionManager
import ua.kpi.practical_example_11.auth.SessionState
import ua.kpi.practical_example_11.auth.TokenPair
import ua.kpi.practical_example_11.auth.TokenType
import ua.kpi.practical_example_11.auth.UserRole
import ua.kpi.practical_example_11.auth.dto.LoginRequestDto
import ua.kpi.practical_example_11.auth.dto.RefreshRequestDto
import ua.kpi.practical_example_11.auth.dto.TokenResponseDto
import ua.kpi.practical_example_11.auth.dto.UserDto
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.Outcome
import ua.kpi.practical_example_9.domain.errorOrNull

class TokenRefresherAndRepositoryTest {

    private fun jwt(type: String, id: String, exp: Long = 5_000_000_000L) = JwtCodec.sign(
        JwtClaims("u-2", "user", "Оператор", UserRole.USER, type, 1, exp, id),
        "s"
    )

    private fun tokenDto(n: Int) = TokenResponseDto(
        accessToken = jwt(TokenType.ACCESS, "a$n"),
        refreshToken = jwt(TokenType.REFRESH, "r$n"),
        tokenType = "Bearer",
        expiresIn = 90,
        user = UserDto("u-2", "user", "Оператор", "USER")
    )

    private fun signedInSession(): SessionManager {
        val session = SessionManager(InMemoryTokenStorage())
        val dto = tokenDto(0)
        session.setTokens(TokenPair(dto.accessToken!!, dto.refreshToken!!))
        return session
    }

    private fun errorBody() = "{}".toResponseBody("application/json".toMediaType())

    @Test
    fun refresh_storesNewTokensOnSuccess() {
        val session = signedInSession()
        val oldAccess = session.accessToken()
        var calls = 0
        val refresher = AuthApiTokenRefresher(session, { calls++; Response.success(tokenDto(1)) })

        val result = refresher.refresh(oldAccess)

        assertEquals(Outcome.Success(Unit), result)
        assertEquals(1, calls)
        assertTrue(session.accessToken() != oldAccess)
    }

    @Test
    fun refresh_isSkippedWhenAnotherThreadAlreadyReplacedTheToken(): Unit {
        val session = signedInSession()
        var calls = 0
        val refresher = AuthApiTokenRefresher(session, { calls++; Response.success(tokenDto(1)) })

        val result = refresher.refresh("some-older-token")

        assertEquals(Outcome.Success(Unit), result)
        assertEquals(0, calls)
    }

    @Test
    fun refresh_withNullIsForcedAndAlwaysCallsTheServer() {
        val session = signedInSession()
        var calls = 0
        val refresher = AuthApiTokenRefresher(session, { calls++; Response.success(tokenDto(2)) })
        refresher.refresh(null)
        assertEquals(1, calls)
    }

    @Test
    fun refresh_signsOutWhenServerRejectsTheRefreshToken() {
        val session = signedInSession()
        val refresher = AuthApiTokenRefresher(session, { Response.error(401, errorBody()) })

        val result = refresher.refresh(session.accessToken())

        assertEquals(AppError.Unauthorized, result.errorOrNull())
        assertEquals(SessionState.SignedOut, session.sessionState.value)
    }

    @Test
    fun refresh_keepsSessionOnServerOrNetworkProblems() {
        val session = signedInSession()
        val serverDown = AuthApiTokenRefresher(session, { Response.error(503, errorBody()) })
        assertEquals(AppError.Server(503), serverDown.refresh(session.accessToken()).errorOrNull())
        assertTrue(session.sessionState.value is SessionState.SignedIn)

        val offline = AuthApiTokenRefresher(session, { throw IOException("down") })
        assertEquals(AppError.NoConnection, offline.refresh(session.accessToken()).errorOrNull())
        assertTrue(session.sessionState.value is SessionState.SignedIn)
    }

    @Test
    fun refresh_withoutSession_isUnauthorized() {
        val session = SessionManager(InMemoryTokenStorage())
        val refresher = AuthApiTokenRefresher(session, { Response.success(tokenDto(1)) })
        assertEquals(AppError.Unauthorized, refresher.refresh(null).errorOrNull())
    }

    @Test
    fun refresh_withBrokenResponse_signsOut() {
        val session = signedInSession()
        val refresher = AuthApiTokenRefresher(session, { Response.success(TokenResponseDto()) })
        assertTrue(refresher.refresh(null).errorOrNull() is AppError.Parsing)
        assertEquals(SessionState.SignedOut, session.sessionState.value)
    }

    private class FakeAuthApi(
        var loginResponse: () -> Response<TokenResponseDto>,
        var meResponse: () -> Response<UserDto> = { Response.success(UserDto("u-2", "user", "Оператор", "USER")) }
    ) : AuthApi {
        var loginCalls = 0
        var logoutCalls = 0

        override suspend fun login(body: LoginRequestDto): Response<TokenResponseDto> {
            loginCalls++
            return loginResponse()
        }

        override fun refresh(body: RefreshRequestDto): Call<TokenResponseDto> =
            throw UnsupportedOperationException()

        override suspend fun logout(body: RefreshRequestDto): Response<Unit> {
            logoutCalls++
            return Response.success(null)
        }

        override suspend fun me(): Response<UserDto> = meResponse()
    }

    private fun repository(api: FakeAuthApi, session: SessionManager): AuthRepository {
        val refresher = AuthApiTokenRefresher(session, { Response.success(tokenDto(9)) })
        return AuthRepository(api, session, refresher)
    }

    @Test
    fun login_signsInOnSuccess(): Unit = runBlocking<Unit> {
        val session = SessionManager(InMemoryTokenStorage())
        val api = FakeAuthApi({ Response.success(tokenDto(1)) })

        val result = repository(api, session).login("  user ", "user123")

        val user = (result as Outcome.Success).value
        assertEquals("user", user.username)
        assertTrue(session.sessionState.value is SessionState.SignedIn)
    }

    @Test
    fun login_withBlankInput_doesNotCallTheServer(): Unit = runBlocking<Unit> {
        val session = SessionManager(InMemoryTokenStorage())
        val api = FakeAuthApi({ Response.success(tokenDto(1)) })

        val result = repository(api, session).login("", "x")

        assertTrue(result.errorOrNull() is AppError.Validation)
        assertEquals(0, api.loginCalls)
    }

    @Test
    fun login_withWrongCredentials_explainsTheProblem(): Unit = runBlocking<Unit> {
        val session = SessionManager(InMemoryTokenStorage())
        val api = FakeAuthApi({ Response.error(401, errorBody()) })

        val error = repository(api, session).login("user", "bad").errorOrNull() as AppError.Validation

        assertEquals("Невірний логін або пароль", error.details)
        assertEquals(SessionState.SignedOut, session.sessionState.value)
    }

    @Test
    fun login_reportsNetworkAndFormatProblems(): Unit = runBlocking<Unit> {
        val session = SessionManager(InMemoryTokenStorage())
        val offline = FakeAuthApi({ throw IOException("down") })
        assertEquals(AppError.NoConnection, repository(offline, session).login("user", "p").errorOrNull())

        val broken = FakeAuthApi({ Response.success(TokenResponseDto()) })
        assertTrue(repository(broken, session).login("user", "p").errorOrNull() is AppError.Parsing)
    }

    @Test
    fun logout_notifiesServerAndClearsSession(): Unit = runBlocking<Unit> {
        val session = signedInSession()
        val api = FakeAuthApi({ Response.success(tokenDto(1)) })

        repository(api, session).logout()

        assertEquals(1, api.logoutCalls)
        assertEquals(SessionState.SignedOut, session.sessionState.value)
        assertNull(session.refreshToken())
    }

    @Test
    fun me_mapsProfileOrReportsBrokenProfile(): Unit = runBlocking<Unit> {
        val session = signedInSession()
        val api = FakeAuthApi({ Response.success(tokenDto(1)) })
        val profile = (repository(api, session).me() as Outcome.Success).value
        assertEquals("user", profile.username)

        api.meResponse = { Response.success(UserDto()) }
        assertNotNull(repository(api, session).me().errorOrNull())
    }
}
