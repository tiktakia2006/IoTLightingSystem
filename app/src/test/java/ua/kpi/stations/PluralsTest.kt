package ua.kpi.stations

import org.junit.Assert.assertEquals
import org.junit.Test
import ua.kpi.stations.model.lampsCount
import ua.kpi.stations.model.measurementsCount
import ua.kpi.stations.model.pluralUk
import ua.kpi.stations.model.stationsCount

class PluralsTest {

    @Test
    fun formsFollowTheLastDigits() {
        val forms = listOf("станція", "станції", "станцій")
        fun form(n: Int) = pluralUk(n, forms[0], forms[1], forms[2])
        assertEquals("станцій", form(0))
        assertEquals("станція", form(1))
        assertEquals("станції", form(2))
        assertEquals("станції", form(4))
        assertEquals("станцій", form(5))
        assertEquals("станцій", form(11))
        assertEquals("станцій", form(12))
        assertEquals("станцій", form(14))
        assertEquals("станція", form(21))
        assertEquals("станції", form(22))
        assertEquals("станцій", form(25))
        assertEquals("станцій", form(111))
        assertEquals("станція", form(101))
    }

    @Test
    fun helpersPrefixTheNumber() {
        assertEquals("1 станція", stationsCount(1))
        assertEquals("27 станцій", stationsCount(27))
        assertEquals("21 світильник", lampsCount(21))
        assertEquals("3 світильники", lampsCount(3))
        assertEquals("12 світильників", lampsCount(12))
        assertEquals("2 вимірювання", measurementsCount(2))
        assertEquals("5 вимірювань", measurementsCount(5))
    }
}
