package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.database.ClientOfVenue
import io.github.thomaswening.abendkasse.database.KeptClientEmail
import io.github.thomaswening.abendkasse.database.VenueOfInvoice
import io.github.thomaswening.abendkasse.invoice.Client
import io.github.thomaswening.abendkasse.invoice.Fee
import io.github.thomaswening.abendkasse.invoice.INVENTED_PERFORMER
import io.github.thomaswening.abendkasse.invoice.PostalAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests of the invoice the form builds when the performer taps "Rechnung erstellen". */
class InvoiceBuildingTest {

    /** [REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038) */
    @Test
    fun `without a typed number the invoice gets the proposed one`() {
        // Act
        val built = COMPLETE_FORM.toInvoiceToIssue(INVENTED_PERFORMER, ISSUED_NUMBERS)

        // Assert
        assertEquals("2026-006", built.invoice.number)
    }

    /** [REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038) */
    @Test
    fun `a typed number with spaces around it is used without them`() {
        // Arrange
        val form = COMPLETE_FORM.afterNumberTyped(" 2026-010 ")

        // Act
        val built = form.toInvoiceToIssue(INVENTED_PERFORMER, ISSUED_NUMBERS)

        // Assert
        assertEquals("2026-010", built.invoice.number)
    }

    @Test
    fun `the event name loses its leading and trailing spaces`() {
        // Arrange
        val form = COMPLETE_FORM.afterEventNameTyped("  Example Night  ")

        // Act
        val built = form.toInvoiceToIssue(INVENTED_PERFORMER, ISSUED_NUMBERS)

        // Assert
        assertEquals("Example Night", built.gig.eventName)
    }

    @Test
    fun `a new venue and its new client lose their leading and trailing spaces`() {
        // Arrange
        val form = COMPLETE_FORM
            .afterVenueTyped(" Keller Example ", KNOWN_VENUES)
            .afterVenueCityTyped("Bremen ")
            .afterClientTyped(" Keller Kultur e. V.", KNOWN_CLIENTS)
            .afterClientAddressTyped(ClientAddressField.STREET, " Kellerweg 1 ")
            .afterClientAddressTyped(ClientAddressField.POSTAL_CODE, "28195 ")
            .afterClientAddressTyped(ClientAddressField.CITY, " Bremen")

        // Act
        val built = form.toInvoiceToIssue(INVENTED_PERFORMER, ISSUED_NUMBERS)

        // Assert
        val client = Client("Keller Kultur e. V.", PostalAddress("Kellerweg 1", "28195", "Bremen"))
        assertEquals(VenueOfInvoice.New("Keller Example", "Bremen", ClientOfVenue.New(client)), built.venue)
    }

    @Test
    fun `the invoice goes to the client of the new venue`() {
        // Act
        val built = COMPLETE_FORM_WITH_NEW_CLIENT.toInvoiceToIssue(INVENTED_PERFORMER, ISSUED_NUMBERS)

        // Assert
        assertEquals("Keller Kultur e. V.", built.invoice.client.name)
    }

    @Test
    fun `the invoice goes to the client of the known venue`() {
        // Act
        val built = COMPLETE_FORM.toInvoiceToIssue(INVENTED_PERFORMER, ISSUED_NUMBERS)

        // Assert
        assertEquals(EXAMPLE_EVENTS.client, built.invoice.client)
    }

    /** [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006) */
    @Test
    fun `an item line worded by the performer loses its leading and trailing spaces`() {
        // Arrange
        val form = COMPLETE_FORM.afterItemLineEdited("  DJ-Set am 19.09.2026, 23:00 bis 01:00 Uhr ")

        // Act
        val built = form.toInvoiceToIssue(INVENTED_PERFORMER, ISSUED_NUMBERS)

        // Assert
        assertEquals("DJ-Set am 19.09.2026, 23:00 bis 01:00 Uhr", built.invoice.itemDescription)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `an hourly rate is charged for the length of the gig`() {
        // Arrange
        val form = COMPLETE_FORM.afterFeeKindChosen(FeeKind.HOURLY).afterFeeTyped("60")

        // Act
        val built = form.toInvoiceToIssue(INVENTED_PERFORMER, ISSUED_NUMBERS)

        // Assert
        assertEquals(Fee.Hourly(6_000), built.fee)
        assertEquals(12_000, built.invoice.amounts.netCents)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a rate the performer ticked to keep goes with the known venue`() {
        // Arrange
        val form = COMPLETE_FORM.afterFeeKindChosen(FeeKind.HOURLY).afterFeeTyped("60").afterKeepingRateChosen(true)

        // Act
        val built = form.toInvoiceToIssue(INVENTED_PERFORMER, ISSUED_NUMBERS)

        // Assert
        assertEquals(VenueOfInvoice.Known(CLUB_EXAMPLE.id, keptRateCents = 6_000), built.venue)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a rate the performer did not tick to keep stays with this invoice`() {
        // Arrange
        val form = COMPLETE_FORM.afterFeeKindChosen(FeeKind.HOURLY).afterFeeTyped("60")

        // Act
        val built = form.toInvoiceToIssue(INVENTED_PERFORMER, ISSUED_NUMBERS)

        // Assert
        assertNull(built.venue.keptRateCents)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a ticked box is ignored once the fee is flat again`() {
        // Arrange
        val form = COMPLETE_FORM
            .afterFeeKindChosen(FeeKind.HOURLY)
            .afterFeeTyped("60")
            .afterKeepingRateChosen(true)
            .afterFeeKindChosen(FeeKind.FLAT)

        // Act
        val built = form.toInvoiceToIssue(INVENTED_PERFORMER, ISSUED_NUMBERS)

        // Assert
        assertNull(built.venue.keptRateCents)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a rate kept for a new venue goes with the new venue`() {
        // Arrange
        val form = COMPLETE_FORM_WITH_NEW_CLIENT.afterFeeKindChosen(FeeKind.HOURLY).afterFeeTyped("55").afterKeepingRateChosen(true)

        // Act
        val built = form.toInvoiceToIssue(INVENTED_PERFORMER, ISSUED_NUMBERS)

        // Assert
        assertEquals(5_500L, built.venue.keptRateCents)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `a new client's email address is stored without its spaces`() {
        // Arrange
        val form = COMPLETE_FORM_WITH_NEW_CLIENT.afterClientEmailTyped(" kasse@example.org ")

        // Act
        val built = form.toInvoiceToIssue(INVENTED_PERFORMER, ISSUED_NUMBERS)

        // Assert
        val client = (built.venue as VenueOfInvoice.New).client as ClientOfVenue.New
        assertEquals("kasse@example.org", client.email)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `an address entered for the invoice alone is not kept for the client`() {
        // Act
        val built = FORM_WITH_OWN_RECIPIENT.toInvoiceToIssue(INVENTED_PERFORMER, ISSUED_NUMBERS)

        // Assert
        assertNull(built.keptClientEmail)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `a ticked address is kept for the client`() {
        // Arrange
        val form = FORM_WITH_OWN_RECIPIENT.afterKeepingRecipientChosen(true)

        // Act
        val built = form.toInvoiceToIssue(INVENTED_PERFORMER, ISSUED_NUMBERS)

        // Assert
        assertEquals(KeptClientEmail(EXAMPLE_EVENTS.id, "kasse@example.org"), built.keptClientEmail)
    }
}
