package ua.kpi

import org.junit.Assert.assertEquals
import org.junit.Test
import ua.kpi.practical_example_1.DisplayFor as DisplayFor1
import ua.kpi.practical_example_2.DisplayFor as DisplayFor2
import ua.kpi.practical_example_3.DisplayFor as DisplayFor3
import ua.kpi.practical_example_4.DisplayFor as DisplayFor4
import ua.kpi.practical_example_5.DisplayFor as DisplayFor5
import ua.kpi.practical_example_6.DisplayFor as DisplayFor6
import ua.kpi.practical_example_7.DisplayFor as DisplayFor7
import ua.kpi.practical_example_8.DisplayFor as DisplayFor8
import ua.kpi.practical_example_9.DisplayFor as DisplayFor9
import ua.kpi.practical_example_10.DisplayFor as DisplayFor10
import ua.kpi.practical_example_11.DisplayFor as DisplayFor11
import ua.kpi.practical_example_12.DisplayFor as DisplayFor12
import ua.kpi.practical_example_13.DisplayFor as DisplayFor13
import ua.kpi.practical_example_14.DisplayFor as DisplayFor14
import ua.kpi.practical_example_15.DisplayFor as DisplayFor15
import ua.kpi.practical_example_16.DisplayFor as DisplayFor16
import ua.kpi.practical_example_17.DisplayFor as DisplayFor17
import ua.kpi.practical_example_18.DisplayFor as DisplayFor18
import ua.kpi.practical_example_19.DisplayFor as DisplayFor19
import ua.kpi.practical_example_20.DisplayFor as DisplayFor20
import ua.kpi.practical_example_21.DisplayFor as DisplayFor21
import ua.kpi.practical_example_22.DisplayFor as DisplayFor22
import ua.kpi.practical_example_23.DisplayFor as DisplayFor23
import ua.kpi.practical_example_24.DisplayFor as DisplayFor24
import ua.kpi.practical_example_25.DisplayFor as DisplayFor25
import ua.kpi.practical_example_26.DisplayFor as DisplayFor26
import ua.kpi.practical_example_27.DisplayFor as DisplayFor27

class DisplayLevelsTest {

    private fun assertLevels(names: List<String>) {
        assertEquals(listOf("BASIC_LEVEL", "MIDDLE_LEVEL", "ADVANCED_LEVEL"), names)
    }

    @Test
    fun everyPracticalWorkHasThreeLevelsInOrder() {
        assertLevels(DisplayFor1.values().map { it.name })
        assertLevels(DisplayFor2.values().map { it.name })
        assertLevels(DisplayFor3.values().map { it.name })
        assertLevels(DisplayFor4.values().map { it.name })
        assertLevels(DisplayFor5.values().map { it.name })
        assertLevels(DisplayFor6.values().map { it.name })
        assertLevels(DisplayFor7.values().map { it.name })
        assertLevels(DisplayFor8.values().map { it.name })
        assertLevels(DisplayFor9.values().map { it.name })
        assertLevels(DisplayFor10.values().map { it.name })
        assertLevels(DisplayFor11.values().map { it.name })
        assertLevels(DisplayFor12.values().map { it.name })
        assertLevels(DisplayFor13.values().map { it.name })
        assertLevels(DisplayFor14.values().map { it.name })
        assertLevels(DisplayFor15.values().map { it.name })
        assertLevels(DisplayFor16.values().map { it.name })
        assertLevels(DisplayFor17.values().map { it.name })
        assertLevels(DisplayFor18.values().map { it.name })
        assertLevels(DisplayFor19.values().map { it.name })
        assertLevels(DisplayFor20.values().map { it.name })
        assertLevels(DisplayFor21.values().map { it.name })
        assertLevels(DisplayFor22.values().map { it.name })
        assertLevels(DisplayFor23.values().map { it.name })
        assertLevels(DisplayFor24.values().map { it.name })
        assertLevels(DisplayFor25.values().map { it.name })
        assertLevels(DisplayFor26.values().map { it.name })
        assertLevels(DisplayFor27.values().map { it.name })
    }
}
