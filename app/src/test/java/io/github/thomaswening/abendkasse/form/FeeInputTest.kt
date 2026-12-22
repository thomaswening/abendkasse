package io.github.thomaswening.abendkasse.form

import org.junit.Assert.assertEquals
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

    @Test
    fun `a venue with an hourly rate pre-fills the rate`() {
        // Act
        val fee = FeeInput().forVenueRate(5_000)

        // Assert
        assertEquals(FeeInput(kind = FeeKind.HOURLY, rateText = "50,00", prefilledRateCents = 5_000), fee)
    }

    @Test
    fun `a venue without an hourly rate makes the fee flat`() {
        // Arrange
        val fee = FeeInput(kind = FeeKind.HOURLY, rateText = "50,00")

        // Act
        val forVenue = fee.forVenueRate(null)

        // Assert
        assertEquals(FeeKind.FLAT, forVenue.kind)
    }
}
