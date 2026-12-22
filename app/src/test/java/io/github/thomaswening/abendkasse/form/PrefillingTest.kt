package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.database.LastInvoice
import io.github.thomaswening.abendkasse.profile.ProfileSwitches
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

/** Tests of which values of a venue's last invoice the switches let through ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)). */
class PrefillingTest {
    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `after installation only the fee is pre-filled`() {
        // Act
        val venue = CLUB_WITH_LAST_INVOICE.prefilling(ProfileSwitches())

        // Assert
        assertEquals(LastInvoice(flatFeeCents = 25_000), venue.lastInvoice)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `with the switch for the times on, both times are pre-filled`() {
        // Arrange
        val switches = ProfileSwitches(prefillsFee = false, prefillsTimes = true)

        // Act
        val venue = CLUB_WITH_LAST_INVOICE.prefilling(switches)

        // Assert
        assertEquals(LastInvoice(start = LocalTime.of(23, 0), end = LocalTime.of(4, 0)), venue.lastInvoice)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `with the switch for the event name on, the event name is pre-filled`() {
        // Arrange
        val switches = ProfileSwitches(prefillsFee = false, prefillsEventName = true)

        // Act
        val venue = CLUB_WITH_LAST_INVOICE.prefilling(switches)

        // Assert
        assertEquals(LastInvoice(eventName = "Example Night"), venue.lastInvoice)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `the venue's hourly rate is pre-filled with every switch off`() {
        // Arrange
        val switches = ProfileSwitches(prefillsFee = false)

        // Act
        val venue = HALLE_NORD.prefilling(switches)

        // Assert
        assertEquals(5_000L, venue.hourlyRateCents)
    }
}
