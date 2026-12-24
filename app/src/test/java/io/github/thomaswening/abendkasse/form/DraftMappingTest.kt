package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.database.DraftContent
import io.github.thomaswening.abendkasse.database.FormPart
import io.github.thomaswening.abendkasse.database.KnownClient
import io.github.thomaswening.abendkasse.database.KnownVenue
import io.github.thomaswening.abendkasse.invoice.Client
import io.github.thomaswening.abendkasse.invoice.Fee
import io.github.thomaswening.abendkasse.invoice.ItemLineTemplate
import io.github.thomaswening.abendkasse.invoice.PostalAddress
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

/** A day after [TODAY], on which a waiting draft is opened again. */
private val LATER_DAY: LocalDate = TODAY.plusDays(3)

/** The new venue of [COMPLETE_FORM_WITH_NEW_CLIENT], as another invoice stored it meanwhile. */
private val KELLER_EXAMPLE = KnownVenue(id = 9, name = "Keller Example", city = "Bremen")

/** The new client of [COMPLETE_FORM_WITH_NEW_CLIENT], as another invoice stored it meanwhile. */
private val KELLER_KULTUR = KnownClient(
    id = 8,
    client = Client("Keller Kultur e. V.", PostalAddress(street = "Kellerweg 1", postalCode = "28195", city = "Bremen")),
    email = "buero@example.org",
)

