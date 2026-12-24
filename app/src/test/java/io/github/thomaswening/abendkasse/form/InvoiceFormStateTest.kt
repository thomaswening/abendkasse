package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.database.FormPart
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
        val suggestions = EMPTY_FORM.venueSuggestions(REMEMBERED)

        // Assert
        assertEquals(listOf(BAR_EXAMPLE, CLUB_EXAMPLE, HALLE_NORD), suggestions)
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `typing narrows the venues to those whose name or city matches`() {
        // Arrange
        val form = EMPTY_FORM.afterVenueTyped("hamb", REMEMBERED)

        // Act
        val suggestions = form.venueSuggestions(REMEMBERED)

        // Assert
        assertEquals(listOf(CLUB_EXAMPLE, HALLE_NORD), suggestions)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `typing a known venue's full name picks it`() {
        // Act
        val form = EMPTY_FORM.afterVenueTyped("club example ", REMEMBERED)

        // Assert
        assertEquals(VenueChoice.Known(CLUB_EXAMPLE), form.venue)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `typing an unknown name makes a new venue`() {
        // Act
        val form = EMPTY_FORM.afterVenueTyped("Keller Example", REMEMBERED)

        // Assert
        assertEquals(VenueChoice.New(name = "Keller Example"), form.venue)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `changing a picked venue's name makes a new venue without the client`() {
        // Arrange
        val form = EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED)

        // Act
        val changed = form.afterVenueTyped("Club Example 2", REMEMBERED)

        // Assert
        assertEquals(VenueChoice.New(name = "Club Example 2"), changed.venue)
        assertEquals(ClientChoice.New(), changed.client)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `a new venue keeps its city while its name is typed on`() {
        // Arrange
        val form = EMPTY_FORM.afterVenueTyped("Keller", REMEMBERED).afterVenueCityTyped("Bremen", REMEMBERED)

        // Act
        val typedOn = form.afterVenueTyped("Keller Example", REMEMBERED)

        // Assert
        assertEquals(VenueChoice.New(name = "Keller Example", city = "Bremen"), typedOn.venue)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `a new venue can take a known client`() {
        // Arrange
        val form = EMPTY_FORM.afterVenueTyped("Keller Example", REMEMBERED)

        // Act
        val withClient = form.afterClientPicked(NORD_BOOKING, REMEMBERED)

        // Assert
        assertEquals(ClientChoice.Known(NORD_BOOKING), withClient.client)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `a new venue can take a new client with name and address`() {
        // Arrange
        val form = EMPTY_FORM.afterVenueTyped("Keller Example", REMEMBERED).afterClientTyped("Keller Kultur e. V.", REMEMBERED)

        // Act
        val withAddress = form
            .afterClientAddressTyped(ClientAddressField.STREET, "Kellerweg 1")
            .afterClientAddressTyped(ClientAddressField.POSTAL_CODE, "28195")
            .afterClientAddressTyped(ClientAddressField.CITY, "Bremen")

        // Assert
        val expected = ClientChoice.New(name = "Keller Kultur e. V.", street = "Kellerweg 1", postalCode = "28195", city = "Bremen")
        assertEquals(expected, withAddress.client)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `typing narrows the clients of a new venue`() {
        // Arrange
        val form = EMPTY_FORM.afterVenueTyped("Keller Example", REMEMBERED).afterClientTyped("nord", REMEMBERED)

        // Act
        val suggestions = form.clientSuggestions(REMEMBERED)

        // Assert
        assertEquals(listOf(NORD_BOOKING), suggestions)
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014), [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006) */
    @Test
    fun `the item line is built from the template and the gig data`() {
        // Arrange
        val form = EMPTY_FORM
            .afterVenuePicked(CLUB_EXAMPLE, REMEMBERED)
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
    fun `the calculated fee is the rate times the gig's length to the minute`() {
        // Arrange
        val form = EMPTY_FORM.afterVenuePicked(HALLE_NORD, REMEMBERED).afterStartPicked(LocalTime.of(23, 0)).afterEndPicked(LocalTime.of(5, 30))

        // Act
        val cents = form.calculatedFeeCents

        // Assert
        assertEquals(32_500L, cents)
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
        val form = EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED_WITH_EVERY_SWITCH)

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
        val form = entered.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED_WITH_EVERY_SWITCH)

        // Assert
        assertEquals("Winter Night", form.eventName)
        assertEquals(LocalTime.of(20, 0), form.start)
        assertEquals(LocalTime.of(22, 0), form.end)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `values that were only pre-filled go when another venue without an invoice is picked`() {
        // Arrange
        val prefilled = EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED_WITH_EVERY_SWITCH)

        // Act
        val form = prefilled.afterVenuePicked(BAR_EXAMPLE, REMEMBERED)

        // Assert
        assertEquals(EMPTY_FORM.afterVenuePicked(BAR_EXAMPLE, REMEMBERED), form)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `values that were only pre-filled go when the venue becomes a new one`() {
        // Arrange
        val prefilled = EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED_WITH_EVERY_SWITCH)

        // Act
        val form = prefilled.afterVenueTyped("Club Exampl", REMEMBERED)

        // Assert
        assertEquals(EMPTY_FORM.afterVenueTyped("Club Exampl", REMEMBERED_WITH_EVERY_SWITCH), form)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `picking the same venue again does not question the fee typed for it`() {
        // Arrange
        val form = EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED_WITH_EVERY_SWITCH).afterFeeTyped("300")

        // Act
        val pickedAgain = form.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED_WITH_EVERY_SWITCH)

        // Assert
        assertEquals("300", pickedAgain.fee.shownText)
        assertNull(pickedAgain.fee.differingSuggestion)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `the email goes to the client filled in for a stored venue`() {
        // Act
        val form = EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED_WITH_EMAIL)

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
    fun `the email for a new venue goes to the known client picked for it`() {
        // Act
        val form = EMPTY_FORM.afterVenueTyped("Keller Example", REMEMBERED).afterClientPicked(EXAMPLE_EVENTS_WITH_EMAIL, REMEMBERED)

        // Assert
        assertEquals("buchhaltung@example.com", form.recipient)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `picking a venue fills in the client of its last invoice`() {
        // Act
        val form = EMPTY_FORM.afterVenuePicked(HALLE_NORD, REMEMBERED)

        // Assert
        assertEquals(ClientChoice.Known(NORD_BOOKING), form.client)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a venue without an invoice leaves the client empty`() {
        // Act
        val form = EMPTY_FORM.afterVenuePicked(BAR_EXAMPLE, REMEMBERED)

        // Assert
        assertEquals(ClientChoice.New(), form.client)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `the client filled in follows the next venue`() {
        // Arrange
        val form = EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED)

        // Act
        val moved = form.afterVenuePicked(HALLE_NORD, REMEMBERED)

        // Assert
        assertEquals(ClientChoice.Known(NORD_BOOKING), moved.client)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a client the performer picked stays when the venue changes`() {
        // Arrange
        val form = EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED).afterClientPicked(NORD_BOOKING, REMEMBERED)

        // Act
        val moved = form.afterVenuePicked(BAR_EXAMPLE, REMEMBERED)

        // Assert
        assertEquals(ClientChoice.Known(NORD_BOOKING), moved.client)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `a stored venue can take a new client`() {
        // Arrange
        val form = EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED)

        // Act
        val changed = form.afterClientTyped("Keller Kultur e. V.", REMEMBERED)

        // Assert
        assertEquals(VenueChoice.Known(CLUB_EXAMPLE), changed.venue)
        assertEquals(ClientChoice.New(name = "Keller Kultur e. V."), changed.client)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `typing a stored client's full name picks it`() {
        // Act
        val form = EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED).afterClientTyped("nord booking ug ", REMEMBERED)

        // Assert
        assertEquals(ClientChoice.Known(NORD_BOOKING), form.client)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015), [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `changing the client changes the suggested fee and its kind`() {
        // Arrange
        val form = EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED)

        // Act
        val changed = form.afterClientPicked(NORD_BOOKING, REMEMBERED)

        // Assert
        assertEquals(FeeKind.HOURLY, changed.fee.kind)
        assertEquals("50,00", changed.fee.shownText)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a new client has no suggested fee`() {
        // Arrange
        val form = EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED)

        // Act
        val changed = form.afterClientTyped("Keller Kultur e. V.", REMEMBERED)

        // Assert
        assertEquals(FeeInput(), changed.fee)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a fee the performer typed stays when the client changes`() {
        // Arrange
        val form = EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED).afterFeeTyped("300")

        // Act
        val changed = form.afterClientPicked(NORD_BOOKING, REMEMBERED)

        // Assert
        assertEquals(FeeKind.FLAT, changed.fee.kind)
        assertEquals("300", changed.fee.shownText)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `the email follows the chosen client`() {
        // Arrange
        val form = EMPTY_FORM.afterVenuePicked(HALLE_NORD, REMEMBERED_WITH_EMAIL)

        // Act
        val changed = form.afterClientPicked(EXAMPLE_EVENTS_WITH_EMAIL, REMEMBERED_WITH_EMAIL)

        // Assert
        assertEquals("buchhaltung@example.com", changed.recipient)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `the client list starts with the clients already invoiced for the venue`() {
        // Arrange
        val form = EMPTY_FORM.afterVenuePicked(HALLE_NORD, REMEMBERED)

        // Act
        val suggestions = form.clientSuggestions(REMEMBERED)

        // Assert
        assertEquals(listOf(NORD_BOOKING, EXAMPLE_EVENTS), suggestions)
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `typing a name several venues have picks none of them`() {
        // Act
        val form = EMPTY_FORM.afterVenueTyped("stadthalle ", REMEMBERED_WITH_TWO_STADTHALLEN)

        // Assert
        assertEquals(VenueChoice.New(name = "stadthalle ", clash = VenueClash.SEVERAL_HAVE_THE_NAME), form.venue)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `a new venue of a stored name starts without a city, at the screen for its details`() {
        // Arrange
        val form = EMPTY_FORM.afterVenueTyped("Stadthalle", REMEMBERED_WITH_ONE_STADTHALLE)

        // Act
        val started = form.afterNamesakeStarted(REMEMBERED_WITH_ONE_STADTHALLE)

        // Assert
        assertEquals(VenueChoice.New(name = "Stadthalle"), started.venue)
        assertEquals(FormPart.NEW_VENUE, started.part)
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `only the name of a stored venue offers another one of that name`() {
        // Act
        val names = listOf("Stadthalle", "Stadt", "")
        val offered = names.filter { name ->
            EMPTY_FORM.afterVenueTyped(name, REMEMBERED_WITH_ONE_STADTHALLE).isVenueNameStored(REMEMBERED_WITH_ONE_STADTHALLE)
        }

        // Assert
        assertEquals(listOf("Stadthalle"), offered)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `a new venue with the name and city of a stored one says so`() {
        // Arrange
        val form = EMPTY_FORM.afterVenueTyped("Stadthalle", REMEMBERED_WITH_ONE_STADTHALLE).afterNamesakeStarted(REMEMBERED_WITH_ONE_STADTHALLE)

        // Act
        val typed = form.afterVenueCityTyped(" kiel", REMEMBERED_WITH_ONE_STADTHALLE)

        // Assert
        assertEquals(VenueClash.NAME_AND_CITY_STORED, (typed.venue as VenueChoice.New).clash)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `the district tells a new venue from the stored one`() {
        // Arrange
        val form = EMPTY_FORM.afterVenueTyped("Stadthalle", REMEMBERED_WITH_ONE_STADTHALLE)
            .afterNamesakeStarted(REMEMBERED_WITH_ONE_STADTHALLE)
            .afterVenueCityTyped("Kiel", REMEMBERED_WITH_ONE_STADTHALLE)

        // Act
        val typed = form.afterVenueCityTyped("Kiel-Süd", REMEMBERED_WITH_ONE_STADTHALLE)

        // Assert
        assertEquals(VenueChoice.New(name = "Stadthalle", city = "Kiel-Süd"), typed.venue)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `a client changed in its editor shows its new details and leaves the fee`() {
        // Arrange
        val form = COMPLETE_FORM.afterFeeTyped("300")

        // Act
        val changed = form.afterClientEdited(EXAMPLE_EVENTS_WITH_EMAIL)

        // Assert
        assertEquals(form.copy(client = ClientChoice.Known(EXAMPLE_EVENTS_WITH_EMAIL)), changed)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `another client changed in its editor leaves the form as it was`() {
        // Act
        val form = COMPLETE_FORM.afterClientEdited(NORD_BOOKING)

        // Assert
        assertEquals(COMPLETE_FORM, form)
    }
}
