package io.github.thomaswening.abendkasse.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The German banks' published example IBAN, which belongs to no account. */
private const val EXAMPLE_IBAN = "DE89 3704 0044 0532 0130 00"

/** Tests of the IBAN check that the setup uses for the bank details ([REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046)). */
class IbanTest {

    @Test
    fun `a correct IBAN is accepted`() {
        // Act and assert
        assertTrue(isValidIban(EXAMPLE_IBAN))
    }

    @Test
    fun `an IBAN in small letters without spaces is accepted`() {
        // Act and assert
        assertTrue(isValidIban("de89370400440532013000"))
    }

    @Test
    fun `an IBAN with one wrong digit is refused`() {
        // Act and assert
        assertFalse(isValidIban("DE89 3704 0044 0532 0130 01"))
    }

    @Test
    fun `an IBAN with two digits swapped is refused`() {
        // Act and assert
        assertFalse(isValidIban("DE89 3704 0044 0532 0103 00"))
    }

    @Test
    fun `a text that is no IBAN is refused`() {
        // Act and assert
        assertFalse(isValidIban("12345"))
    }

    @Test
    fun `an IBAN is printed in groups of four`() {
        // Act
        val printed = formatIban("de89370400440532013000")

        // Assert
        assertEquals(EXAMPLE_IBAN, printed)
    }
}
