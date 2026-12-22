package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.invoice.Fee
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests of the fee as the form holds it ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)). */
class FeeInputTest {

    @Test
    fun `switching to the hourly rate and back keeps the typed flat fee`() {
        // Arrange
        val fee = FeeInput().afterTyped("300").afterKindChosen(FeeKind.HOURLY).afterTyped("50")

        // Act
        val back = fee.afterKindChosen(FeeKind.FLAT)

        // Assert
        assertEquals("300", back.shownText)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a venue with an hourly rate pre-fills the rate`() {
        // Act
        val fee = FeeInput().forVenue(rateCents = 5_000, lastFlatCents = null)

        // Assert
        assertEquals(FeeInput(kind = FeeKind.HOURLY, rateText = "50,00", prefilledRateCents = 5_000), fee)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a venue without a rate pre-fills the flat fee of its last invoice`() {
        // Act
        val fee = FeeInput().forVenue(rateCents = null, lastFlatCents = 25_000)

        // Assert
        assertEquals(FeeInput(kind = FeeKind.FLAT, flatText = "250,00", prefilledFlatCents = 25_000), fee)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015), [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `the venue's rate goes before its last flat fee`() {
        // Act
        val fee = FeeInput().forVenue(rateCents = 5_000, lastFlatCents = 25_000)

        // Assert
        assertEquals(FeeKind.HOURLY, fee.kind)
        assertEquals("", fee.flatText)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a typed flat fee stays for a venue with an hourly rate`() {
        // Arrange
        val typed = FeeInput().afterTyped("300")

        // Act
        val fee = typed.forVenue(rateCents = 5_000, lastFlatCents = null)

        // Assert
        assertEquals(FeeKind.FLAT, fee.kind)
        assertEquals("300", fee.shownText)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a typed text that is no amount stays too`() {
        // Arrange
        val typed = FeeInput().afterTyped("300 EUR")

        // Act
        val fee = typed.forVenue(rateCents = null, lastFlatCents = 25_000)

        // Assert
        assertEquals("300 EUR", fee.shownText)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a pre-filled fee follows the next venue`() {
        // Arrange
        val prefilled = FeeInput().forVenue(rateCents = null, lastFlatCents = 25_000)

        // Act
        val fee = prefilled.forVenue(rateCents = null, lastFlatCents = 40_000)

        // Assert
        assertEquals("400,00", fee.shownText)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a pre-filled fee is emptied for a venue that proposes none`() {
        // Arrange
        val prefilled = FeeInput().forVenue(rateCents = 5_000, lastFlatCents = null)

        // Act
        val fee = prefilled.forVenue(rateCents = null, lastFlatCents = null)

        // Assert
        assertEquals(FeeInput(), fee)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a fee typed before the venue differs from the last flat fee`() {
        // Arrange
        val typed = FeeInput().afterTyped("300")

        // Act
        val proposal = typed.forVenue(rateCents = null, lastFlatCents = 25_000).differingProposal

        // Assert
        assertEquals(Fee.Flat(cents = 25_000), proposal)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015), [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a fee typed before the venue differs from the venue's rate`() {
        // Arrange
        val typed = FeeInput().afterTyped("300")

        // Act
        val proposal = typed.forVenue(rateCents = 5_000, lastFlatCents = null).differingProposal

        // Assert
        assertEquals(Fee.Hourly(rateCents = 5_000), proposal)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a fee typed before the venue that is the last flat fee differs from nothing`() {
        // Arrange
        val typed = FeeInput().afterTyped("250")

        // Act
        val proposal = typed.forVenue(rateCents = null, lastFlatCents = 25_000).differingProposal

        // Assert
        assertNull(proposal)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `typing the fee again settles the difference`() {
        // Arrange
        val typed = FeeInput().afterTyped("300").forVenue(rateCents = null, lastFlatCents = 25_000)

        // Act
        val proposal = typed.afterTyped("310").differingProposal

        // Assert
        assertNull(proposal)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a pre-filled fee changed afterwards differs from nothing`() {
        // Arrange
        val prefilled = FeeInput().forVenue(rateCents = null, lastFlatCents = 25_000)

        // Act
        val proposal = prefilled.afterTyped("300").differingProposal

        // Assert
        assertNull(proposal)
    }
}
