package ua.kpi.practical_example_11.auth.fake

import com.google.gson.JsonParseException
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import ua.kpi.practical_example_10.network.fake.Access
import ua.kpi.practical_example_10.network.fake.FakeEndpointHandler
import ua.kpi.practical_example_10.network.fake.FakeJson
import ua.kpi.practical_example_10.network.fake.FakeRequest
import ua.kpi.practical_example_10.network.fake.FakeResponse
import ua.kpi.practical_example_10.network.fake.FakeLightingServer
import ua.kpi.practical_example_10.network.fake.RequestGuard
import ua.kpi.practical_example_11.auth.JwtClaims
import ua.kpi.practical_example_11.auth.JwtCodec
import ua.kpi.practical_example_11.auth.JwtVerification
import ua.kpi.practical_example_11.auth.TokenType
import ua.kpi.practical_example_11.auth.UserRole
import ua.kpi.practical_example_11.auth.dto.LoginRequestDto
import ua.kpi.practical_example_11.auth.dto.RefreshRequestDto
import ua.kpi.practical_example_11.auth.dto.TokenResponseDto
import ua.kpi.practical_example_11.auth.dto.UserDto

data class FakeAccount(
    val id: String,
    val username: String,
    val password: String,
    val displayName: String,
    val role: UserRole
)

object DemoAccounts {
    val admin = FakeAccount("u-1", "admin", "admin123", "Адміністратор системи", UserRole.ADMIN)
    val operator = FakeAccount("u-2", "user", "user123", "Оператор освітлення", UserRole.USER)
    val all: List<FakeAccount> = listOf(admin, operator)
}

