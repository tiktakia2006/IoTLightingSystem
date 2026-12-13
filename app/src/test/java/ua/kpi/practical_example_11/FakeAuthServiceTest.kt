package ua.kpi.practical_example_11

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.practical_example_10.network.dto.ErrorEnvelopeDto
import ua.kpi.practical_example_10.network.fake.FakeLightingServer
import ua.kpi.practical_example_10.network.fake.FakeRequest
import ua.kpi.practical_example_10.network.fake.FakeResponse
import ua.kpi.practical_example_11.auth.JwtCodec
import ua.kpi.practical_example_11.auth.JwtVerification
import ua.kpi.practical_example_11.auth.TokenType
import ua.kpi.practical_example_11.auth.UserRole
import ua.kpi.practical_example_11.auth.dto.TokenResponseDto
import ua.kpi.practical_example_11.auth.dto.UserDto
import ua.kpi.practical_example_11.auth.fake.DemoAccounts
import ua.kpi.practical_example_11.auth.fake.FakeAuthService
import ua.kpi.practical_example_11.auth.fake.JwtGuard

class FakeAuthServiceTest {

    private val gson = Gson()
    private var nowMs = 1_000_000L

    private val auth = FakeAuthService(clock = { nowMs })
    private val server = FakeLightingServer(
        guard = JwtGuard(auth),
        handlers = listOf(auth),
        baseLatencyMs = 0
    )

    private fun call(
        method: String,
        path: String,
        body: String? = null,
        token: String? = null
    ): FakeResponse {
        val headers = if (token == null) emptyMap() else mapOf("authorization" to "Bearer $token")
        return server.handle(FakeRequest(method, "/api/v1/$path", emptyMap(), headers, body))
    }

    private fun login(username: String, password: String): FakeResponse =
        call("POST", "auth/login", """{"username":"$username","password":"$password"}""")

    private fun tokens(response: FakeResponse): TokenResponseDto =
        gson.fromJson(response.body, TokenResponseDto::class.java)

    private fun errorCode(response: FakeResponse): String? =
        gson.fromJson(response.body, ErrorEnvelopeDto::class.java).error?.code

    @Test
    fun login_returnsVerifiableTokensAndUser() {
        val response = login("admin", "admin123")
        assertEquals(200, response.code)
        val dto = tokens(response)
        assertEquals("Bearer", dto.tokenType)
        assertEquals(90L, dto.expiresIn)
        assertEquals("admin", dto.user!!.username)
        assertEquals("ADMIN", dto.user!!.role)

        val access = JwtCodec.verify(dto.accessToken!!, FakeAuthService.DEFAULT_SECRET, auth.nowSec(), TokenType.ACCESS)
        val refresh = JwtCodec.verify(dto.refreshToken!!, FakeAuthService.DEFAULT_SECRET, auth.nowSec(), TokenType.REFRESH)
        assertTrue(access is JwtVerification.Valid)
        assertTrue(refresh is JwtVerification.Valid)
    }

    @Test
    fun login_isCaseInsensitiveForUsernameOnly() {
        assertEquals(200, login("ADMIN", "admin123").code)
        assertEquals(401, login("admin", "ADMIN123").code)
    }

    @Test
    fun login_withWrongPassword_returns401() {
        val response = login("admin", "nope")
        assertEquals(401, response.code)
        assertEquals("invalid_credentials", errorCode(response))
    }

    @Test
    fun login_withBlankFields_returns422WithFields() {
        val response = login("", "")
        assertEquals(422, response.code)
        val fields = gson.fromJson(response.body, ErrorEnvelopeDto::class.java).error!!.fields!!
        assertEquals(setOf("username", "password"), fields.keys)
        assertEquals(400, call("POST", "auth/login", null).code)
    }

    @Test
    fun refresh_rotatesTokens_andRejectsReuse() {
        val first = tokens(login("user", "user123"))
        val refreshBody = """{"refresh_token":"${first.refreshToken}"}"""

        val second = call("POST", "auth/refresh", refreshBody)
        assertEquals(200, second.code)
        assertNotEquals(first.refreshToken, tokens(second).refreshToken)

        val reused = call("POST", "auth/refresh", refreshBody)
        assertEquals(401, reused.code)
        assertEquals("invalid_refresh_token", errorCode(reused))
    }

