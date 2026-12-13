package ua.kpi.practical_example_11.auth

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class UserInfo(
    val id: String,
    val username: String,
    val displayName: String,
    val role: UserRole
) {
    val isAdmin: Boolean
        get() = role == UserRole.ADMIN
}

data class TokenPair(val accessToken: String, val refreshToken: String)

sealed interface SessionState {
    data object SignedOut : SessionState
    data class SignedIn(val user: UserInfo, val accessExpiresAtSec: Long) : SessionState
}

interface TokenStorage {
    fun load(): TokenPair?
    fun save(tokens: TokenPair)
    fun clear()
}

class InMemoryTokenStorage(private var stored: TokenPair? = null) : TokenStorage {
    override fun load(): TokenPair? = stored

    override fun save(tokens: TokenPair) {
        stored = tokens
    }

    override fun clear() {
        stored = null
    }
}

class SessionManager(
    private val storage: TokenStorage,
    private val clockSec: () -> Long = { System.currentTimeMillis() / 1000 }
) {
    private val state = MutableStateFlow<SessionState>(SessionState.SignedOut)
    val sessionState: StateFlow<SessionState> = state.asStateFlow()

    @Volatile
    private var tokens: TokenPair? = null

    init {
        restore()
    }

    fun restore() {
        val saved = storage.load()
        val refreshClaims = saved?.let { JwtCodec.decode(it.refreshToken) }
        if (saved == null || refreshClaims == null || refreshClaims.expiresAt <= clockSec()) {
            if (saved != null) storage.clear()
            tokens = null
            state.value = SessionState.SignedOut
            return
        }
        if (!apply(saved, persist = false)) signOut()
    }

    fun setTokens(pair: TokenPair): Boolean = apply(pair, persist = true)

    fun signOut() {
        tokens = null
        storage.clear()
        state.value = SessionState.SignedOut
    }

    fun accessToken(): String? = tokens?.accessToken

    fun refreshToken(): String? = tokens?.refreshToken

    fun currentUser(): UserInfo? = (state.value as? SessionState.SignedIn)?.user

    fun accessExpiresAtSec(): Long? = (state.value as? SessionState.SignedIn)?.accessExpiresAtSec

    fun isAccessExpired(): Boolean {
        val expiresAt = accessExpiresAtSec() ?: return true
        return expiresAt <= clockSec()
    }

    fun isAccessExpiringSoon(marginSec: Long = EXPIRY_MARGIN_SEC): Boolean {
        val expiresAt = accessExpiresAtSec() ?: return false
        return expiresAt - clockSec() <= marginSec
    }

    fun secondsLeft(): Long? {
        val expiresAt = accessExpiresAtSec() ?: return null
        return (expiresAt - clockSec()).coerceAtLeast(0)
    }

    private fun apply(pair: TokenPair, persist: Boolean): Boolean {
        val claims = JwtCodec.decode(pair.accessToken) ?: return false
        if (persist) storage.save(pair)
        tokens = pair
        state.value = SessionState.SignedIn(
            user = UserInfo(claims.subject, claims.username, claims.displayName, claims.role),
            accessExpiresAtSec = claims.expiresAt
        )
        return true
    }

    companion object {
        const val EXPIRY_MARGIN_SEC = 5L
    }
}
