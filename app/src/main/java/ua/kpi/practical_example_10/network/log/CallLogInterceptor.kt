package ua.kpi.practical_example_10.network.log

import java.io.IOException
import okhttp3.Interceptor
import okhttp3.Response

class CallLogInterceptor(
    private val log: CallLog,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val startedAt = System.nanoTime()
        val method = request.method
        val path = request.url.encodedPath
        try {
            val response = chain.proceed(request)
            log.add(
                CallRecord(
                    id = log.nextId(),
                    time = clock(),
                    method = method,
                    path = path,
                    code = response.code,
                    durationMs = elapsedMs(startedAt),
                    error = null,
                    hasToken = response.request.header("Authorization") != null
                )
            )
            return response
        } catch (e: IOException) {
            log.add(
                CallRecord(
                    id = log.nextId(),
                    time = clock(),
                    method = method,
                    path = path,
                    code = null,
                    durationMs = elapsedMs(startedAt),
                    error = e.javaClass.simpleName,
                    hasToken = false
                )
            )
            throw e
        }
    }

    private fun elapsedMs(startedAt: Long): Long = (System.nanoTime() - startedAt) / 1_000_000
}
