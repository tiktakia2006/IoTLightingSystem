package ua.kpi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.common.SeriesDescription

class SeriesDescriptionTest {

    @Test
    fun emptySeriesIsDescribedAsNoData() {
        assertEquals("Графік без даних", SeriesDescription.of(emptyList()))
    }

    @Test
    fun descriptionNamesCountRangeAndLastValue() {
        val text = SeriesDescription.of(listOf(10.0, 30.0, 20.0), "Вт")
        assertTrue(text.contains("3 точок"))
        assertTrue(text.contains("Мінімум 10.0 Вт"))
        assertTrue(text.contains("максимум 30.0 Вт"))
        assertTrue(text.contains("останнє значення 20.0 Вт"))
    }

    @Test
    fun unitIsOptional() {
        assertTrue(SeriesDescription.of(listOf(1.0)).contains("Мінімум 1.0,"))
    }
}
