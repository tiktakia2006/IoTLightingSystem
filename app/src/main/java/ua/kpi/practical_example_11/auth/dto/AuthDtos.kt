package ua.kpi.practical_example_11.auth.dto

import com.google.gson.annotations.SerializedName
import ua.kpi.practical_example_11.auth.TokenPair
import ua.kpi.practical_example_11.auth.UserInfo
import ua.kpi.practical_example_11.auth.UserRole

data class LoginRequestDto(
    @SerializedName("username") val username: String? = null,
    @SerializedName("password") val password: String? = null
)

data class RefreshRequestDto(
    @SerializedName("refresh_token") val refreshToken: String? = null
)

data class UserDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("username") val username: String? = null,
    @SerializedName("display_name") val displayName: String? = null,
    @SerializedName("role") val role: String? = null
)

data class TokenResponseDto(
    @SerializedName("access_token") val accessToken: String? = null,
    @SerializedName("refresh_token") val refreshToken: String? = null,
    @SerializedName("token_type") val tokenType: String? = null,
    @SerializedName("expires_in") val expiresIn: Long? = null,
    @SerializedName("user") val user: UserDto? = null
)

fun TokenResponseDto.toTokenPair(): TokenPair? {
    val access = accessToken
    val refresh = refreshToken
    if (access.isNullOrBlank() || refresh.isNullOrBlank()) return null
    return TokenPair(access, refresh)
}

fun UserDto.toUserInfo(): UserInfo? {
    val userId = id
    val name = username
    if (userId == null || name == null) return null
    return UserInfo(userId, name, displayName ?: name, UserRole.parse(role))
}