    @Test
    fun refresh_rejectsAccessTokensAndGarbage() {
        val dto = tokens(login("user", "user123"))
        assertEquals(401, call("POST", "auth/refresh", """{"refresh_token":"${dto.accessToken}"}""").code)
        assertEquals(401, call("POST", "auth/refresh", """{"refresh_token":"abc"}""").code)
        assertEquals(400, call("POST", "auth/refresh", null).code)
    }

    @Test
    fun refresh_failsAfterRefreshTokenExpires() {
        val dto = tokens(login("user", "user123"))
        auth.advanceTime(2_000)
        assertEquals(401, call("POST", "auth/refresh", """{"refresh_token":"${dto.refreshToken}"}""").code)
    }

    @Test
    fun logout_revokesRefreshToken() {
        val dto = tokens(login("user", "user123"))
        val body = """{"refresh_token":"${dto.refreshToken}"}"""
        assertEquals(204, call("POST", "auth/logout", body).code)
        assertEquals(1, auth.revokedCount())
        assertEquals(401, call("POST", "auth/refresh", body).code)
        assertEquals(204, call("POST", "auth/logout", null).code)
    }

    @Test
    fun me_requiresValidAccessToken() {
        val dto = tokens(login("user", "user123"))
        assertEquals(401, call("GET", "auth/me").code)

        val ok = call("GET", "auth/me", token = dto.accessToken)
        assertEquals(200, ok.code)
        val user = gson.fromJson(ok.body, UserDto::class.java)
        assertEquals("user", user.username)
        assertEquals(UserRole.USER.name, user.role)
    }

    @Test
    fun protectedRoutes_distinguishMissingForgedAndExpiredTokens() {
        val dto = tokens(login("user", "user123"))
        assertEquals("missing_token", errorCode(call("GET", "lamps")))

        val forged = dto.accessToken!!.dropLast(3) + "abc"
        assertEquals("invalid_token", errorCode(call("GET", "lamps", token = forged)))

        assertEquals(200, call("GET", "lamps", token = dto.accessToken).code)

        auth.advanceTime(600)
        val expired = call("GET", "lamps", token = dto.accessToken)
        assertEquals(401, expired.code)
        assertEquals("token_expired", errorCode(expired))

        auth.resetTime()
        assertEquals(200, call("GET", "lamps", token = dto.accessToken).code)
    }

    @Test
    fun refreshTokens_cannotBeUsedAsAccessTokens() {
        val dto = tokens(login("user", "user123"))
        assertEquals("invalid_token", errorCode(call("GET", "lamps", token = dto.refreshToken)))
    }

    @Test
    fun deleting_needsAdminRole() {
        val user = tokens(login("user", "user123"))
        val admin = tokens(login("admin", "admin123"))

        val forbidden = call("DELETE", "lamps/1", token = user.accessToken)
        assertEquals(403, forbidden.code)
        assertEquals("forbidden", errorCode(forbidden))
        assertEquals(6, server.snapshot().size)

        assertEquals(404, call("DELETE", "lamps/999", token = admin.accessToken).code)
        assertEquals(403, call("DELETE", "lamps/999", token = user.accessToken).code)
        assertEquals(204, call("DELETE", "lamps/1", token = admin.accessToken).code)
        assertEquals(5, server.snapshot().size)
    }

    @Test
    fun ordinaryUsers_canReadAndWriteLamps() {
        val user = tokens(login("user", "user123"))
        val body = """{"name":"Бра","zone":"Кухня","nominal_power_w":8.0,"brightness_percent":40}"""
        assertEquals(201, call("POST", "lamps", body, user.accessToken).code)
        assertEquals(200, call("PATCH", "lamps/1/state", """{"is_on":false}""", user.accessToken).code)
        assertEquals(200, call("POST", "modes/apply", """{"mode":"DAY"}""", user.accessToken).code)
        assertEquals(200, call("GET", "lamps/telemetry", token = user.accessToken).code)
    }

    @Test
    fun unknownAuthRoute_is404_andTimeShiftIsObservable() {
        assertEquals(404, call("GET", "auth/unknown").code)
        auth.advanceTime(60)
        assertEquals(60L, auth.timeShiftSec.value)
        auth.resetTime()
        assertEquals(0L, auth.timeShiftSec.value)
    }

    @Test
    fun demoAccounts_coverBothRoles() {
        assertEquals(setOf(UserRole.ADMIN, UserRole.USER), DemoAccounts.all.map { it.role }.toSet())
    }
}
