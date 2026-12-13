package ua.kpi.practical_example_11

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.practical_example_11.auth.InMemoryTokenStorage
import ua.kpi.practical_example_11.auth.JwtClaims
import ua.kpi.practical_example_11.auth.JwtCodec
import ua.kpi.practical_example_11.auth.SessionManager
import ua.kpi.practical_example_11.auth.SessionState
import ua.kpi.practical_example_11.auth.TokenPair
import ua.kpi.practical_example_11.auth.TokenType
import ua.kpi.practical_example_11.auth.UserRole

class SessionManagerTest {

    private var now = 1_000L

    private fun token(type: String, expiresAt: Long, role: UserRole = UserRole.USER) = JwtCodec.sign(
        JwtClaims("u-2", "user", "Оператор", role, type, 900, expiresAt, "id-$type-$expiresAt"),
        "s"
    )

    private fun pair(accessExp: Long = 1_090, refreshExp: Long = 2_800) =
        TokenPair(token(TokenType.ACCESS, accessExp), token(TokenType.REFRESH, refreshExp))

    private fun manager(storage: InMemoryTokenStorage = InMemoryTokenStorage()) =
        SessionManager(storage) { now }

    @Test
    fun startsSignedOut() {
        val session = manager()
        assertEquals(SessionState.SignedOut, session.sessionState.value)
        assertNull(session.accessToken())
        assertNull(session.currentUser())
        assertTrue(session.isAccessExpired())
    }

    @Test
    fun setTokens_signsInAndPersists() {
        val storage = InMemoryTokenStorage()
        val session = manager(storage)
        val tokens = pair()

        assertTrue(session.setTokens(tokens))

        val state = session.sessionState.value as SessionState.SignedIn
        assertEquals("user", state.user.username)
        assertFalse(state.user.isAdmin)
        assertEquals(1_090L, state.accessExpiresAtSec)
        assertEquals(tokens, storage.load())
        assertEquals(tokens.accessToken, session.accessToken())
        assertEquals(tokens.refreshToken, session.refreshToken())
    }

    @Test
    fun setTokens_withUnreadableAccessToken_isRejected() {
        val storage = InMemoryTokenStorage()
        val session = manager(storage)
        assertFalse(session.setTokens(TokenPair("garbage", "garbage")))
        assertEquals(SessionState.SignedOut, session.sessionState.value)
        assertNull(storage.load())
    }

    @Test
    fun signOut_clearsEverything() {
        val storage = InMemoryTokenStorage()
        val session = manager(storage)
        session.setTokens(pair())

        session.signOut()

        assertEquals(SessionState.SignedOut, session.sessionState.value)
        assertNull(storage.load())
        assertNull(session.refreshToken())
    }

    @Test
    fun restore_signsInWhenRefreshTokenIsStillValid() {
        val storage = InMemoryTokenStorage(pair(accessExp = 900, refreshExp = 2_800))
        val session = manager(storage)
        assertTrue(session.sessionState.value is SessionState.SignedIn)
        assertTrue(session.isAccessExpired())
    }

    @Test
    fun restore_dropsSessionWhenRefreshTokenExpired() {
        val storage = InMemoryTokenStorage(pair(accessExp = 900, refreshExp = 950))
        val session = manager(storage)
        assertEquals(SessionState.SignedOut, session.sessionState.value)
        assertNull(storage.load())
    }

    @Test
    fun expiry_isCountedFromTheInjectedClock() {
        val session = manager()
        session.setTokens(pair(accessExp = 1_090))
        assertEquals(90L, session.secondsLeft())
        assertFalse(session.isAccessExpiringSoon())

        now = 1_086
        assertEquals(4L, session.secondsLeft())
        assertTrue(session.isAccessExpiringSoon())
        assertFalse(session.isAccessExpired())

        now = 1_200
        assertEquals(0L, session.secondsLeft())
        assertTrue(session.isAccessExpired())
    }

    @Test
    fun adminRole_isExposedOnTheUser() {
        val session = manager()
        session.setTokens(TokenPair(token(TokenType.ACCESS, 1_090, UserRole.ADMIN), token(TokenType.REFRESH, 2_800)))
        assertTrue(session.currentUser()!!.isAdmin)
    }
}
