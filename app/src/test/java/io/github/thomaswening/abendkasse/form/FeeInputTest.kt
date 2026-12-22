package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.invoice.Fee
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

private val SOURCE = FeeSource(LocalDate.of(2026, 9, 5), "Example Night")
private val FLAT_FEE_OF_250 = FeeSuggestion(Fee.Flat(cents = 25_000), SOURCE)
private val RATE_OF_50 = FeeSuggestion(Fee.Hourly(rateCents = 5_000), SOURCE)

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

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015), [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a suggested hourly rate is filled in with its kind`() {
        // Act
        val fee = FeeInput().withSuggestion(RATE_OF_50)

        // Assert
        assertEquals(FeeInput(kind = FeeKind.HOURLY, rateText = "50,00", suggestion = RATE_OF_50), fee)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a suggested flat fee is filled in with its kind`() {
        // Act
        val fee = FeeInput().withSuggestion(FLAT_FEE_OF_250)

        // Assert
        assertEquals(FeeInput(kind = FeeKind.FLAT, flatText = "250,00", suggestion = FLAT_FEE_OF_250), fee)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a typed flat fee stays when an hourly rate is suggested`() {
        // Arrange
        val typed = FeeInput().afterTyped("300")

        // Act
        val fee = typed.withSuggestion(RATE_OF_50)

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
        val fee = typed.withSuggestion(FLAT_FEE_OF_250)

        // Assert
        assertEquals("300 EUR", fee.shownText)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a suggested fee gives way to the next suggestion`() {
        // Arrange
        val suggested = FeeInput().withSuggestion(FLAT_FEE_OF_250)

        // Act
        val fee = suggested.withSuggestion(RATE_OF_50)

        // Assert
        assertEquals(FeeInput().withSuggestion(RATE_OF_50), fee)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a suggested fee is emptied when nothing is suggested any more`() {
        // Arrange
        val suggested = FeeInput().withSuggestion(RATE_OF_50)

        // Act
        val fee = suggested.withSuggestion(null)

        // Assert
        assertEquals(FeeInput(), fee)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `the hourly rate chosen before any suggestion stays chosen`() {
        // Arrange
        val chosen = FeeInput().afterKindChosen(FeeKind.HOURLY)

        // Act
        val fee = chosen.withSuggestion(null)

        // Assert
        assertEquals(FeeKind.HOURLY, fee.kind)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a suggested fee says which gig it comes from`() {
        // Act
        val fee = FeeInput().withSuggestion(FLAT_FEE_OF_250)

        // Assert
        assertEquals(FLAT_FEE_OF_250.source, fee.shownSource)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a fee changed by the performer comes from no gig`() {
        // Act
        val fee = FeeInput().withSuggestion(FLAT_FEE_OF_250).afterTyped("300")

        // Assert
        assertNull(fee.shownSource)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015), [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `the other kind of fee comes from no gig`() {
        // Act
        val fee = FeeInput().withSuggestion(FLAT_FEE_OF_250).afterKindChosen(FeeKind.HOURLY)

        // Assert
        assertNull(fee.shownSource)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a fee typed before the suggestion differs from a flat fee`() {
        // Arrange
        val typed = FeeInput().afterTyped("300")

        // Act
        val differing = typed.withSuggestion(FLAT_FEE_OF_250).differingSuggestion

        // Assert
        assertEquals(FLAT_FEE_OF_250, differing)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015), [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a fee typed before the suggestion differs from an hourly rate`() {
        // Arrange
        val typed = FeeInput().afterTyped("300")

        // Act
        val differing = typed.withSuggestion(RATE_OF_50).differingSuggestion

        // Assert
        assertEquals(RATE_OF_50, differing)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a fee typed before the suggestion that is the same differs from nothing`() {
        // Arrange
        val typed = FeeInput().afterTyped("250")

        // Act
        val differing = typed.withSuggestion(FLAT_FEE_OF_250).differingSuggestion

        // Assert
        assertNull(differing)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `typing the fee again settles the difference`() {
        // Arrange
        val typed = FeeInput().afterTyped("300").withSuggestion(FLAT_FEE_OF_250)

        // Act
        val differing = typed.afterTyped("310").differingSuggestion

        // Assert
        assertNull(differing)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a suggested fee changed afterwards differs from nothing`() {
        // Arrange
        val suggested = FeeInput().withSuggestion(FLAT_FEE_OF_250)

        // Act
        val differing = suggested.afterTyped("300").differingSuggestion

        // Assert
        assertNull(differing)
    }
}