class FakeAuthService(
    private val secret: String = DEFAULT_SECRET,
    private val accessTtlSec: Long = 90,
    private val refreshTtlSec: Long = 1_800,
    private val accounts: List<FakeAccount> = DemoAccounts.all,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : FakeEndpointHandler {

    private val offset = AtomicLong(0)
    private val revoked = HashSet<String>()
    private val offsetState = MutableStateFlow(0L)

    val timeShiftSec: StateFlow<Long> = offsetState.asStateFlow()

    fun nowSec(): Long = clock() / 1000 + offset.get()

    fun advanceTime(seconds: Long) {
        offsetState.value = offset.addAndGet(seconds)
    }

    fun resetTime() {
        offset.set(0)
        offsetState.value = 0
    }

    @Synchronized
    fun revokedCount(): Int = revoked.size

    fun issueAccess(account: FakeAccount): String = issue(account, TokenType.ACCESS, accessTtlSec)

    fun issueRefresh(account: FakeAccount): String = issue(account, TokenType.REFRESH, refreshTtlSec)

    fun verifyAccess(token: String): JwtVerification =
        JwtCodec.verify(token, secret, nowSec(), TokenType.ACCESS)

    override fun handle(request: FakeRequest): FakeResponse? {
        val path = request.path.removePrefix(FakeLightingServer.API_PREFIX).trim('/')
        if (!path.startsWith("auth/")) return null
        val method = request.method.uppercase()
        return when {
            path == "auth/login" && method == "POST" -> login(request)
            path == "auth/refresh" && method == "POST" -> refresh(request)
            path == "auth/logout" && method == "POST" -> logout(request)
            path == "auth/me" && method == "GET" -> me(request)
            else -> FakeJson.error(404, "not_found", "Маршрут ${request.method} ${request.path} не існує")
        }
    }

    private fun login(request: FakeRequest): FakeResponse {
        val body = readBody(request, LoginRequestDto::class.java) ?: return badRequest()
        val username = body.username?.trim().orEmpty()
        val password = body.password.orEmpty()
        val fields = LinkedHashMap<String, String>()
        if (username.isEmpty()) fields["username"] = "Введіть логін"
        if (password.isEmpty()) fields["password"] = "Введіть пароль"
        if (fields.isNotEmpty()) {
            return FakeJson.error(422, "validation_failed", fields.values.first(), fields)
        }
        val account = accounts.firstOrNull { it.username.equals(username, ignoreCase = true) && it.password == password }
            ?: return FakeJson.error(401, "invalid_credentials", "Невірний логін або пароль")
        return FakeJson.ok(tokenResponse(account))
    }

    private fun refresh(request: FakeRequest): FakeResponse {
        val body = readBody(request, RefreshRequestDto::class.java) ?: return badRequest()
        val token = body.refreshToken.orEmpty()
        val verification = JwtCodec.verify(token, secret, nowSec(), TokenType.REFRESH)
        if (verification !is JwtVerification.Valid) {
            return FakeJson.error(401, "invalid_refresh_token", "Сесію завершено, увійдіть знову")
        }
        val claims = verification.claims
        val account = accounts.firstOrNull { it.id == claims.subject }
            ?: return FakeJson.error(401, "invalid_refresh_token", "Користувача не знайдено")
        synchronized(this) {
            if (!revoked.add(claims.id)) {
                return FakeJson.error(401, "invalid_refresh_token", "Токен оновлення вже використано")
            }
        }
        return FakeJson.ok(tokenResponse(account))
    }

    private fun logout(request: FakeRequest): FakeResponse {
        val body = readBody(request, RefreshRequestDto::class.java)
        val claims = body?.refreshToken?.let { JwtCodec.decode(it) }
        if (claims != null) {
            synchronized(this) { revoked.add(claims.id) }
        }
        return FakeJson.empty()
    }

    private fun me(request: FakeRequest): FakeResponse {
        val denied = JwtGuard(this).authorize(request, Access.USER)
        if (denied != null) return denied
        val token = request.header("authorization").orEmpty().removePrefix("Bearer ").trim()
        val claims = (verifyAccess(token) as JwtVerification.Valid).claims
        return FakeJson.ok(UserDto(claims.subject, claims.username, claims.displayName, claims.role.name))
    }

    private fun tokenResponse(account: FakeAccount): TokenResponseDto = TokenResponseDto(
        accessToken = issueAccess(account),
        refreshToken = issueRefresh(account),
        tokenType = "Bearer",
        expiresIn = accessTtlSec,
        user = UserDto(account.id, account.username, account.displayName, account.role.name)
    )

    private fun issue(account: FakeAccount, type: String, ttlSec: Long): String {
        val now = nowSec()
        return JwtCodec.sign(
            JwtClaims(
                subject = account.id,
                username = account.username,
                displayName = account.displayName,
                role = account.role,
                tokenType = type,
                issuedAt = now,
                expiresAt = now + ttlSec,
                id = UUID.randomUUID().toString()
            ),
            secret
        )
    }

    private fun <T> readBody(request: FakeRequest, type: Class<T>): T? {
        val text = request.body
        if (text.isNullOrBlank()) return null
        return try {
            FakeJson.gson.fromJson(text, type)
        } catch (e: JsonParseException) {
            null
        }
    }

    private fun badRequest(): FakeResponse =
        FakeJson.error(400, "bad_request", "Тіло запиту порожнє або має неправильний формат")

    companion object {
        const val DEFAULT_SECRET = "iot-lighting-demo-secret"
    }
}

class JwtGuard(private val auth: FakeAuthService) : RequestGuard {

    override fun authorize(request: FakeRequest, required: Access): FakeResponse? {
        if (required == Access.PUBLIC) return null
        val header = request.header("authorization")
        if (header == null || !header.startsWith("Bearer ")) {
            return FakeJson.error(401, "missing_token", "Потрібен токен доступу")
        }
        return when (val verification = auth.verifyAccess(header.removePrefix("Bearer ").trim())) {
            is JwtVerification.Invalid -> when (verification.reason) {
                JwtVerification.Reason.EXPIRED -> FakeJson.error(401, "token_expired", "Термін дії токена минув")
                else -> FakeJson.error(401, "invalid_token", "Токен недійсний")
            }
            is JwtVerification.Valid ->
                if (required == Access.ADMIN && verification.claims.role != UserRole.ADMIN) {
                    FakeJson.error(403, "forbidden", "Потрібні права адміністратора")
                } else {
                    null
                }
        }
    }
}
