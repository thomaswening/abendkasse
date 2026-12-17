package io.github.thomaswening.abendkasse.invoice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** A fee of 250,00 EUR, in cents. */
private const val FEE_CENTS = 25_000L

/**
 * The tax data of an invoice
 * ([REQ-030](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-030),
 * [REQ-008](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-008)).
 */
class InvoiceAmountsTest {

    /** [REQ-030](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-030) */
    @Test
    fun `a small-business invoice records its tax case, net amount, a VAT rate of zero and no VAT`() {
        // Act
        val amounts = InvoiceAmounts.smallBusiness(FEE_CENTS)

        // Assert
        assertEquals(
            InvoiceAmounts(TaxCase.SMALL_BUSINESS, netCents = FEE_CENTS, vatRatePercent = 0, vatCents = 0),
            amounts,
        )
    }

    /** [REQ-008](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-008) */
    @Test
    fun `the total of a small-business invoice is its fee`() {
        // Act
        val amounts = InvoiceAmounts.smallBusiness(FEE_CENTS)

        // Assert
        assertEquals(FEE_CENTS, amounts.totalCents)
    }

    /** [REQ-008](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-008) */
    @Test
    fun `VAT under the small-business rule is refused`() {
        // Act and assert
        assertThrows(IllegalArgumentException::class.java) {
            InvoiceAmounts(TaxCase.SMALL_BUSINESS, netCents = FEE_CENTS, vatRatePercent = 19, vatCents = 4_750)
        }
    }

    @Test
    fun `a net amount of zero is refused`() {
        // Act and assert
        assertThrows(IllegalArgumentException::class.java) { InvoiceAmounts.smallBusiness(netCents = 0) }
    }
}
