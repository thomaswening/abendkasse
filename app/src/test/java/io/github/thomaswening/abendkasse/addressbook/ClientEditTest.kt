package io.github.thomaswening.abendkasse.addressbook

import io.github.thomaswening.abendkasse.form.EXAMPLE_EVENTS_WITH_EMAIL
import io.github.thomaswening.abendkasse.form.FormProblem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests of a stored client while it is edited ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)). */
class ClientEditTest {

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `a client left as it is has no problem and no change`() {
        // Act
        val edit = ClientEdit(EXAMPLE_EVENTS_WITH_EMAIL)

        // Assert
        assertEquals(emptyMap<ClientField, FormProblem>(), edit.problems)
        assertFalse(edit.isChanged)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `every empty field but the email address is refused`() {
        // Act
        val problems = ClientEdit(EXAMPLE_EVENTS_WITH_EMAIL, name = "", street = " ", postalCode = "", city = "", email = "").problems

        // Assert
        val expected = listOf(ClientField.NAME, ClientField.STREET, ClientField.POSTAL_CODE, ClientField.CITY)
        assertEquals(expected.associateWith { FormProblem.MISSING }, problems)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a postal code of four digits and an impossible email address are refused`() {
        // Act
        val problems = ClientEdit(EXAMPLE_EVENTS_WITH_EMAIL, postalCode = "2045", email = "kasse@").problems

        // Assert
        val expected = mapOf(ClientField.POSTAL_CODE to FormProblem.NOT_FIVE_DIGITS, ClientField.EMAIL to FormProblem.NOT_AN_EMAIL_ADDRESS)
        assertEquals(expected, problems)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a street without a number is only remarked on`() {
        // Act
        val edit = ClientEdit(EXAMPLE_EVENTS_WITH_EMAIL, street = "Am Markt")

        // Assert
        assertTrue(edit.lacksHouseNumber)
        assertEquals(emptyMap<ClientField, FormProblem>(), edit.problems)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `the changed client is stored without the spaces around its details`() {
        // Act
        val edited = ClientEdit(EXAMPLE_EVENTS_WITH_EMAIL, email = " kasse@example.org ").edited

        // Assert
        assertEquals(EXAMPLE_EVENTS_WITH_EMAIL.copy(email = "kasse@example.org"), edited)
    }
}