/** What abendkasse remembers once the venue and the client of [COMPLETE_FORM_WITH_NEW_CLIENT] are stored. */
private val WITH_KELLER_STORED = Remembered(venues = listOf(KELLER_EXAMPLE), clients = listOf(KELLER_KULTUR))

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
        val form = COMPLETE_HOURLY_FORM
            .afterFeeTyped("55,5")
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
    fun `a stored venue shows its present name and city`(){
        // Arrange
        val draft = COMPLETE_FORM.toDraftContent()
        val corrected = CLUB_EXAMPLE.copy(name = "Club Beispiel", city = "Lübeck")

        // Act
        val reopened = draft.openedOn(TODAY, REMEMBERED.copy(venues = listOf(corrected)))

        // Assert
        assertEquals(VenueChoice.Known(corrected), reopened.venue)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `a venue stored meanwhile by another draft is not stored a second time`(){
        // Arrange
        val draft = COMPLETE_FORM_WITH_NEW_CLIENT.toDraftContent()

        // Act
        val reopened = draft.openedOn(TODAY, WITH_KELLER_STORED)

        // Assert
        assertEquals(VenueChoice.Known(KELLER_EXAMPLE), reopened.venue)
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `a venue stored meanwhile leaves the fee of the draft`(){
        // Arrange
        val draft = COMPLETE_FORM_WITH_NEW_CLIENT.toDraftContent()

        // Act
        val reopened = draft.openedOn(TODAY, WITH_KELLER_STORED)

        // Assert
        assertEquals(COMPLETE_FORM_WITH_NEW_CLIENT.fee, reopened.fee)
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
        val draft = COMPLETE_FORM_WITH_NEW_CLIENT.afterDetailsOpened().toDraftContent()

        // Act
        val reopened = draft.openedOn(TODAY, WITH_KELLER_STORED)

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

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015), [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051) */
    @Test
    fun `a draft gives back what was pre-filled and what was typed before the venue`() {
        // Arrange
        val form = FORM_WITH_FEE_TYPED_BEFORE_VENUE.afterEventNameTyped("Winter Night")

        // Act
        val reopened = form.toDraftContent().openedOn(TODAY)

        // Assert
        assertEquals(form, reopened)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023), [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051) */
    @Test
    fun `a draft gives back a new client's email address`() {
        // Arrange
        val form = COMPLETE_FORM_WITH_NEW_CLIENT.afterClientEmailTyped("kasse@example.org")

        // Act
        val reopened = form.toDraftContent().openedOn(TODAY)

        // Assert
        assertEquals(form, reopened)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023), [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `a draft whose client was deleted keeps its email address`() {
        // Arrange
        val draft = COMPLETE_FORM.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED_WITH_EMAIL).toDraftContent()

        // Act
        val reopened = draft.copy(clientId = null).openedOn(TODAY, REMEMBERED.copy(clients = emptyList()))

        // Assert
        assertEquals("buchhaltung@example.com", reopened.recipient)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023), [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `a draft follows the client's present address`() {
        // Arrange
        val draft = COMPLETE_FORM.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED_WITH_EMAIL).toDraftContent()
        val changed = EXAMPLE_EVENTS.copy(email = "buero@example.org")

        // Act
        val reopened = draft.openedOn(TODAY, REMEMBERED.copy(clients = listOf(changed)))

        // Assert
        assertEquals("buero@example.org", reopened.recipient)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023), [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `a client stored meanwhile keeps its address, whatever the draft typed for it`() {
        // Arrange
        val draft = COMPLETE_FORM_WITH_NEW_CLIENT.afterClientEmailTyped("kasse@example.org").toDraftContent()

        // Act
        val reopened = draft.openedOn(TODAY, WITH_KELLER_STORED)

        // Assert
        assertEquals("buero@example.org", reopened.recipient)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023), [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `a new client without an address takes the one stored meanwhile`() {
        // Arrange
        val draft = COMPLETE_FORM_WITH_NEW_CLIENT.toDraftContent()

        // Act
        val reopened = draft.openedOn(TODAY, WITH_KELLER_STORED)

        // Assert
        assertEquals("buero@example.org", reopened.recipient)
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `a draft keeps its client when a later invoice for the venue went to another one`() {
        // Arrange
        val draft = COMPLETE_FORM.toDraftContent()
        val laterInvoice = CLUB_NIGHT.copy(clientId = NORD_BOOKING.id)

        // Act
        val reopened = draft.openedOn(TODAY, REMEMBERED.copy(pastInvoices = listOf(laterInvoice, CLUB_NIGHT)))

        // Assert
        assertEquals(ClientChoice.Known(EXAMPLE_EVENTS), reopened.client)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015), [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `a draft keeps its suggested fee and where it comes from when a later invoice had another fee`() {
        // Arrange
        val form = EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED)
        val laterInvoice = CLUB_NIGHT.copy(fee = Fee.Flat(cents = 40_000))

        // Act
        val reopened = form.toDraftContent().openedOn(TODAY, REMEMBERED.copy(pastInvoices = listOf(laterInvoice, CLUB_NIGHT)))

        // Assert
        assertEquals(form.fee, reopened.fee)
    }

    /** [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051) */
    @Test
    fun `a draft for a stored venue gives back a new client`() {
        // Arrange
        val form = COMPLETE_FORM_WITH_OTHER_CLIENT

        // Act
        val reopened = form.toDraftContent().openedOn(TODAY)

        // Assert
        assertEquals(form, reopened)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `a venue stored meanwhile keeps the client chosen in the draft`() {
        // Arrange
        val draft = COMPLETE_FORM_WITH_NEW_CLIENT.toDraftContent()

        // Act
        val reopened = draft.openedOn(TODAY, WITH_KELLER_STORED.copy(clients = listOf(NORD_BOOKING)))

        // Assert
        assertEquals(VenueChoice.Known(KELLER_EXAMPLE), reopened.venue)
        assertEquals(COMPLETE_FORM_WITH_NEW_CLIENT.client, reopened.client)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015), [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `a client still filled in after reopening follows the next venue`() {
        // Arrange
        val draft = EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED).toDraftContent()

        // Act
        val moved = draft.openedOn(TODAY).afterVenuePicked(HALLE_NORD, REMEMBERED)

        // Assert
        assertEquals(ClientChoice.Known(NORD_BOOKING), moved.client)
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014), [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051) */
    @Test
    fun `a draft with a name several venues have still asks which one is meant`() {
        // Arrange
        val form = EMPTY_FORM.afterVenueTyped("Stadthalle", REMEMBERED_WITH_TWO_STADTHALLEN)

        // Act
        val reopened = form.toDraftContent().openedOn(TODAY, REMEMBERED_WITH_TWO_STADTHALLEN)

        // Assert
        assertEquals(form, reopened)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051) */
    @Test
    fun `a draft for a new venue of a stored name keeps its own city`() {
        // Arrange
        val form = EMPTY_FORM.afterVenueTyped("Stadthalle", REMEMBERED_WITH_TWO_STADTHALLEN)
            .afterNamesakeStarted(REMEMBERED_WITH_TWO_STADTHALLEN)
            .afterVenueCityTyped("Rostock", REMEMBERED_WITH_TWO_STADTHALLEN)

        // Act
        val reopened = form.toDraftContent().openedOn(TODAY, REMEMBERED_WITH_TWO_STADTHALLEN)

        // Assert
        assertEquals(VenueChoice.New(name = "Stadthalle", city = "Rostock"), reopened.venue)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `a draft for a new venue uses the one stored meanwhile, however its name was capitalised`() {
        // Arrange
        val draft = COMPLETE_FORM_WITH_NEW_CLIENT.toDraftContent().copy(venueName = "keller example ", venueCity = "BREMEN")

        // Act
        val reopened = draft.openedOn(TODAY, WITH_KELLER_STORED)

        // Assert
        assertEquals(VenueChoice.Known(KELLER_EXAMPLE), reopened.venue)
    }

    private fun DraftContent.openedOn(day: LocalDate, remembered: Remembered = REMEMBERED): InvoiceFormState =
        toForm(ItemLineTemplate.DEFAULT, remembered, day)
}
