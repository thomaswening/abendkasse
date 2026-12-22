package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.profile.ProfileSwitches
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests of what the past invoices suggest and what the switches let through ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)). */
class RememberedTest {

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `after installation the last invoice fills in only the client beside the fee`() {
        // Act
        val prefilled = REMEMBERED.prefilledFor(CLUB_EXAMPLE.id)

        // Assert
        assertEquals(PrefilledFromVenue(clientId = EXAMPLE_EVENTS.id), prefilled)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `with the switch for the times on, both times are filled in`() {
        // Arrange
        val remembered = REMEMBERED.copy(switches = ProfileSwitches(prefillsTimes = true))

        // Act
        val prefilled = remembered.prefilledFor(CLUB_EXAMPLE.id)

        // Assert
        assertEquals(PrefilledFromVenue(start = CLUB_NIGHT.start, end = CLUB_NIGHT.end, clientId = EXAMPLE_EVENTS.id), prefilled)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `with the switch for the event name on, the event name is filled in`() {
        // Arrange
        val remembered = REMEMBERED.copy(switches = ProfileSwitches(prefillsEventName = true))

        // Act
        val prefilled = remembered.prefilledFor(CLUB_EXAMPLE.id)

        // Assert
        assertEquals(PrefilledFromVenue(eventName = "Example Night", clientId = EXAMPLE_EVENTS.id), prefilled)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015), [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `with the switch for the fee off, neither a flat fee nor a rate is suggested`() {
        // Arrange
        val remembered = REMEMBERED.copy(switches = ProfileSwitches(prefillsFee = false))

        // Act
        val suggestions = listOf(
            remembered.suggestedFee(EXAMPLE_EVENTS.id, CLUB_EXAMPLE.id),
            remembered.suggestedFee(NORD_BOOKING.id, HALLE_NORD.id),
        )

        // Assert
        assertEquals(listOf(null, null), suggestions)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a client without an invoice has no suggested fee`() {
        // Arrange
        val remembered = REMEMBERED.copy(pastInvoices = listOf(HALLE_NIGHT))

        // Act
        val suggestion = remembered.suggestedFee(EXAMPLE_EVENTS.id, CLUB_EXAMPLE.id)

        // Assert
        assertNull(suggestion)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `an invoice whose client was deleted suggests no fee to a new client`() {
        // Arrange
        val remembered = REMEMBERED.copy(pastInvoices = listOf(CLUB_NIGHT.copy(clientId = null)))

        // Act
        val suggestion = remembered.suggestedFee(clientId = null, venueId = CLUB_EXAMPLE.id)

        // Assert
        assertNull(suggestion)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a new venue takes nothing from an invoice whose venue was deleted`() {
        // Arrange
        val remembered = REMEMBERED_WITH_EVERY_SWITCH.copy(pastInvoices = listOf(CLUB_NIGHT.copy(venueId = null)))

        // Act
        val prefilled = remembered.prefilledFor(venueId = null)

        // Assert
        assertEquals(PrefilledFromVenue(), prefilled)
    }
}
