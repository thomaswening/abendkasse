package io.github.thomaswening.abendkasse.invoice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

/**
 * German date and amount formats on the invoice
 * ([REQ-009](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-009)).
 */
class GermanFormatsTest {

    @Test
    fun `a date is written day, month and year with dots`() {
        // Act
        val formatted = formatGermanDate(LocalDate.of(2026, 9, 19))

        // Assert
        assertEquals("19.09.2026", formatted)
    }

    @Test
    fun `a single-digit day and month get a leading zero`() {
        // Act
        val formatted = formatGermanDate(LocalDate.of(2027, 2, 1))

        // Assert
        assertEquals("01.02.2027", formatted)
    }

    /** [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006) */
    @Test
    fun `a time is written on the 24-hour clock with a leading zero`() {
        // Act
        val formatted = formatGermanTime(LocalTime.of(1, 5))

        // Assert
        assertEquals("01:05", formatted)
    }

    @Test
    fun `an amount has a decimal comma and the currency EUR`() {
        // Act
        val formatted = formatEuro(5_000)

        // Assert
        assertEquals("50,00 EUR", formatted)
    }

    @Test
    fun `an amount under one euro keeps both cent digits`() {
        // Act
        val formatted = formatEuro(5)

        // Assert
        assertEquals("0,05 EUR", formatted)
    }

    @Test
    fun `thousands are separated by a dot`() {
        // Act
        val formatted = formatEuro(125_050)

        // Assert
        assertEquals("1.250,50 EUR", formatted)
    }

    @Test
    fun `millions get a second thousands separator`() {
        // Act
        val formatted = formatEuro(100_000_000)

        // Assert
        assertEquals("1.000.000,00 EUR", formatted)
    }

    @Test
    fun `a negative amount is refused`() {
        // Act and assert
        assertThrows(IllegalArgumentException::class.java) { formatEuro(-1) }
    }
}
