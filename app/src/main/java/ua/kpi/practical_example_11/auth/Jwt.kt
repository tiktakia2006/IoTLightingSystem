package ua.kpi.practical_example_11.auth

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

enum class UserRole {
    USER,
    ADMIN;

    val title: String
        get() = if (this == ADMIN) "Адміністратор" else "Оператор"

    companion object {
        fun parse(text: String?): UserRole = values().firstOrNull { it.name.equals(text, ignoreCase = true) } ?: USER
    }
}

object TokenType {
    const val ACCESS = "access"
    const val REFRESH = "refresh"
}

data class JwtClaims(
    val subject: String,
    val username: String,
    val displayName: String,
    val role: UserRole,
    val tokenType: String,
    val issuedAt: Long,
    val expiresAt: Long,
    val id: String
)

sealed interface JwtVerification {
    data class Valid(val claims: JwtClaims) : JwtVerification
    data class Invalid(val reason: Reason) : JwtVerification

    enum class Reason { MALFORMED, BAD_SIGNATURE, WRONG_TYPE, EXPIRED }
}

object JwtCodec {
    private const val HEADER_JSON = """{"alg":"HS256","typ":"JWT"}"""
    private const val HMAC = "HmacSHA256"
    private val encoder = Base64.getUrlEncoder().withoutPadding()
    private val decoder = Base64.getUrlDecoder()

    fun sign(claims: JwtClaims, secret: String): String {
        val header = encode(HEADER_JSON)
        val payload = encode(payloadJson(claims))
        val signature = encoder.encodeToString(hmac("$header.$payload", secret))
        return "$header.$payload.$signature"
    }

    fun decode(token: String): JwtClaims? {
        val parts = token.split('.')
        if (parts.size != 3) return null
        return parseClaims(parts[1])
    }

    fun verify(token: String, secret: String, nowSeconds: Long, expectedType: String? = null): JwtVerification {
        val parts = token.split('.')
        if (parts.size != 3) return JwtVerification.Invalid(JwtVerification.Reason.MALFORMED)
        if (!hasExpectedHeader(parts[0])) return JwtVerification.Invalid(JwtVerification.Reason.MALFORMED)
        val expected = hmac("${parts[0]}.${parts[1]}", secret)
        val actual = try {
            decoder.decode(parts[2])
        } catch (e: IllegalArgumentException) {
            return JwtVerification.Invalid(JwtVerification.Reason.MALFORMED)
        }
        if (!MessageDigest.isEqual(expected, actual)) {
            return JwtVerification.Invalid(JwtVerification.Reason.BAD_SIGNATURE)
        }
        val claims = parseClaims(parts[1])
            ?: return JwtVerification.Invalid(JwtVerification.Reason.MALFORMED)
        if (expectedType != null && claims.tokenType != expectedType) {
            return JwtVerification.Invalid(JwtVerification.Reason.WRONG_TYPE)
        }
        if (claims.expiresAt <= nowSeconds) return JwtVerification.Invalid(JwtVerification.Reason.EXPIRED)
        return JwtVerification.Valid(claims)
    }

    fun prettyPayload(token: String): String? {
        val parts = token.split('.')
        if (parts.size != 3) return null
        return try {
            val json = String(decoder.decode(parts[1]), StandardCharsets.UTF_8)
            GsonBuilder().setPrettyPrinting().create().toJson(JsonParser.parseString(json))
        } catch (e: Exception) {
            null
        }
    }

    private fun hasExpectedHeader(encoded: String): Boolean = try {
        val json = JsonParser.parseString(String(decoder.decode(encoded), StandardCharsets.UTF_8)).asJsonObject
        json.get("alg")?.asString == "HS256"
    } catch (e: Exception) {
        false
    }

    private fun payloadJson(claims: JwtClaims): String {
        val json = JsonObject()
        json.addProperty("sub", claims.subject)
        json.addProperty("username", claims.username)
        json.addProperty("name", claims.displayName)
        json.addProperty("role", claims.role.name)
        json.addProperty("typ", claims.tokenType)
        json.addProperty("iat", claims.issuedAt)
        json.addProperty("exp", claims.expiresAt)
        json.addProperty("jti", claims.id)
        return json.toString()
    }

    private fun parseClaims(encodedPayload: String): JwtClaims? = try {
        val json = JsonParser.parseString(String(decoder.decode(encodedPayload), StandardCharsets.UTF_8)).asJsonObject
        JwtClaims(
            subject = json.get("sub").asString,
            username = json.get("username").asString,
            displayName = json.get("name")?.asString ?: json.get("username").asString,
            role = UserRole.parse(json.get("role")?.asString),
            tokenType = json.get("typ")?.asString ?: TokenType.ACCESS,
            issuedAt = json.get("iat")?.asLong ?: 0L,
            expiresAt = json.get("exp").asLong,
            id = json.get("jti")?.asString.orEmpty()
        )
    } catch (e: Exception) {
        null
    }

    private fun encode(text: String): String = encoder.encodeToString(text.toByteArray(StandardCharsets.UTF_8))

    private fun hmac(data: String, secret: String): ByteArray {
        val mac = Mac.getInstance(HMAC)
        mac.init(SecretKeySpec(secret.toByteArray(StandardCharsets.UTF_8), HMAC))
        return mac.doFinal(data.toByteArray(StandardCharsets.UTF_8))
    }
}
