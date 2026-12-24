package io.github.thomaswening.abendkasse.addressbook

import io.github.thomaswening.abendkasse.form.CLUB_EXAMPLE
import io.github.thomaswening.abendkasse.form.FormProblem
import io.github.thomaswening.abendkasse.form.STADTHALLE_KIEL
import io.github.thomaswening.abendkasse.form.STADTHALLE_LUEBECK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

private val STORED = listOf(CLUB_EXAMPLE, STADTHALLE_KIEL, STADTHALLE_LUEBECK)

/** Tests of a stored venue while it is edited ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)). */
class VenueEditTest {

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `a venue left as it is has no problem and no change`() {
        // Act
        val edit = VenueEdit(STADTHALLE_KIEL, name = " Stadthalle ")

        // Assert
        assertEquals(emptyMap<VenueField, FormProblem>(), edit.problems(STORED))
        assertFalse(edit.isChanged)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `the name and city of another stored venue are refused at the city`() {
        // Act
        val problems = VenueEdit(STADTHALLE_KIEL, city = "lübeck ").problems(STORED)

        // Assert
        assertEquals(mapOf(VenueField.CITY to FormProblem.ALREADY_STORED), problems)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `an empty name and an empty city are refused`() {
        // Act
        val problems = VenueEdit(CLUB_EXAMPLE, name = " ", city = "").problems(STORED)

        // Assert
        assertEquals(mapOf(VenueField.NAME to FormProblem.MISSING, VenueField.CITY to FormProblem.MISSING), problems)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `the changed venue is stored without the spaces around it`() {
        // Act
        val edited = VenueEdit(STADTHALLE_KIEL, city = " Kiel-Süd ").edited

        // Assert
        assertEquals(STADTHALLE_KIEL.copy(city = "Kiel-Süd"), edited)
    }
}
