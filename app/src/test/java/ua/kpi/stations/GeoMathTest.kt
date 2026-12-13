package ua.kpi.stations

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.stations.geo.GeoMath
import ua.kpi.stations.geo.formatAccuracy
import ua.kpi.stations.geo.formatCoordinates
import ua.kpi.stations.geo.formatDistance
import ua.kpi.stations.geo.formatScale
import ua.kpi.stations.model.GeoBounds
import ua.kpi.stations.model.GeoPoint

class GeoMathTest {

    private val kyiv = GeoPoint(50.4501, 30.5234)
    private val lviv = GeoPoint(49.8397, 24.0297)
    private val origin = GeoPoint(0.0, 0.0)

    @Test
    fun distanceBetweenKyivAndLviv_isAboutFourHundredSixtyEightKilometres() {
        assertEquals(467_500.0, GeoMath.distanceMeters(kyiv, lviv), 1_000.0)
    }

    @Test
    fun distanceToSamePoint_isZeroAndSymmetric() {
        assertEquals(0.0, GeoMath.distanceMeters(kyiv, kyiv), 1e-9)
        assertEquals(GeoMath.distanceMeters(kyiv, lviv), GeoMath.distanceMeters(lviv, kyiv), 1e-6)
    }

    @Test
    fun oneDegreeOfLatitude_isAboutOneHundredElevenKilometres() {
        assertEquals(111_195.0, GeoMath.distanceMeters(origin, GeoPoint(1.0, 0.0)), 50.0)
    }

    @Test
    fun bearingFollowsCardinalDirections() {
        assertEquals(0.0, GeoMath.bearingDegrees(origin, GeoPoint(1.0, 0.0)), 1e-6)
        assertEquals(90.0, GeoMath.bearingDegrees(origin, GeoPoint(0.0, 1.0)), 1e-6)
        assertEquals(180.0, GeoMath.bearingDegrees(origin, GeoPoint(-1.0, 0.0)), 1e-6)
        assertEquals(270.0, GeoMath.bearingDegrees(origin, GeoPoint(0.0, -1.0)), 1e-6)
    }

    @Test
    fun compassDirectionNamesEightSectors() {
        assertEquals("північ", GeoMath.compassDirection(0.0))
        assertEquals("північ", GeoMath.compassDirection(22.0))
        assertEquals("північний схід", GeoMath.compassDirection(23.0))
        assertEquals("схід", GeoMath.compassDirection(90.0))
        assertEquals("південний схід", GeoMath.compassDirection(135.0))
        assertEquals("південь", GeoMath.compassDirection(180.0))
        assertEquals("південний захід", GeoMath.compassDirection(225.0))
        assertEquals("захід", GeoMath.compassDirection(270.0))
        assertEquals("північний захід", GeoMath.compassDirection(315.0))
        assertEquals("північ", GeoMath.compassDirection(359.0))
        assertEquals("схід", GeoMath.compassDirection(-270.0))
    }

    @Test
    fun interpolationClampsFractionToSegment() {
        val middle = GeoMath.interpolate(GeoPoint(10.0, 20.0), GeoPoint(20.0, 40.0), 0.5)
        assertEquals(15.0, middle.latitude, 1e-9)
        assertEquals(30.0, middle.longitude, 1e-9)
        assertEquals(GeoPoint(10.0, 20.0), GeoMath.interpolate(GeoPoint(10.0, 20.0), GeoPoint(20.0, 40.0), -3.0))
        assertEquals(GeoPoint(20.0, 40.0), GeoMath.interpolate(GeoPoint(10.0, 20.0), GeoPoint(20.0, 40.0), 7.0))
    }

    @Test
    fun scaleBarUsesRoundNumbers() {
        assertEquals(500, GeoMath.roundScaleMeters(730.0))
        assertEquals(100, GeoMath.roundScaleMeters(180.0))
        assertEquals(1_000, GeoMath.roundScaleMeters(1_500.0))
        assertEquals(2_000, GeoMath.roundScaleMeters(2_500.0))
        assertEquals(50, GeoMath.roundScaleMeters(60.0))
        assertEquals(1, GeoMath.roundScaleMeters(0.5))
    }

    @Test
    fun metersPerPixelHalvesWithEachZoomAndShrinksWithLatitude() {
        val equator = GeoMath.metersPerPixel(0.0, 10.0, 256.0)
        assertEquals(equator / 2.0, GeoMath.metersPerPixel(0.0, 11.0, 256.0), 1e-9)
        assertEquals(equator * 0.5, GeoMath.metersPerPixel(60.0, 10.0, 256.0), 1e-6)
    }

    @Test
    fun distanceFormattingUsesMetresAndKilometres() {
        assertEquals("менше 1 м", formatDistance(0.5))
        assertEquals("850 м", formatDistance(850.0))
        assertEquals("2,5 км", formatDistance(2_456.0))
        assertEquals("15 км", formatDistance(15_000.0))
    }

    @Test
    fun coordinateAccuracyAndScaleFormatting() {
        assertEquals("50,45012° пн. ш., 30,52346° сх. д.", formatCoordinates(GeoPoint(50.4501234, 30.5234567)))
        assertEquals("точність невідома", formatAccuracy(null))
        assertEquals("±12 м", formatAccuracy(12.7f))
        assertEquals("500 м", formatScale(500))
        assertEquals("2 км", formatScale(2_000))
    }

    @Test
    fun geoPointRejectsOutOfRangeCoordinates() {
        var thrown = 0
        try {
            GeoPoint(91.0, 0.0)
        } catch (e: IllegalArgumentException) {
            thrown++
        }
        try {
            GeoPoint(0.0, 181.0)
        } catch (e: IllegalArgumentException) {
            thrown++
        }
        assertEquals(2, thrown)
    }

    @Test
    fun boundsCoverAllPointsAndExposeCenter() {
        val bounds = GeoBounds.of(listOf(GeoPoint(50.0, 30.0), GeoPoint(52.0, 34.0), GeoPoint(51.0, 31.0)))
        requireNotNull(bounds)
        assertEquals(51.0, bounds.center.latitude, 1e-9)
        assertEquals(32.0, bounds.center.longitude, 1e-9)
        assertTrue(GeoPoint(51.0, 32.0) in bounds)
        assertTrue(GeoPoint(53.0, 32.0) !in bounds)
        assertEquals(null, GeoBounds.of(emptyList()))
    }
}
