package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.database.DraftContent
import io.github.thomaswening.abendkasse.database.FormPart
import io.github.thomaswening.abendkasse.database.KnownVenue
import io.github.thomaswening.abendkasse.invoice.Client
import io.github.thomaswening.abendkasse.invoice.ItemLineTemplate
import io.github.thomaswening.abendkasse.invoice.PostalAddress
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

/** A day after [TODAY], on which a waiting draft is opened again. */
private val LATER_DAY: LocalDate = TODAY.plusDays(3)

/** The new venue of [COMPLETE_FORM_WITH_NEW_CLIENT], as another invoice stored it meanwhile. */
private val KELLER_EXAMPLE = KnownVenue(
    id = 9,
    name = "Keller Example",
    city = "Bremen",
    client = EXAMPLE_EVENTS.copy(
        id = 8,
        client = Client("Keller Kultur e. V.", PostalAddress(street = "Kellerweg 1", postalCode = "28195", city = "Bremen")),
    ),
    hourlyRateCents = 4_000,
)

/**
 * Tests that a form comes back from its draft as it was left, and which values follow the day and the venue
 * ([REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051), [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053)).
 */
class DraftMappingTest {

    /** [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051) */
    @Test
    fun `a draft for a known venue gives back the same form`(){
        // Arrange
        val form = COMPLETE_FORM

        // Act
        val reopened = form.toDraftContent().openedOn(TODAY)

        // Assert
        assertEquals(form, reopened)
    }

    /** [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051) */
    @Test
    fun `a draft for a new venue gives back its city, client and address`(){
        // Arrange
        val form = COMPLETE_FORM_WITH_NEW_CLIENT

        // Act
        val reopened = form.toDraftContent().openedOn(TODAY)

        // Assert
        assertEquals(form, reopened)
    }

    /** [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051) */
    @Test
    fun `a draft with a single entry gives back the rest empty`(){
        // Arrange
        val form = EMPTY_FORM.afterStartPicked(LocalTime.of(22, 0))

        // Act
        val reopened = form.toDraftContent().openedOn(TODAY)

        // Assert
        assertEquals(form, reopened)
    }

    /** [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051), [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `a draft gives back the rate, the item line, the number and the dates the performer changed`(){
        // Arrange
        val form = COMPLETE_FORM
            .afterVenuePicked(HALLE_NORD)
            .afterFeeTyped("55,5")
            .afterKeepingRateChosen(true)
            .afterItemLineEdited("DJ-Set in zwei Teilen")
            .afterNumberTyped("2026-0")
            .afterInvoiceDatePicked(TODAY)

        // Act
        val reopened = form.toDraftContent().openedOn(TODAY)

        // Assert
        assertEquals(form, reopened)
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `an invoice date never changed is the day the draft is opened`(){
        // Arrange
        val draft = COMPLETE_FORM.toDraftContent()

        // Act
        val reopened = draft.openedOn(LATER_DAY)

        // Assert
        assertEquals(LATER_DAY, reopened.invoiceDate)
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `an invoice date the performer changed stays`(){
        // Arrange
        val draft = COMPLETE_FORM.afterInvoiceDatePicked(TODAY).toDraftContent()

        // Act
        val reopened = draft.openedOn(LATER_DAY)

        // Assert
        assertEquals(TODAY, reopened.invoiceDate)
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `the gig date stays, also one the performer never changed`(){
        // Arrange
        val draft = EMPTY_FORM.afterEventNameTyped("Winter Night").toDraftContent()

        // Act
        val reopened = draft.openedOn(LATER_DAY)

        // Assert
        assertEquals(TODAY, reopened.gigDate)
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `a known venue shows its present name, city and client`(){
        // Arrange
        val draft = COMPLETE_FORM.toDraftContent()
        val corrected = CLUB_EXAMPLE.copy(name = "Club Beispiel", city = "Lübeck", client = NORD_BOOKING)

        // Act
        val reopened = draft.openedOn(TODAY, venues = listOf(corrected))

        // Assert
        assertEquals(VenueChoice.Known(corrected), reopened.venue)
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `a changed rate of the venue leaves the rate of the draft`(){
        // Arrange
        val draft = COMPLETE_FORM.afterVenuePicked(HALLE_NORD).toDraftContent()
        val dearer = HALLE_NORD.copy(hourlyRateCents = 6_000)

        // Act
        val reopened = draft.openedOn(TODAY, venues = listOf(dearer))

        // Assert
        assertEquals("50,00", reopened.fee.shownText)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `a venue stored meanwhile by another draft is not stored a second time`(){
        // Arrange
        val draft = COMPLETE_FORM_WITH_NEW_CLIENT.toDraftContent()

        // Act
        val reopened = draft.openedOn(TODAY, venues = listOf(KELLER_EXAMPLE))

        // Assert
        assertEquals(VenueChoice.Known(KELLER_EXAMPLE), reopened.venue)
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `a venue stored meanwhile leaves the fee of the draft`(){
        // Arrange
        val draft = COMPLETE_FORM_WITH_NEW_CLIENT.toDraftContent()

        // Act
        val reopened = draft.openedOn(TODAY, venues = listOf(KELLER_EXAMPLE))

        // Assert
        assertEquals(COMPLETE_FORM_WITH_NEW_CLIENT.fee, reopened.fee)
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `a venue of the same name with another client stays a new one`(){
        // Arrange
        val draft = COMPLETE_FORM_WITH_NEW_CLIENT.toDraftContent()
        val namesake = KELLER_EXAMPLE.copy(client = NORD_BOOKING)

        // Act
        val reopened = draft.openedOn(TODAY, venues = listOf(namesake))

        // Assert
        assertEquals(COMPLETE_FORM_WITH_NEW_CLIENT.venue, reopened.venue)
    }

    /** [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052) */
    @Test
    fun `a draft opens at the part where it was left`() {
        // Arrange
        val draft = COMPLETE_FORM.at(FormPart.INVOICE).toDraftContent()

        // Act
        val reopened = draft.openedOn(TODAY)

        // Assert
        assertEquals(FormPart.INVOICE, reopened.part)
    }

    /** [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052) */
    @Test
    fun `a draft left at a new venue stored meanwhile opens at part 1`() {
        // Arrange
        val draft = COMPLETE_FORM_WITH_NEW_CLIENT.afterNewVenueOpened().toDraftContent()

        // Act
        val reopened = draft.openedOn(TODAY, venues = listOf(KELLER_EXAMPLE))

        // Assert
        assertEquals(FormPart.GIG, reopened.part)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a draft keeps which notes were confirmed`() {
        // Arrange
        val draft = FORM_WITH_EVERY_NOTE.afterNotesConfirmed(TODAY).toDraftContent()

        // Act
        val reopened = draft.openedOn(LATER_DAY)

        // Assert
        assertEquals(emptySet<FormField>(), reopened.unconfirmedNotes(LATER_DAY))
    }

    private fun DraftContent.openedOn(day: LocalDate, venues: List<KnownVenue> = KNOWN_VENUES): InvoiceFormState =
        toForm(ItemLineTemplate.DEFAULT, venues, KNOWN_CLIENTS, day)
}
