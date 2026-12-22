package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.invoice.ItemLineTemplate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

private val START = LocalTime.of(23, 0)
private val END = LocalTime.of(1, 0)

/** What the invoice form holds and how each change moves it on. */
class InvoiceFormStateTest {

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a form opened at 18 00 dates the gig today`() {
        // Act
        val form = formOpenedAt(TODAY.atTime(18, 0))

        // Assert
        assertEquals(TODAY, form.gigDate)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a form opened at 17 59 dates the gig yesterday`() {
        // Act
        val form = formOpenedAt(TODAY.atTime(17, 59))

        // Assert
        assertEquals(TODAY.minusDays(1), form.gigDate)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a form opened after midnight dates the gig yesterday`() {
        // Act
        val form = formOpenedAt(TODAY.atTime(2, 30))

        // Assert
        assertEquals(TODAY.minusDays(1), form.gigDate)
    }

    /** [REQ-013](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-013) */
    @Test
    fun `the invoice date is today`() {
        // Act
        val form = formOpenedAt(TODAY.atTime(2, 30))

        // Assert
        assertEquals(TODAY, form.invoiceDate)
    }

    /** [REQ-013](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-013) */
    @Test
    fun `the invoice date can be changed`() {
        // Act
        val form = EMPTY_FORM.afterInvoiceDatePicked(TODAY.plusDays(2))

        // Assert
        assertEquals(TODAY.plusDays(2), form.invoiceDate)
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `an empty venue field offers every known venue in the order given`() {
        // Act
        val suggestions = EMPTY_FORM.venueSuggestions(KNOWN_VENUES)

        // Assert
        assertEquals(KNOWN_VENUES, suggestions)
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `typing narrows the venues to those whose name or city matches`() {
        // Arrange
        val form = EMPTY_FORM.afterVenueTyped("hamb", KNOWN_VENUES)

        // Act
        val suggestions = form.venueSuggestions(KNOWN_VENUES)

        // Assert
        assertEquals(listOf(CLUB_EXAMPLE, HALLE_NORD), suggestions)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `a picked venue brings its client`() {
        // Act
        val form = EMPTY_FORM.afterVenuePicked(HALLE_NORD)

        // Assert
        assertEquals(VenueChoice.Known(HALLE_NORD), form.venue)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `typing a known venue's full name picks it`() {
        // Act
        val form = EMPTY_FORM.afterVenueTyped("club example ", KNOWN_VENUES)

        // Assert
        assertEquals(VenueChoice.Known(CLUB_EXAMPLE), form.venue)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `typing an unknown name makes a new venue`() {
        // Act
        val form = EMPTY_FORM.afterVenueTyped("Keller Example", KNOWN_VENUES)

        // Assert
        assertEquals(VenueChoice.New(name = "Keller Example"), form.venue)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `changing a picked venue's name makes a new venue without its client`() {
        // Arrange
        val form = EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE)

        // Act
        val changed = form.afterVenueTyped("Club Example 2", KNOWN_VENUES)

        // Assert
        assertEquals(VenueChoice.New(name = "Club Example 2"), changed.venue)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `a new venue keeps its city while its name is typed on`() {
        // Arrange
        val form = EMPTY_FORM.afterVenueTyped("Keller", KNOWN_VENUES).afterVenueCityTyped("Bremen")

        // Act
        val typedOn = form.afterVenueTyped("Keller Example", KNOWN_VENUES)

        // Assert
        assertEquals(VenueChoice.New(name = "Keller Example", city = "Bremen"), typedOn.venue)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `a new venue can take a known client`() {
        // Arrange
        val form = EMPTY_FORM.afterVenueTyped("Keller Example", KNOWN_VENUES)

        // Act
        val withClient = form.afterClientPicked(NORD_BOOKING)

        // Assert
        assertEquals(VenueChoice.New(name = "Keller Example", client = ClientChoice.Known(NORD_BOOKING)), withClient.venue)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `a new venue can take a new client with name and address`() {
        // Arrange
        val form = EMPTY_FORM.afterVenueTyped("Keller Example", KNOWN_VENUES).afterClientTyped("Keller Kultur e. V.", KNOWN_CLIENTS)

        // Act
        val withAddress = form
            .afterClientAddressTyped(ClientAddressField.STREET, "Kellerweg 1")
            .afterClientAddressTyped(ClientAddressField.POSTAL_CODE, "28195")
            .afterClientAddressTyped(ClientAddressField.CITY, "Bremen")

        // Assert
        val expected = ClientChoice.New(name = "Keller Kultur e. V.", street = "Kellerweg 1", postalCode = "28195", city = "Bremen")
        assertEquals(VenueChoice.New(name = "Keller Example", client = expected), withAddress.venue)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `typing narrows the clients of a new venue`() {
        // Arrange
        val form = EMPTY_FORM.afterVenueTyped("Keller Example", KNOWN_VENUES).afterClientTyped("nord", KNOWN_CLIENTS)

        // Act
        val suggestions = form.clientSuggestions(KNOWN_CLIENTS)

        // Assert
        assertEquals(listOf(NORD_BOOKING), suggestions)
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014), [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006) */
    @Test
    fun `the item line is built from the template and the gig data`() {
        // Arrange
        val form = EMPTY_FORM
            .afterVenuePicked(CLUB_EXAMPLE)
            .afterEventNameTyped("Example Night")
            .afterGigDatePicked(TODAY.minusDays(1))
            .afterStartPicked(START)

        // Act
        val complete = form.afterEndPicked(END)

        // Assert
        assertEquals(
            "DJ-Tätigkeit am 19.09.2026, von 23:00 Uhr bis 20.09.2026 um 01:00 Uhr, „Example Night“, Club Example, Hamburg",
            complete.itemLine,
        )
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `the item line marks what is not entered yet`() {
        // Act
        val itemLine = EMPTY_FORM.itemLine

        // Assert
        assertEquals("DJ-Tätigkeit am 20.09.2026, von … bis …, „…“, …, …", itemLine)
    }

    /** [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006) */
    @Test
    fun `an edited item line is the one the invoice shows`() {
        // Act
        val form = EMPTY_FORM.afterItemLineEdited("DJ-Set in zwei Teilen")

        // Assert
        assertEquals("DJ-Set in zwei Teilen", form.itemLine)
    }

    /** [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006) */
    @Test
    fun `editing the item line leaves the template as it is`() {
        // Act
        val form = EMPTY_FORM.afterItemLineEdited("DJ-Set in zwei Teilen")

        // Assert
        assertEquals(ItemLineTemplate.DEFAULT, form.template)
    }

    /** [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006), decided by Thomas on 19 December 2026 */
    @Test
    fun `an edited item line is kept when the gig date changes`() {
        // Arrange
        val form = EMPTY_FORM.afterItemLineEdited("DJ-Set in zwei Teilen")

        // Act
        val changed = form.afterGigDatePicked(TODAY.minusDays(3))

        // Assert
        assertEquals("DJ-Set in zwei Teilen", changed.itemLine)
    }

    /** [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006), decided by Thomas on 19 December 2026 */
    @Test
    fun `an edited item line is outdated once the gig data changes`() {
        // Arrange
        val form = EMPTY_FORM.afterItemLineEdited("DJ-Set in zwei Teilen")

        // Act
        val changed = form.afterStartPicked(START)

        // Assert
        assertTrue(changed.isItemLineOutdated)
    }

    /** [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006) */
    @Test
    fun `an edited item line is not outdated while the gig data stays`() {
        // Act
        val form = EMPTY_FORM.afterItemLineEdited("DJ-Set in zwei Teilen").afterInvoiceDatePicked(TODAY.plusDays(1))

        // Assert
        assertFalse(form.isItemLineOutdated)
    }

    /** [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006), decided by Thomas on 19 December 2026 */
    @Test
    fun `an edited item line with another start time leaves out the gig data`() {
        // Arrange
        val form = EMPTY_FORM.afterStartPicked(START).afterEndPicked(END)

        // Act
        val edited = form.afterItemLineEdited("DJ-Tätigkeit am 20.09.2026, von 23:07 Uhr bis 21.09.2026 um 01:00 Uhr")

        // Assert
        assertEquals(listOf("23:00"), edited.gigDataMissingInItemLine)
    }

    /** [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006), decided by Thomas on 19 December 2026 */
    @Test
    fun `an edited item line with the gig date and both times leaves out nothing`() {
        // Arrange
        val form = EMPTY_FORM.afterStartPicked(START).afterEndPicked(END)

        // Act
        val edited = form.afterItemLineEdited("DJ-Set am 20.09.2026 von 23:00 Uhr bis 01:00 Uhr")

        // Assert
        assertEquals(emptyList<String>(), edited.gigDataMissingInItemLine)
    }

    /** [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006) */
    @Test
    fun `an item line from the template never leaves out the gig data`() {
        // Act
        val form = EMPTY_FORM.afterStartPicked(START)

        // Assert
        assertEquals(emptyList<String>(), form.gigDataMissingInItemLine)
    }

    /** [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006) */
    @Test
    fun `rebuilding the item line follows the template again`() {
        // Arrange
        val form = EMPTY_FORM.afterItemLineEdited("DJ-Set in zwei Teilen").afterStartPicked(START)

        // Act
        val rebuilt = form.afterItemLineRebuilt()

        // Assert
        assertEquals("DJ-Tätigkeit am 20.09.2026, von 23:00 Uhr bis …, „…“, …, …", rebuilt.itemLine)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `picking a venue with an hourly rate pre-fills the rate`() {
        // Act
        val form = EMPTY_FORM.afterVenuePicked(HALLE_NORD)

        // Assert
        assertEquals(FeeInput(kind = FeeKind.HOURLY, rateText = "50,00", prefilledRateCents = 5_000), form.fee)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `the calculated fee is the rate times the gig's length to the minute`() {
        // Arrange
        val form = EMPTY_FORM.afterVenuePicked(HALLE_NORD).afterStartPicked(LocalTime.of(23, 0)).afterEndPicked(LocalTime.of(5, 30))

        // Act
        val cents = form.calculatedFeeCents

        // Assert
        assertEquals(32_500L, cents)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `the venue's own rate offers no box to keep it`() {
        // Act
        val form = EMPTY_FORM.afterVenuePicked(HALLE_NORD)

        // Assert
        assertFalse(form.offersKeepingRate)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a changed rate offers the box to keep it`() {
        // Act
        val form = EMPTY_FORM.afterVenuePicked(HALLE_NORD).afterFeeTyped("60")

        // Assert
        assertTrue(form.offersKeepingRate)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a rate for a venue that keeps none offers the box to keep it`() {
        // Act
        val form = EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE).afterFeeKindChosen(FeeKind.HOURLY).afterFeeTyped("40")

        // Assert
        assertTrue(form.offersKeepingRate)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a flat fee offers no box to keep a rate`() {
        // Act
        val form = EMPTY_FORM.afterVenuePicked(HALLE_NORD).afterFeeTyped("60").afterFeeKindChosen(FeeKind.FLAT)

        // Assert
        assertFalse(form.offersKeepingRate)
    }

    /** [REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038) */
    @Test
    fun `the form proposes the next free number`() {
        // Act
        val number = EMPTY_FORM.number(ISSUED_NUMBERS)

        // Assert
        assertEquals("2026-006", number)
    }

    /** [REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038), [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `the proposal follows the invoice date into the next year`() {
        // Act
        val number = EMPTY_FORM.afterInvoiceDatePicked(TODAY.withYear(2027)).number(ISSUED_NUMBERS)

        // Assert
        assertEquals("2027-001", number)
    }

    /** [REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038) */
    @Test
    fun `a typed number stays when the invoice date changes`() {
        // Act
        val number = EMPTY_FORM.afterNumberTyped("2026-010").afterInvoiceDatePicked(TODAY.withYear(2027)).number(ISSUED_NUMBERS)

        // Assert
        assertEquals("2026-010", number)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `picking a venue fills in the empty fields from its last invoice`() {
        // Act
        val form = EMPTY_FORM.afterVenuePicked(CLUB_WITH_LAST_INVOICE)

        // Assert
        assertEquals("Example Night", form.eventName)
        assertEquals(LocalTime.of(23, 0), form.start)
        assertEquals(LocalTime.of(4, 0), form.end)
        assertEquals("250,00", form.fee.shownText)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `picking a venue leaves what the performer entered`() {
        // Arrange
        val entered = EMPTY_FORM.afterEventNameTyped("Winter Night").afterStartPicked(LocalTime.of(20, 0)).afterEndPicked(LocalTime.of(22, 0))

        // Act
        val form = entered.afterVenuePicked(CLUB_WITH_LAST_INVOICE)

        // Assert
        assertEquals("Winter Night", form.eventName)
        assertEquals(LocalTime.of(20, 0), form.start)
        assertEquals(LocalTime.of(22, 0), form.end)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `values that were only pre-filled go when another venue without an invoice is picked`() {
        // Arrange
        val prefilled = EMPTY_FORM.afterVenuePicked(CLUB_WITH_LAST_INVOICE)

        // Act
        val form = prefilled.afterVenuePicked(BAR_EXAMPLE)

        // Assert
        assertEquals(EMPTY_FORM.afterVenuePicked(BAR_EXAMPLE), form)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `values that were only pre-filled go when the venue becomes a new one`() {
        // Arrange
        val prefilled = EMPTY_FORM.afterVenuePicked(CLUB_WITH_LAST_INVOICE)

        // Act
        val form = prefilled.afterVenueTyped("Club Exampl", KNOWN_VENUES)

        // Assert
        assertEquals(EMPTY_FORM.afterVenueTyped("Club Exampl", KNOWN_VENUES), form)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `picking the same venue again does not question the fee typed for it`() {
        // Arrange
        val form = EMPTY_FORM.afterVenuePicked(CLUB_WITH_LAST_INVOICE).afterFeeTyped("300")

        // Act
        val pickedAgain = form.afterVenuePicked(CLUB_WITH_LAST_INVOICE)

        // Assert
        assertEquals("300", pickedAgain.fee.shownText)
        assertNull(pickedAgain.fee.differingProposal)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a rate ticked to be kept for one venue is not kept for another`() {
        // Arrange
        val ticked = EMPTY_FORM.afterVenuePicked(HALLE_NORD).afterFeeTyped("60").afterKeepingRateChosen(true)

        // Act
        val form = ticked.afterVenuePicked(CLUB_EXAMPLE)

        // Assert
        assertEquals("60", form.fee.shownText)
        assertFalse(form.fee.isKeepingRate)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `the email goes to a known venue's client`() {
        // Arrange
        val client = EXAMPLE_EVENTS.copy(email = "buchhaltung@example.com")

        // Act
        val form = EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE.copy(client = client))

        // Assert
        assertEquals("buchhaltung@example.com", form.recipient)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `the email goes to a new client's address without its spaces`() {
        // Act
        val form = COMPLETE_FORM_WITH_NEW_CLIENT.afterClientEmailTyped(" kasse@example.org ")

        // Assert
        assertEquals("kasse@example.org", form.recipient)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `an address entered for the invoice replaces the client's`() {
        // Act
        val form = COMPLETE_FORM.afterVenuePicked(CLUB_WITH_EMAIL).afterRecipientEntered(" kasse@example.org ")

        // Assert
        assertEquals("kasse@example.org", form.recipient)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `an address entered for the invoice is not kept for the client at first`() {
        // Act
        val form = COMPLETE_FORM.afterVenuePicked(CLUB_WITH_EMAIL).afterRecipientEntered("kasse@example.org")

        // Assert
        assertEquals(OwnRecipient("kasse@example.org", isKeptForClient = false), form.ownRecipient)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `an emptied address leaves the email without a recipient`() {
        // Act
        val form = COMPLETE_FORM.afterVenuePicked(CLUB_WITH_EMAIL).afterRecipientEntered("")

        // Assert
        assertEquals("", form.recipient)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `entering the client's own address again is no change`() {
        // Act
        val form = FORM_WITH_OWN_RECIPIENT.afterRecipientEntered("buchhaltung@example.com")

        // Assert
        assertNull(form.ownRecipient)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `correcting the address leaves the tick as it is`() {
        // Arrange
        val ticked = FORM_WITH_OWN_RECIPIENT.afterKeepingRecipientChosen(true)

        // Act
        val form = ticked.afterRecipientEntered("buero@example.org")

        // Assert
        assertEquals(OwnRecipient("buero@example.org", isKeptForClient = true), form.ownRecipient)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `the address entered for the invoice stays for another venue of the same client`() {
        // Act
        val form = FORM_WITH_OWN_RECIPIENT.afterVenuePicked(BAR_WITH_EMAIL)

        // Assert
        assertEquals("kasse@example.org", form.recipient)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `the address entered for the invoice goes when a venue of another client is picked`() {
        // Act
        val form = FORM_WITH_OWN_RECIPIENT.afterVenuePicked(HALLE_NORD)

        // Assert
        assertNull(form.ownRecipient)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `a new venue of a known client takes an address for the invoice`() {
        // Arrange
        val newVenue = EMPTY_FORM.afterVenueTyped("Keller Example", KNOWN_VENUES).afterClientPicked(EXAMPLE_EVENTS_WITH_EMAIL)

        // Act
        val form = newVenue.afterRecipientEntered("kasse@example.org")

        // Assert
        assertEquals("kasse@example.org", form.recipient)
    }
}
