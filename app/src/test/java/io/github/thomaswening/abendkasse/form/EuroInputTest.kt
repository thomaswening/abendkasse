package io.github.thomaswening.abendkasse.form

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests of how a typed amount in euro is read ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)). */
class EuroInputTest {

    @Test
    fun `whole euros are read as euros`() {
        // Act and assert
        assertEquals(25_000L, parseEuroCents("250"))
    }

    @Test
    fun `one digit after the comma is tens of cents`() {
        // Act and assert
        assertEquals(25_050L, parseEuroCents("250,5"))
    }

    @Test
    fun `a point is read as the decimal separator`() {
        // Act and assert
        assertEquals(25_050L, parseEuroCents("250.50"))
    }

    @Test
    fun `a thousands separator is refused because it reads as cents too`() {
        // Act and assert
        assertNull(parseEuroCents("1.000"))
    }

    @Test
    fun `three digits after the comma are refused`() {
        // Act and assert
        assertNull(parseEuroCents("250,505"))
    }

    @Test
    fun `letters are refused`() {
        // Act and assert
        assertNull(parseEuroCents("250 EUR"))
    }

    @Test
    fun `a rate is shown with comma and two digits of cents`() {
        // Act and assert
        assertEquals("50,00", formatEuroForInput(5_000))
    }
}
