package ua.kpi.stations

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.stations.map.MapCamera
import ua.kpi.stations.map.MapMarker
import ua.kpi.stations.map.MapViewport
import ua.kpi.stations.map.TileKey
import ua.kpi.stations.map.WebMercator
import ua.kpi.stations.map.transformed
import ua.kpi.stations.model.GeoBounds
import ua.kpi.stations.model.GeoPoint

class WebMercatorTest {

    private val tile = 256.0
    private val kyiv = GeoPoint(50.4501, 30.5234)

    private fun viewport(zoom: Double = 12.0, center: GeoPoint = kyiv) =
        MapViewport(MapCamera(center, zoom), 400.0, 800.0, tile)

    @Test
    fun worldCornersAtZoomZero() {
        val origin = WebMercator.project(GeoPoint(0.0, 0.0), 0.0, tile)
        assertEquals(128.0, origin.x, 1e-9)
        assertEquals(128.0, origin.y, 1e-9)
        assertEquals(0.0, WebMercator.project(GeoPoint(0.0, -180.0), 0.0, tile).x, 1e-9)
        assertEquals(256.0, WebMercator.project(GeoPoint(0.0, 180.0), 0.0, tile).x, 1e-9)
    }

    @Test
    fun projectionRoundTripsAtAllZoomLevels() {
        for (zoom in listOf(3.0, 10.0, 15.5, 19.0)) {
            val world = WebMercator.project(kyiv, zoom, tile)
            val back = WebMercator.unproject(world.x, world.y, zoom, tile)
            assertEquals(kyiv.latitude, back.latitude, 1e-7)
            assertEquals(kyiv.longitude, back.longitude, 1e-7)
        }
    }

    @Test
    fun latitudeIsClampedToMercatorLimit() {
        val polar = WebMercator.project(GeoPoint(89.0, 0.0), 0.0, tile)
        assertEquals(0.0, polar.y, 1e-3)
    }

    @Test
    fun cameraCenterProjectsToScreenCenter() {
        val screen = viewport().toScreen(kyiv)
        assertEquals(200.0, screen.x, 1e-6)
        assertEquals(400.0, screen.y, 1e-6)
    }

    @Test
    fun screenAndGeoCoordinatesRoundTrip() {
        val view = viewport()
        val point = GeoPoint(50.46, 30.50)
        val screen = view.toScreen(point)
        val back = view.toGeo(screen.x, screen.y)
        assertEquals(point.latitude, back.latitude, 1e-9)
        assertEquals(point.longitude, back.longitude, 1e-9)
    }

    @Test
    fun eastIsRightAndNorthIsUp() {
        val view = viewport()
        val east = view.toScreen(GeoPoint(kyiv.latitude, kyiv.longitude + 0.01))
        val north = view.toScreen(GeoPoint(kyiv.latitude + 0.01, kyiv.longitude))
        assertTrue(east.x > 200.0)
        assertTrue(north.y < 400.0)
    }

    @Test
    fun hitTestPicksNearestMarkerWithinRadius() {
        val view = viewport(zoom = 15.0)
        val markers = listOf(
            MapMarker(1, kyiv),
            MapMarker(2, GeoPoint(kyiv.latitude, kyiv.longitude + 0.0003))
        )
        assertEquals(1L, view.hitTest(markers, 200.0, 400.0, 20.0))
        assertEquals(2L, view.hitTest(markers, 206.0, 400.0, 20.0))
        assertNull(view.hitTest(markers, 50.0, 50.0, 20.0))
    }

    @Test
    fun visibleTilesCoverTheWholeViewport() {
        val tiles = viewport(zoom = 12.0).visibleTiles()
        assertTrue(tiles.isNotEmpty())
        assertTrue(tiles.all { it.key.zoom == 12 && abs(it.size - 256.0) < 1e-9 })
        assertTrue(tiles.minOf { it.left } <= 0.0)
        assertTrue(tiles.maxOf { it.left + it.size } >= 400.0)
        assertTrue(tiles.minOf { it.top } <= 0.0)
        assertTrue(tiles.maxOf { it.top + it.size } >= 800.0)
    }

    @Test
    fun visibleTilesContainTheTileUnderTheCenter() {
        val center = WebMercator.project(kyiv, 10.0, tile)
        val expected = TileKey(10, floor(center.x / tile).toInt(), floor(center.y / tile).toInt())
        val tiles = viewport(zoom = 10.0).visibleTiles()
        assertTrue(tiles.any { it.key == expected })
    }

