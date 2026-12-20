package io.github.thomaswening.abendkasse.invoice

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

/** The day a gig ends and how long it lasts. */
class GigTest {

    /** [REQ-007](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-007) */
    @Test
    fun `a gig whose end time is earlier than its start time ends the next day`() {
        // Act
        val endDate = PAST_MIDNIGHT_GIG.endDate

        // Assert
        assertEquals(LocalDate.of(2026, 9, 20), endDate)
    }

    /** [REQ-007](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-007) */
    @Test
    fun `an evening gig ends the day it starts`() {
        // Act
        val endDate = EVENING_GIG.endDate

        // Assert
        assertEquals(LocalDate.of(2026, 8, 14), endDate)
    }

    /** [REQ-007](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-007) */
    @Test
    fun `a gig that ends at its start time ends the next day`() {
        // Arrange
        val gig = EVENING_GIG.copy(end = EVENING_GIG.start)

        // Act
        val endDate = gig.endDate

        // Assert
        assertEquals(gig.date.plusDays(1), endDate)
    }

    /** [REQ-007](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-007), [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a gig that ends at its start time lasts 24 hours`() {
        // Arrange
        val gig = EVENING_GIG.copy(end = EVENING_GIG.start)

        // Act
        val length = gig.length

        // Assert
        assertEquals(Duration.ofHours(24), length)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a gig from 23-00 to 05-30 lasts six and a half hours`() {
        // Act
        val length = HOURLY_GIG.length

        // Assert
        assertEquals(Duration.ofMinutes(390), length)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a gig's length counts every minute, unrounded`() {
        // Arrange
        val gig = EVENING_GIG.copy(start = LocalTime.of(20, 0), end = LocalTime.of(21, 7))

        // Act
        val length = gig.length

        // Assert
        assertEquals(Duration.ofMinutes(67), length)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a gig through the night the clocks go forward lasts an hour less than its clock times`() {
        // Act
        val length = CLOCKS_FORWARD_GIG.length

        // Assert
        assertEquals(Duration.ofMinutes(330), length)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a gig through the night the clocks go back lasts an hour more than its clock times`() {
        // Act
        val length = CLOCKS_BACK_GIG.length

        // Assert
        assertEquals(Duration.ofMinutes(450), length)
    }
}
