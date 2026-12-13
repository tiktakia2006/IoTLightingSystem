package ua.kpi.practical_example_10.network.fake

import java.io.IOException
import java.io.InterruptedIOException
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer

class FakeBackendInterceptor(private val server: FakeLightingServer) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val result = server.handle(toFakeRequest(request))
        pause(result.delayMs, chain)
        val failure = result.failure
        if (failure != null) throw failure
        val builder = Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(result.code)
            .message(reasonPhrase(result.code))
            .body(result.body.toResponseBody(JSON))
        result.headers.forEach { (name, value) -> builder.header(name, value) }
        return builder.build()
    }

    private fun toFakeRequest(request: Request): FakeRequest {
        val url = request.url
        val query = url.queryParameterNames.associateWith { name -> url.queryParameter(name).orEmpty() }
        val headers = request.headers.names().associate { name -> name.lowercase() to request.header(name).orEmpty() }
        return FakeRequest(
            method = request.method,
            path = url.encodedPath,
            query = query,
            headers = headers,
            body = readBody(request)
        )
    }

    private fun readBody(request: Request): String? {
        val body = request.body ?: return null
        val buffer = Buffer()
        body.writeTo(buffer)
        return buffer.readUtf8()
    }

    private fun pause(totalMs: Long, chain: Interceptor.Chain) {
        var left = totalMs
        try {
            while (left > 0) {
                if (chain.call().isCanceled()) throw IOException("Canceled")
                val step = minOf(left, STEP_MS)
                Thread.sleep(step)
                left -= step
            }
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw InterruptedIOException("Interrupted")
        }
    }

    private companion object {
        const val STEP_MS = 50L
        val JSON = "application/json; charset=utf-8".toMediaType()
    }
}
