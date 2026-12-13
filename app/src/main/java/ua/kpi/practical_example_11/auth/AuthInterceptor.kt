package ua.kpi.practical_example_11.auth

import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import ua.kpi.practical_example_9.domain.Outcome

class AuthInterceptor(
    private val session: SessionManager,
    private val refresherProvider: () -> TokenRefresher?
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        if (original.header(NO_AUTH_HEADER) != null) {
            return chain.proceed(original.newBuilder().removeHeader(NO_AUTH_HEADER).build())
        }
        if (original.header(AUTHORIZATION) != null) return chain.proceed(original)

        val refresher = refresherProvider()
        if (refresher != null && session.refreshToken() != null && session.isAccessExpiringSoon()) {
            refresher.refresh(session.accessToken())
        }

        val usedToken = session.accessToken()
        val first = chain.proceed(withToken(original, usedToken))
        if (first.code != 401 || usedToken == null || refresher == null) return first

        val refreshed = refresher.refresh(usedToken)
        if (refreshed !is Outcome.Success) return first
        first.close()
        return chain.proceed(withToken(original, session.accessToken()))
    }

    private fun withToken(request: Request, token: String?): Request =
        if (token == null) {
            request
        } else {
            request.newBuilder().header(AUTHORIZATION, "Bearer $token").build()
        }

    companion object {
        const val NO_AUTH_HEADER = "No-Auth"
        const val AUTHORIZATION = "Authorization"
    }
}
