package ua.kpi.practical_example_6

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.practical_example_6.forms.LampFormState
import ua.kpi.practical_example_6.forms.LampFormValidator
import ua.kpi.practical_example_6.forms.Zones
import ua.kpi.practical_example_6.forms.toNumberOrNull

class LampFormValidatorTest {

    @Test
    fun name_blankIsRejected() {
        assertNotNull(LampFormValidator.validateName("  "))
        assertNull(LampFormValidator.validateName("Люстра"))
    }

    @Test
    fun power_mustBeNumberInRange() {
        assertNotNull(LampFormValidator.validatePower("abc"))
        assertNotNull(LampFormValidator.validatePower("0"))
        assertNotNull(LampFormValidator.validatePower("1500"))
        assertNull(LampFormValidator.validatePower("60"))
        assertNull(LampFormValidator.validatePower("7,5"))
    }

    @Test
    fun brightness_mustBeIntegerFrom0To100() {
        assertNotNull(LampFormValidator.validateBrightness("101"))
        assertNotNull(LampFormValidator.validateBrightness("5.5"))
        assertNull(LampFormValidator.validateBrightness("50"))
    }

    @Test
    fun hours_mustBeFrom0To24() {
        assertNotNull(LampFormValidator.validateHours("25"))
        assertNull(LampFormValidator.validateHours("6,5"))
    }

    @Test
    fun zone_mustBeOneOfTheKnownZones() {
        assertNotNull(LampFormValidator.validateZone(""))
        assertNotNull(LampFormValidator.validateZone("Гараж"))
        assertNotNull(LampFormValidator.validateZone("кухня"))
        Zones.names.forEach { assertNull(LampFormValidator.validateZone(it)) }
    }

    @Test
    fun emptyFormHasErrorsAndFilledFormHasNone() {
        assertTrue(LampFormValidator.validate(LampFormState()).hasErrors)
        val form = LampFormState("Люстра", "Кухня", "60", "50", "6", true)
        assertFalse(LampFormValidator.validate(form).hasErrors)
    }

    @Test
    fun toNumberOrNull_rejectsGarbageAndNaN() {
        assertEquals(4.5, "4,5".toNumberOrNull() ?: 0.0, 0.0001)
        assertNull("NaN".toNumberOrNull())
        assertNull("abc".toNumberOrNull())
    }
}