    @Test
    fun fractionalZoomScalesTileSize() {
        val tiles = viewport(zoom = 10.5).visibleTiles()
        assertTrue(tiles.all { it.key.zoom == 10 })
        assertTrue(tiles.all { abs(it.size - 256.0 * sqrt(2.0)) < 1e-6 })
    }

    @Test
    fun tileLimitIsRespected() {
        assertEquals(3, viewport(zoom = 12.0).visibleTiles(maxTiles = 3).size)
    }

    @Test
    fun tileIndicesWrapAroundTheAntimeridianAndStayInsideRows() {
        val wrap = viewport(zoom = 5.0, center = GeoPoint(10.0, 179.9)).visibleTiles()
        assertTrue(wrap.all { it.key.x in 0 until 32 })
        val polar = viewport(zoom = 3.0, center = GeoPoint(84.0, 0.0)).visibleTiles()
        assertTrue(polar.all { it.key.y in 0 until 8 })
    }

    @Test
    fun panKeepsTheGeoPointUnderTheFinger() {
        val camera = MapCamera(kyiv, 13.0)
        val before = MapViewport(camera, 400.0, 800.0, tile).toGeo(120.0, 300.0)
        val after = camera.transformed(120.0, 300.0, 40.0, -25.0, 1.0, 400.0, 800.0, tile)
        val anchored = MapViewport(after, 400.0, 800.0, tile).toGeo(160.0, 275.0)
        assertEquals(before.latitude, anchored.latitude, 1e-9)
        assertEquals(before.longitude, anchored.longitude, 1e-9)
        assertEquals(13.0, after.zoom, 1e-12)
    }

    @Test
    fun pinchZoomKeepsTheGeoPointUnderTheCentroid() {
        val camera = MapCamera(kyiv, 13.0)
        val before = MapViewport(camera, 400.0, 800.0, tile).toGeo(300.0, 500.0)
        val after = camera.transformed(300.0, 500.0, 0.0, 0.0, 2.0, 400.0, 800.0, tile)
        val anchored = MapViewport(after, 400.0, 800.0, tile).toGeo(300.0, 500.0)
        assertEquals(14.0, after.zoom, 1e-9)
        assertEquals(before.latitude, anchored.latitude, 1e-9)
        assertEquals(before.longitude, anchored.longitude, 1e-9)
    }

    @Test
    fun zoomIsClampedToSupportedRange() {
        val camera = MapCamera(kyiv, 13.0)
        assertEquals(WebMercator.MAX_ZOOM, camera.transformed(0.0, 0.0, 0.0, 0.0, 1e9, 400.0, 800.0, tile).zoom, 1e-12)
        assertEquals(WebMercator.MIN_ZOOM, camera.transformed(0.0, 0.0, 0.0, 0.0, 1e-9, 400.0, 800.0, tile).zoom, 1e-12)
    }

    @Test
    fun fitBoundsPlacesBothCornersInsideThePaddedViewport() {
        val bounds = GeoBounds(50.35, 30.35, 50.52, 30.68)
        val camera = WebMercator.fitBounds(bounds, 400.0, 800.0, 40.0, tile)
        val view = MapViewport(camera, 400.0, 800.0, tile)
        val southWest = view.toScreen(GeoPoint(50.35, 30.35))
        val northEast = view.toScreen(GeoPoint(50.52, 30.68))
        assertTrue(southWest.x >= 40.0 - 1e-6)
        assertTrue(northEast.x <= 360.0 + 1e-6)
        assertTrue(northEast.y >= 40.0 - 1e-6)
        assertTrue(southWest.y <= 760.0 + 1e-6)
    }

    @Test
    fun fitBoundsOfSinglePointUsesMaximumZoom() {
        val point = GeoPoint(50.45, 30.52)
        val camera = WebMercator.fitBounds(GeoBounds(50.45, 30.52, 50.45, 30.52), 400.0, 800.0, 40.0, tile)
        assertEquals(17.0, camera.zoom, 1e-9)
        assertEquals(point.latitude, camera.center.latitude, 1e-9)
        assertEquals(point.longitude, camera.center.longitude, 1e-9)
    }
}
