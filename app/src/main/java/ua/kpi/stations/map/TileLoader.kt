package ua.kpi.stations.map

import android.content.Context
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import okhttp3.ResponseBody
import java.util.LinkedHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request

interface TileSource {
    suspend fun load(key: TileKey): ByteArray?
}

class OsmTileSource(
    private val client: OkHttpClient,
    private val baseUrl: String = BASE_URL
) : TileSource {

    override suspend fun load(key: TileKey): ByteArray? = withContext(Dispatchers.IO) {
        if (!key.isValid()) return@withContext null
        val request = Request.Builder()
            .url("$baseUrl/${key.zoom}/${key.x}/${key.y}.png")
            .header("User-Agent", USER_AGENT)
            .build()
        try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) response.body?.let(::readBody) else null
            }
        } catch (_: IOException) {
            null
        }
    }

    private fun readBody(body: ResponseBody): ByteArray? {
        if (body.contentLength() > TilePayloadPolicy.MAX_BYTES) return null
        return body.byteStream().use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                if (total > TilePayloadPolicy.MAX_BYTES) return null
                output.write(buffer, 0, count)
            }
            output.toByteArray().takeIf { TilePayloadPolicy.acceptsByteCount(it.size) }
        }
    }

    companion object {
        const val BASE_URL = "https://tile.openstreetmap.org"
        const val USER_AGENT = "IoTLightingSystem/7.0 (educational project, KPI)"
        private const val CACHE_BYTES = 24L * 1024L * 1024L

        @Volatile
        private var instance: OsmTileSource? = null

        fun shared(context: Context): OsmTileSource =
            instance ?: synchronized(this) {
                instance ?: create(context.applicationContext).also { instance = it }
            }

        private fun create(context: Context): OsmTileSource {
            val client = OkHttpClient.Builder()
                .cache(Cache(File(context.cacheDir, "osm_tiles"), CACHE_BYTES))
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .callTimeout(15, TimeUnit.SECONDS)
                .build()
            return OsmTileSource(client)
        }
    }
}

@Stable
class TileLoader(
    private val source: TileSource,
    private val scope: CoroutineScope,
    maxCacheKb: Int = DEFAULT_CACHE_KB
) {
    private val cache = object : LruCache<TileKey, ImageBitmap>(maxCacheKb.coerceIn(1, MAX_CACHE_KB)) {
        override fun sizeOf(key: TileKey, value: ImageBitmap): Int =
            (value.width.toLong() * value.height.toLong() * BYTES_PER_PIXEL / 1024L)
                .coerceIn(1L, Int.MAX_VALUE.toLong())
                .toInt()
    }
    private val pending = LinkedHashSet<TileKey>()
    private val inFlight = HashSet<TileKey>()
    private val failedAt = object : LinkedHashMap<TileKey, Long>(MAX_FAILED_KEYS, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<TileKey, Long>?): Boolean =
            size > MAX_FAILED_KEYS
    }
    private var activeWorkers = 0

    var revision: Int by mutableIntStateOf(0)
        private set

    var failedRecently: Boolean by mutableStateOf(false)
        private set

    fun get(key: TileKey): ImageBitmap? {
        val cached = cache.get(key)
        if (cached != null) return cached
        request(key)
        return null
    }

    private fun request(key: TileKey) {
        if (!key.isValid() || key in inFlight || key in pending) return
        val lastFailure = failedAt[key]
        if (lastFailure != null && SystemClock.elapsedRealtime() - lastFailure < RETRY_AFTER_MS) return
        if (pending.size >= MAX_PENDING) pending.remove(pending.first())
        pending.add(key)
        pump()
    }

    private fun pump() {
        while (activeWorkers < MAX_PARALLEL && pending.isNotEmpty()) {
            val key = pending.first()
            pending.remove(key)
            if (!inFlight.add(key)) continue
            activeWorkers++
            scope.launch {
                try {
                    val bytes = source.load(key)
                    val bitmap = if (bytes != null && TilePayloadPolicy.acceptsByteCount(bytes.size)) {
                        decode(bytes)
                    } else {
                        null
                    }
                    if (bitmap == null) {
                        failedAt[key] = SystemClock.elapsedRealtime()
                        failedRecently = true
                    } else {
                        cache.put(key, bitmap)
                        failedAt.remove(key)
                        failedRecently = false
                        revision++
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    failedAt[key] = SystemClock.elapsedRealtime()
                    failedRecently = true
                } finally {
                    inFlight.remove(key)
                    activeWorkers = (activeWorkers - 1).coerceAtLeast(0)
                    if (scope.isActive) pump()
                }
            }
        }
    }

    private suspend fun decode(bytes: ByteArray): ImageBitmap? = withContext(Dispatchers.Default) {
        if (!TilePayloadPolicy.acceptsByteCount(bytes.size)) return@withContext null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (!TilePayloadPolicy.acceptsDimensions(bounds.outWidth, bounds.outHeight)) {
            return@withContext null
        }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
        if (!TilePayloadPolicy.acceptsDimensions(bitmap.width, bitmap.height)) {
            bitmap.recycle()
            return@withContext null
        }
        bitmap.asImageBitmap()
    }

    private companion object {
        const val DEFAULT_CACHE_KB = 24 * 1024
        const val MAX_CACHE_KB = 24 * 1024
        const val BYTES_PER_PIXEL = 4L
        const val MAX_PARALLEL = 4
        const val MAX_PENDING = 160
        const val MAX_FAILED_KEYS = 400
        const val RETRY_AFTER_MS = 20_000L
    }
}

@Composable
fun rememberTileLoader(): TileLoader {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    return remember { TileLoader(OsmTileSource.shared(context), scope) }
}
