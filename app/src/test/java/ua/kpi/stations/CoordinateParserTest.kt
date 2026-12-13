package ua.kpi.stations

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.stations.model.CoordinateInput
import ua.kpi.stations.model.CoordinateParser
import ua.kpi.stations.model.GeoPoint

class CoordinateParserTest {

    @Test
    fun blankFieldsMeanAutomaticPlacement() {
        assertEquals(CoordinateInput.Auto, CoordinateParser.parse("", " "))
    }

    @Test
    fun commaAndDotDecimalsAreAccepted() {
        assertEquals(CoordinateInput.Valid(GeoPoint(50.45, 30.52)), CoordinateParser.parse("50,45", "30.52"))
    }

    @Test
    fun oneMissingValueIsInvalid() {
        assertTrue(CoordinateParser.parse("50.4", "") is CoordinateInput.Invalid)
        assertTrue(CoordinateParser.parse("", "30.5") is CoordinateInput.Invalid)
    }

    @Test
    fun textAndNanAreInvalid() {
        assertTrue(CoordinateParser.parse("abc", "30") is CoordinateInput.Invalid)
        assertTrue(CoordinateParser.parse("NaN", "30") is CoordinateInput.Invalid)
    }

    @Test
    fun outOfRangeValuesAreInvalid() {
        assertTrue(CoordinateParser.parse("91", "30") is CoordinateInput.Invalid)
        assertTrue(CoordinateParser.parse("50", "-181") is CoordinateInput.Invalid)
        assertEquals(CoordinateInput.Valid(GeoPoint(-90.0, 180.0)), CoordinateParser.parse("-90", "180"))
    }
}
