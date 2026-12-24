package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.database.PastInvoice
import io.github.thomaswening.abendkasse.invoice.Fee
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** An invoice for a wedding at the club, which someone else had rented for one night, over 600,00 EUR. */
private val RENTED_NIGHT =
    CLUB_NIGHT.copy(clientId = NORD_BOOKING.id, eventName = "Hochzeit", gigDate = LocalDate.of(2026, 9, 12), fee = Fee.Flat(cents = 60_000))

/** An invoice for the club's New Year's Eve, at double the usual fee. */
private val SPECIAL_NIGHT =
    CLUB_NIGHT.copy(eventName = "Silvesterparty", gigDate = LocalDate.of(2026, 12, 31), fee = Fee.Flat(cents = 50_000))

/** An invoice of the club's client for a night at another venue, over 180,00 EUR. */
private val NIGHT_AT_THE_BAR = CLUB_NIGHT.copy(
    venueId = BAR_EXAMPLE.id,
    venueName = BAR_EXAMPLE.name,
    eventName = "Barabend",
    gigDate = LocalDate.of(2026, 9, 11),
    fee = Fee.Flat(cents = 18_000),
)

/**
 * The situations of a regular DJ that Thomas confirmed on 22 December 2026, each as the form fills itself in: the client
 * and the fee are those of the last time ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)).
 */
class LastTimeTest {

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `the same club and client again need no entry`() {
        // Act
        val form = EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED)

        // Assert
        assertEquals(ClientChoice.Known(EXAMPLE_EVENTS), form.client)
        assertEquals("250,00", form.fee.shownText)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a client that took over the event is suggested from the next invoice on`() {
        // Arrange
        val takenOver = CLUB_NIGHT.copy(clientId = NORD_BOOKING.id)

        // Act
        val form = EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE, rememberedAfter(takenOver, CLUB_NIGHT))

        // Assert
        assertEquals(ClientChoice.Known(NORD_BOOKING), form.client)
        assertEquals("250,00", form.fee.shownText)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `after a venue was rented once by someone else, picking the usual client brings back its own fee`() {
        // Arrange
        val remembered = rememberedAfter(RENTED_NIGHT, CLUB_NIGHT)
        val suggested = EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE, remembered)

        // Act
        val form = suggested.afterClientPicked(EXAMPLE_EVENTS, remembered)

        // Assert
        assertEquals("600,00", suggested.fee.shownText)
        assertEquals("250,00", form.fee.shownText)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `of two parties taking turns at a venue, the last one comes first in the list`() {
        // Arrange
        val remembered = rememberedAfter(RENTED_NIGHT, CLUB_NIGHT)

        // Act
        val clients = EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE, remembered).clientSuggestions(remembered)

        // Assert
        assertEquals(listOf(NORD_BOOKING, EXAMPLE_EVENTS), clients)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a promoter at two venues has the fee of each venue`() {
        // Arrange
        val remembered = rememberedAfter(NIGHT_AT_THE_BAR, CLUB_NIGHT)

        // Act
        val atTheClub = EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE, remembered)
        val atTheBar = EMPTY_FORM.afterVenuePicked(BAR_EXAMPLE, remembered)

        // Assert
        assertEquals("250,00", atTheClub.fee.shownText)
        assertEquals("180,00", atTheBar.fee.shownText)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a promoter at a venue new to them has the fee of their last invoice, which names its venue`() {
        // Arrange
        val remembered = rememberedAfter(NIGHT_AT_THE_BAR, CLUB_NIGHT)

        // Act
        val form = EMPTY_FORM.afterVenuePicked(HALLE_NORD, remembered).afterClientPicked(EXAMPLE_EVENTS, remembered)

        // Assert
        assertEquals("180,00", form.fee.shownText)
        assertEquals(FeeSource(NIGHT_AT_THE_BAR.gigDate, "Barabend", otherVenueName = "Bar Example"), form.fee.shownSource)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015), [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `of two rates of one client at one venue, the last one is suggested`() {
        // Arrange
        val dearerNight = HALLE_NIGHT.copy(eventName = "Freitagsclub", fee = Fee.Hourly(rateCents = 6_000))

        // Act
        val form = EMPTY_FORM.afterVenuePicked(HALLE_NORD, rememberedAfter(dearerNight, HALLE_NIGHT))

        // Assert
        assertEquals("60,00", form.fee.shownText)
        assertEquals("Freitagsclub", form.fee.shownSource?.eventName)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `after a special night at double the fee, the form says which night the fee is from`() {
        // Act
        val form = EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE, rememberedAfter(SPECIAL_NIGHT, CLUB_NIGHT))

        // Assert
        assertEquals("500,00", form.fee.shownText)
        assertEquals(FeeSource(LocalDate.of(2026, 12, 31), "Silvesterparty"), form.fee.shownSource)
    }

    /** What abendkasse remembers after [invoices], the last one first. */
    private fun rememberedAfter(vararg invoices: PastInvoice): Remembered = REMEMBERED.copy(pastInvoices = invoices.toList())
}
