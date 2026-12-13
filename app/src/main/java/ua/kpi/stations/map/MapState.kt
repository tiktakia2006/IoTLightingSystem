package ua.kpi.stations.map

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ua.kpi.stations.data.KyivDistricts
import ua.kpi.stations.geo.GeoMath
import ua.kpi.stations.model.GeoBounds
import ua.kpi.stations.model.GeoPoint

@Stable
class MapState(
    initial: MapCamera,
    private val scope: CoroutineScope
) {
    var camera: MapCamera by mutableStateOf(initial)
        private set

    var size: IntSize by mutableStateOf(IntSize.Zero)
        private set

    var tileSizePx: Double by mutableStateOf(WebMercator.TILE_SIZE_DP)

    var gestureCount: Int by mutableIntStateOf(0)
        private set

    private var animation: Job? = null
    private var pendingFit: Pair<List<GeoPoint>, Double>? = null

    fun viewport(): MapViewport =
        MapViewport(camera, size.width.toDouble(), size.height.toDouble(), tileSizePx)

    fun onSizeChanged(newSize: IntSize) {
        size = newSize
        val pending = pendingFit
        if (pending != null && newSize.width > 0 && newSize.height > 0) {
            pendingFit = null
            fitCamera(pending.first, pending.second)?.let { camera = it }
        }
    }

    fun onGesture(centroid: Offset, pan: Offset, zoom: Float) {
        animation?.cancel()
        gestureCount++
        if (size.width == 0 || size.height == 0) return
        camera = camera.transformed(
            centroidX = centroid.x.toDouble(),
            centroidY = centroid.y.toDouble(),
            panX = pan.x.toDouble(),
            panY = pan.y.toDouble(),
            zoomChange = zoom.toDouble(),
            widthPx = size.width.toDouble(),
            heightPx = size.height.toDouble(),
            tileSizePx = tileSizePx
        )
    }

    fun jumpTo(target: MapCamera) {
        animation?.cancel()
        camera = target
    }

    fun animateTo(target: MapCamera, durationMillis: Int = 450) {
        animation?.cancel()
        val from = camera
        animation = scope.launch {
            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = tween(durationMillis, easing = FastOutSlowInEasing)
            ) { value, _ ->
                val t = value.toDouble()
                camera = MapCamera(
                    center = GeoMath.interpolate(from.center, target.center, t),
                    zoom = from.zoom + (target.zoom - from.zoom) * t
                )
            }
        }
    }

    fun zoomBy(delta: Double) {
        val zoom = (camera.zoom + delta).coerceIn(WebMercator.MIN_ZOOM, WebMercator.MAX_ZOOM)
        animateTo(camera.copy(zoom = zoom), durationMillis = 250)
    }

    fun focusOn(point: GeoPoint, minZoom: Double = 14.5) {
        animateTo(MapCamera(point, camera.zoom.coerceAtLeast(minZoom)))
    }

    fun fit(points: Collection<GeoPoint>, paddingPx: Double = 72.0, animated: Boolean = true) {
        val list = points.toList()
        val target = fitCamera(list, paddingPx)
        if (target == null) {
            pendingFit = if (list.isEmpty()) null else list to paddingPx
            return
        }
        if (animated) animateTo(target) else jumpTo(target)
    }

    fun fitWhenReady(points: Collection<GeoPoint>, paddingPx: Double = 72.0) {
        val list = points.toList()
        val target = fitCamera(list, paddingPx)
        if (target != null) jumpTo(target) else if (list.isNotEmpty()) pendingFit = list to paddingPx
    }

    private fun fitCamera(points: List<GeoPoint>, paddingPx: Double): MapCamera? {
        if (size.width == 0 || size.height == 0) return null
        val bounds = GeoBounds.of(points) ?: return null
        return WebMercator.fitBounds(
            bounds = bounds,
            widthPx = size.width.toDouble(),
            heightPx = size.height.toDouble(),
            paddingPx = paddingPx,
            tileSizePx = tileSizePx
        )
    }

    companion object {
        val DefaultCamera = MapCamera(KyivDistricts.cityCenter, 11.0)
    }
}

@Composable
fun rememberMapState(initial: MapCamera = MapState.DefaultCamera): MapState {
    val scope = rememberCoroutineScope()
    return remember { MapState(initial, scope) }
}
