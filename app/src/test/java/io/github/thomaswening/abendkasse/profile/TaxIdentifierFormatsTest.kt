package io.github.thomaswening.abendkasse.profile

import io.github.thomaswening.abendkasse.invoice.TaxIdentifierKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests of the form checks of the postal code and of the three numbers
 * ([REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046)).
 * The numbers are invented. The VAT ID's last digit is the check digit of its first eight.
 */
class TaxIdentifierFormatsTest {

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `a postal code of five digits is accepted`() {
        // Act and assert
        assertTrue(isValidPostalCode("20095"))
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `a postal code of four digits is refused`() {
        // Act and assert
        assertFalse(isValidPostalCode("2009"))
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `a tax number in a federal state's form is accepted`() {
        // Act and assert
        assertTrue(isValidTaxIdentifier(TaxIdentifierKind.TAX_NUMBER, "12/345/67890"))
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `a tax number in the federal form of 13 digits is accepted`() {
        // Act and assert
        assertTrue(isValidTaxIdentifier(TaxIdentifierKind.TAX_NUMBER, "2212034567890"))
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `a tax number of nine digits is refused`() {
        // Act and assert
        assertFalse(isValidTaxIdentifier(TaxIdentifierKind.TAX_NUMBER, "12/345/6789"))
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `a tax number of 14 digits is refused`() {
        // Act and assert
        assertFalse(isValidTaxIdentifier(TaxIdentifierKind.TAX_NUMBER, "22120345678901"))
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `a tax number with a letter is refused`() {
        // Act and assert
        assertFalse(isValidTaxIdentifier(TaxIdentifierKind.TAX_NUMBER, "12/345/6789O"))
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `a VAT ID with its check digit is accepted`() {
        // Act and assert
        assertTrue(isValidTaxIdentifier(TaxIdentifierKind.VAT_ID, "DE123456788"))
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `a VAT ID in small letters with spaces is accepted`() {
        // Act and assert
        assertTrue(isValidTaxIdentifier(TaxIdentifierKind.VAT_ID, "de 123 456 788"))
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `a VAT ID with a wrong check digit is refused`() {
        // Act and assert
        assertFalse(isValidTaxIdentifier(TaxIdentifierKind.VAT_ID, "DE123456789"))
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `a VAT ID of eight digits is refused`() {
        // Act and assert
        assertFalse(isValidTaxIdentifier(TaxIdentifierKind.VAT_ID, "DE12345678"))
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `a small-business ID in its form is accepted`() {
        // Act and assert
        assertTrue(isValidTaxIdentifier(TaxIdentifierKind.SMALL_BUSINESS_ID, "DE123456789-00001"))
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `a small-business ID without its last five digits is refused`() {
        // Act and assert
        assertFalse(isValidTaxIdentifier(TaxIdentifierKind.SMALL_BUSINESS_ID, "DE123456789"))
    }

    @Test
    fun `a VAT ID is kept without spaces and in capitals`() {
        // Act and assert
        assertEquals("DE123456788", normalisedTaxIdentifier(TaxIdentifierKind.VAT_ID, "de 123 456 788"))
    }

    @Test
    fun `a tax number keeps its slashes`() {
        // Act and assert
        assertEquals("12/345/67890", normalisedTaxIdentifier(TaxIdentifierKind.TAX_NUMBER, " 12/345/67890 "))
    }
}
