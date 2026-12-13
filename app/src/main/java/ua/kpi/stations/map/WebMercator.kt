package ua.kpi.stations.map

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sinh
import kotlin.math.tan
import ua.kpi.stations.geo.GeoMath
import ua.kpi.stations.model.GeoBounds
import ua.kpi.stations.model.GeoPoint

data class ScreenPoint(val x: Double, val y: Double)

data class MapCamera(val center: GeoPoint, val zoom: Double)

data class TileKey(val zoom: Int, val x: Int, val y: Int) {
    fun isValid(): Boolean {
        if (zoom !in 0..WebMercator.MAX_ZOOM.toInt()) return false
        val side = 1 shl zoom
        return x in 0 until side && y in 0 until side
    }
}

object TilePayloadPolicy {
    const val MAX_BYTES = 2 * 1024 * 1024
    const val MAX_DIMENSION = 512

    fun acceptsByteCount(size: Int): Boolean = size in 1..MAX_BYTES

    fun acceptsDimensions(width: Int, height: Int): Boolean =
        width in 1..MAX_DIMENSION && height in 1..MAX_DIMENSION
}

data class VisibleTile(val key: TileKey, val left: Double, val top: Double, val size: Double)

data class MapMarker(val id: Long, val point: GeoPoint)

object WebMercator {
    const val MAX_LATITUDE = 85.0511287798
    const val MIN_ZOOM = 3.0
    const val MAX_ZOOM = 19.0
    const val TILE_SIZE_DP = 256.0

    fun worldSize(zoom: Double, tileSize: Double): Double = tileSize * 2.0.pow(zoom)

    fun project(point: GeoPoint, zoom: Double, tileSize: Double): ScreenPoint {
        val size = worldSize(zoom, tileSize)
        val latitude = point.latitude.coerceIn(-MAX_LATITUDE, MAX_LATITUDE)
        val radians = Math.toRadians(latitude)
        val x = (point.longitude + 180.0) / 360.0 * size
        val y = (1.0 - ln(tan(radians) + 1.0 / cos(radians)) / PI) / 2.0 * size
        return ScreenPoint(x, y)
    }

    fun unproject(x: Double, y: Double, zoom: Double, tileSize: Double): GeoPoint {
        val size = worldSize(zoom, tileSize)
        val longitude = x / size * 360.0 - 180.0
        val n = PI - 2.0 * PI * y / size
        val latitude = Math.toDegrees(atan(sinh(n)))
        return GeoPoint(
            latitude = latitude.coerceIn(-MAX_LATITUDE, MAX_LATITUDE),
            longitude = longitude.coerceIn(-180.0, 180.0)
        )
    }

    fun fitBounds(
        bounds: GeoBounds,
        widthPx: Double,
        heightPx: Double,
        paddingPx: Double,
        tileSizePx: Double,
        maxZoom: Double = 17.0
    ): MapCamera {
        val southWest = project(GeoPoint(bounds.south, bounds.west), 0.0, tileSizePx)
        val northEast = project(GeoPoint(bounds.north, bounds.east), 0.0, tileSizePx)
        val spanX = abs(northEast.x - southWest.x)
        val spanY = abs(southWest.y - northEast.y)
        val availableX = (widthPx - 2 * paddingPx).coerceAtLeast(1.0)
        val availableY = (heightPx - 2 * paddingPx).coerceAtLeast(1.0)
        val zoomX = if (spanX > EPSILON) log2(availableX / spanX) else maxZoom
        val zoomY = if (spanY > EPSILON) log2(availableY / spanY) else maxZoom
        val zoom = min(min(zoomX, zoomY), maxZoom).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val center = unproject(
            x = (southWest.x + northEast.x) / 2.0,
            y = (southWest.y + northEast.y) / 2.0,
            zoom = 0.0,
            tileSize = tileSizePx
        )
        return MapCamera(center, zoom)
    }

    private const val EPSILON = 1e-9
}

