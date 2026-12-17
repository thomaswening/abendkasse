package io.github.thomaswening.abendkasse.invoice

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

/**
 * The fee of a gig, flat or by the hour
 * ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)).
 */
class FeeTest {

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a flat fee is the same whatever the gig's length`() {
        // Act
        val cents = Fee.Flat(cents = 25_000).centsFor(HOURLY_GIG)

        // Assert
        assertEquals(25_000L, cents)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048), example */
    @Test
    fun `50 EUR an hour from 23-00 to 05-30 is 325 EUR`() {
        // Act
        val cents = HOURLY_RATE.centsFor(HOURLY_GIG)

        // Assert
        assertEquals(32_500L, cents)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `an hourly fee counts minutes past the hour without rounding the length`() {
        // Arrange
        val gig = EVENING_GIG.copy(start = LocalTime.of(20, 0), end = LocalTime.of(21, 6))

        // Act
        val cents = HOURLY_RATE.centsFor(gig)

        // Assert
        assertEquals(5_500L, cents)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `an hourly fee with a fraction of a cent rounds half a cent up`() {
        // Arrange
        val gig = EVENING_GIG.copy(start = LocalTime.of(20, 0), end = LocalTime.of(20, 7))

        // Act
        val cents = HOURLY_RATE.centsFor(gig)

        // Assert
        assertEquals(583L, cents)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `an hourly fee rounds up from exactly half a cent`() {
        // Arrange
        val gig = EVENING_GIG.copy(start = LocalTime.of(20, 0), end = LocalTime.of(20, 1))

        // Act
        val cents = Fee.Hourly(rateCents = 30).centsFor(gig)

        // Assert
        assertEquals(1L, cents)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `50 EUR an hour from 23-00 to 05-30 on the night the clocks go forward is 275 EUR`() {
        // Act
        val cents = HOURLY_RATE.centsFor(CLOCKS_FORWARD_GIG)

        // Assert
        assertEquals(27_500L, cents)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `50 EUR an hour from 23-00 to 05-30 on the night the clocks go back is 375 EUR`() {
        // Act
        val cents = HOURLY_RATE.centsFor(CLOCKS_BACK_GIG)

        // Assert
        assertEquals(37_500L, cents)
    }
}
