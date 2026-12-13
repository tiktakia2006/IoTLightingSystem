package ua.kpi.practical_example_11

import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.practical_example_11.auth.JwtClaims
import ua.kpi.practical_example_11.auth.JwtCodec
import ua.kpi.practical_example_11.auth.JwtVerification
import ua.kpi.practical_example_11.auth.TokenType
import ua.kpi.practical_example_11.auth.UserRole

class JwtCodecTest {

    private val secret = "test-secret"

    private val claims = JwtClaims(
        subject = "u-1",
        username = "admin",
        displayName = "Адміністратор",
        role = UserRole.ADMIN,
        tokenType = TokenType.ACCESS,
        issuedAt = 1_000,
        expiresAt = 1_090,
        id = "jti-1"
    )

    private fun b64(text: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(text.toByteArray())

    @Test
    fun signedToken_hasThreeParts_andDecodesBack() {
        val token = JwtCodec.sign(claims, secret)
        assertEquals(3, token.split('.').size)
        assertEquals(claims, JwtCodec.decode(token))
    }

    @Test
    fun verify_acceptsFreshTokenOfExpectedType() {
        val token = JwtCodec.sign(claims, secret)
        val result = JwtCodec.verify(token, secret, nowSeconds = 1_050, expectedType = TokenType.ACCESS)
        assertEquals(JwtVerification.Valid(claims), result)
    }

    @Test
    fun verify_rejectsExpiredToken() {
        val token = JwtCodec.sign(claims, secret)
        assertEquals(
            JwtVerification.Invalid(JwtVerification.Reason.EXPIRED),
            JwtCodec.verify(token, secret, nowSeconds = 1_090)
        )
    }

    @Test
    fun verify_rejectsWrongSecretAndTamperedPayload() {
        val token = JwtCodec.sign(claims, secret)
        assertEquals(
            JwtVerification.Invalid(JwtVerification.Reason.BAD_SIGNATURE),
            JwtCodec.verify(token, "other-secret", 1_050)
        )
        val parts = token.split('.')
        val forgedPayload = b64(
            """{"sub":"u-1","username":"admin","name":"x","role":"ADMIN","typ":"access","iat":1000,"exp":9999999999,"jti":"j"}"""
        )
        val forged = "${parts[0]}.$forgedPayload.${parts[2]}"
        assertEquals(
            JwtVerification.Invalid(JwtVerification.Reason.BAD_SIGNATURE),
            JwtCodec.verify(forged, secret, 1_050)
        )
    }

    @Test
    fun verify_rejectsWrongTokenType() {
        val refresh = JwtCodec.sign(claims.copy(tokenType = TokenType.REFRESH), secret)
        assertEquals(
            JwtVerification.Invalid(JwtVerification.Reason.WRONG_TYPE),
            JwtCodec.verify(refresh, secret, 1_050, TokenType.ACCESS)
        )
    }

    @Test
    fun verify_rejectsAlgNoneAndMalformedTokens() {
        val header = b64("""{"alg":"none","typ":"JWT"}""")
        val payload = b64("""{"sub":"u-1","username":"a","exp":9999999999}""")
        assertEquals(
            JwtVerification.Invalid(JwtVerification.Reason.MALFORMED),
            JwtCodec.verify("$header.$payload.", secret, 1_050)
        )
        listOf("", "abc", "a.b", "a.b.c.d", "!!!.???.***").forEach {
            assertTrue(JwtCodec.verify(it, secret, 1_050) is JwtVerification.Invalid)
        }
    }

    @Test
    fun decode_returnsNullForGarbage() {
        assertNull(JwtCodec.decode("not-a-token"))
        assertNull(JwtCodec.decode("a.b.c"))
        assertNull(JwtCodec.decode("${b64("{}")}.${b64("{}")}.x"))
    }

    @Test
    fun prettyPayload_showsClaimsAsJson() {
        val pretty = JwtCodec.prettyPayload(JwtCodec.sign(claims, secret))
        assertNotNull(pretty)
        assertTrue(pretty!!.contains("\"username\": \"admin\""))
        assertTrue(pretty.contains("\"role\": \"ADMIN\""))
        assertNull(JwtCodec.prettyPayload("broken"))
    }

    @Test
    fun roles_parseLeniently() {
        assertEquals(UserRole.ADMIN, UserRole.parse("admin"))
        assertEquals(UserRole.USER, UserRole.parse("something"))
        assertEquals(UserRole.USER, UserRole.parse(null))
    }
}