class MapViewport(
    val camera: MapCamera,
    val widthPx: Double,
    val heightPx: Double,
    val tileSizePx: Double
) {
    private val centerWorld = WebMercator.project(camera.center, camera.zoom, tileSizePx)

    fun toScreen(point: GeoPoint): ScreenPoint {
        val world = WebMercator.project(point, camera.zoom, tileSizePx)
        return ScreenPoint(
            x = world.x - centerWorld.x + widthPx / 2.0,
            y = world.y - centerWorld.y + heightPx / 2.0
        )
    }

    fun toGeo(x: Double, y: Double): GeoPoint = WebMercator.unproject(
        x = centerWorld.x + (x - widthPx / 2.0),
        y = centerWorld.y + (y - heightPx / 2.0),
        zoom = camera.zoom,
        tileSize = tileSizePx
    )

    fun metersPerPixel(): Double =
        GeoMath.metersPerPixel(camera.center.latitude, camera.zoom, tileSizePx)

    fun isVisible(point: GeoPoint, marginPx: Double = 0.0): Boolean {
        val screen = toScreen(point)
        return screen.x >= -marginPx && screen.x <= widthPx + marginPx &&
            screen.y >= -marginPx && screen.y <= heightPx + marginPx
    }

    fun hitTest(markers: List<MapMarker>, x: Double, y: Double, radiusPx: Double): Long? {
        var bestId: Long? = null
        var bestDistance = Double.MAX_VALUE
        for (marker in markers) {
            val screen = toScreen(marker.point)
            val distance = hypot(screen.x - x, screen.y - y)
            if (distance <= radiusPx && distance < bestDistance) {
                bestDistance = distance
                bestId = marker.id
            }
        }
        return bestId
    }

    fun visibleTiles(maxTiles: Int = MAX_TILES): List<VisibleTile> {
        val tileZoom = floor(camera.zoom).toInt().coerceIn(0, WebMercator.MAX_ZOOM.toInt())
        val drawSize = tileSizePx * 2.0.pow(camera.zoom - tileZoom)
        val tilesPerSide = 1 shl tileZoom
        val leftWorld = centerWorld.x - widthPx / 2.0
        val topWorld = centerWorld.y - heightPx / 2.0
        val firstX = floor(leftWorld / drawSize).toInt()
        val lastX = floor((leftWorld + widthPx) / drawSize).toInt()
        val firstY = floor(topWorld / drawSize).toInt().coerceAtLeast(0)
        val lastY = floor((topWorld + heightPx) / drawSize).toInt().coerceAtMost(tilesPerSide - 1)
        val result = ArrayList<VisibleTile>()
        for (tileY in firstY..lastY) {
            for (tileX in firstX..lastX) {
                if (result.size >= maxTiles) return result
                result.add(
                    VisibleTile(
                        key = TileKey(tileZoom, Math.floorMod(tileX, tilesPerSide), tileY),
                        left = tileX * drawSize - leftWorld,
                        top = tileY * drawSize - topWorld,
                        size = drawSize
                    )
                )
            }
        }
        return result
    }

    companion object {
        const val MAX_TILES = 80
    }
}

fun MapCamera.transformed(
    centroidX: Double,
    centroidY: Double,
    panX: Double,
    panY: Double,
    zoomChange: Double,
    widthPx: Double,
    heightPx: Double,
    tileSizePx: Double,
    minZoom: Double = WebMercator.MIN_ZOOM,
    maxZoom: Double = WebMercator.MAX_ZOOM
): MapCamera {
    val anchor = MapViewport(this, widthPx, heightPx, tileSizePx).toGeo(centroidX, centroidY)
    val newZoom = if (zoomChange > 0.0) (zoom + log2(zoomChange)).coerceIn(minZoom, maxZoom) else zoom
    val anchorWorld = WebMercator.project(anchor, newZoom, tileSizePx)
    val centerX = anchorWorld.x - (centroidX + panX - widthPx / 2.0)
    val centerY = anchorWorld.y - (centroidY + panY - heightPx / 2.0)
    return MapCamera(WebMercator.unproject(centerX, centerY, newZoom, tileSizePx), newZoom)
}
