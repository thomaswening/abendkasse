package io.github.thomaswening.abendkasse.invoice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

private val DAY_IN_2026: LocalDate = LocalDate.of(2026, 9, 20)

/** Tests of the issued numbers as the invoice form proposes and checks a number with them. */
class IssuedNumbersTest {

    /** [REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038) */
    @Test
    fun `the next number is the highest of the invoice date's year plus one`() {
        // Arrange
        val issued = IssuedNumbers(setOf(InvoiceNumber(2026, 2), InvoiceNumber(2026, 5), InvoiceNumber(2025, 90)))

        // Act
        val next = issued.next(DAY_IN_2026)

        // Assert
        assertEquals(InvoiceNumber(2026, 6), next)
    }

    /** [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `a year without numbers starts at 001`() {
        // Arrange
        val issued = IssuedNumbers(setOf(InvoiceNumber(2025, 90)))

        // Act
        val next = issued.next(DAY_IN_2026)

        // Assert
        assertEquals(InvoiceNumber(2026, 1), next)
    }

    /** [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `an issued number is known as issued`() {
        // Arrange
        val issued = IssuedNumbers(setOf(InvoiceNumber(2026, 3)))

        // Act and assert
        assertTrue(InvoiceNumber(2026, 3) in issued)
    }

    /** [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `a number never issued is free`() {
        // Arrange
        val issued = IssuedNumbers(setOf(InvoiceNumber(2026, 3)))

        // Act and assert
        assertFalse(InvoiceNumber(2026, 4) in issued)
    }
}
