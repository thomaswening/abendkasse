package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.database.STORED_FLAT_INVOICE
import io.github.thomaswening.abendkasse.database.STORED_HOURLY_INVOICE
import io.github.thomaswening.abendkasse.database.StoredInvoice
import io.github.thomaswening.abendkasse.database.forVenue
import io.github.thomaswening.abendkasse.database.toClient
import io.github.thomaswening.abendkasse.invoice.CORRECTED_GIG_INVOICE
import io.github.thomaswening.abendkasse.invoice.INVENTED_PERFORMER
import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import io.github.thomaswening.abendkasse.invoice.InvoiceReference
import io.github.thomaswening.abendkasse.invoice.ItemLineTemplate
import io.github.thomaswening.abendkasse.invoice.Performer
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The day the invented invoice is corrected on, two weeks after its date. */
private val CORRECTION_DAY: LocalDate = LocalDate.of(2026, 10, 5)

/** The invoice 2026-002 of 21 September 2026 over 250,00 EUR, for a stored venue and a stored client. */
private val TO_CORRECT = STORED_FLAT_INVOICE.forVenue(CLUB_EXAMPLE.id).toClient(EXAMPLE_EVENTS.id)

private val REFERENCE_TO_CORRECTED = InvoiceReference(InvoiceNumber(2026, 2), LocalDate.of(2026, 9, 21))

/** Tests of the form that corrects an invoice ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)). */
class CorrectionTest {

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `an untouched correction builds the same invoice again, dated the day of the correction`() {
        // Act
        val built = opened().toInvoiceToIssue(INVENTED_PERFORMER, ISSUED_NUMBERS)

        // Assert
        val expected = TO_CORRECT.invoice.copy(invoiceDate = CORRECTION_DAY, replaces = REFERENCE_TO_CORRECTED)
        assertEquals(expected, built.invoice)
        assertEquals(TO_CORRECT.gig, built.gig)
        assertEquals(TO_CORRECT.fee, built.fee)
        assertEquals(InvoiceNumber(2026, 2), built.corrected)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a correction of an hourly invoice keeps its rate and its amount`() {
        // Act
        val built = opened(STORED_HOURLY_INVOICE).toInvoiceToIssue(INVENTED_PERFORMER, ISSUED_NUMBERS)

        // Assert
        assertEquals(STORED_HOURLY_INVOICE.fee, built.fee)
        assertEquals(STORED_HOURLY_INVOICE.invoice.amounts, built.invoice.amounts)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a correction takes the client's address as stored now`() {
        // Arrange
        val movedClient = EXAMPLE_EVENTS.copy(client = CORRECTED_GIG_INVOICE.client)
        val remembered = REMEMBERED.copy(clients = listOf(movedClient, NORD_BOOKING))

        // Act
        val built = opened(remembered = remembered).toInvoiceToIssue(INVENTED_PERFORMER, ISSUED_NUMBERS)

        // Assert
        assertEquals(CORRECTED_GIG_INVOICE.client, built.invoice.client)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a client deleted since keeps the details of the invoice`() {
        // Act
        val built = opened(remembered = Remembered()).toInvoiceToIssue(INVENTED_PERFORMER, ISSUED_NUMBERS)

        // Assert
        assertEquals(TO_CORRECT.invoice.client, built.invoice.client)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `an untouched correction has no entries`() {
        // Act
        val form = opened()

        // Assert
        assertFalse(form.hasEntries)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `an untouched correction whose client moved since has no entries`() {
        // Arrange
        val movedClient = EXAMPLE_EVENTS.copy(client = CORRECTED_GIG_INVOICE.client)

        // Act
        val form = opened(remembered = REMEMBERED.copy(clients = listOf(movedClient, NORD_BOOKING)))

        // Assert
        assertFalse(form.hasEntries)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `an untouched correction of an invoice whose venue and client are not linked has no entries`() {
        // Act
        val form = opened(STORED_FLAT_INVOICE)

        // Assert
        assertFalse(form.hasEntries)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a changed fee is an entry`() {
        // Act
        val form = opened().afterFeeTyped("230")

        // Assert
        assertTrue(form.hasEntries)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `the choice of the next number is an entry`() {
        // Act
        val form = opened().afterNumberKept(false)

        // Assert
        assertTrue(form.hasEntries)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `the next number is the next free one and says what it replaces`() {
        // Act
        val built = opened().afterNumberKept(false).toInvoiceToIssue(INVENTED_PERFORMER, ISSUED_NUMBERS)

        // Assert
        assertEquals("2026-006", built.invoice.number)
        assertEquals(REFERENCE_TO_CORRECTED, built.invoice.replaces)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `an invoice never sent says nothing about the one it replaces`() {
        // Act
        val built = opened().afterAlreadySent(false).toInvoiceToIssue(INVENTED_PERFORMER, ISSUED_NUMBERS)

        // Assert
        assertNull(built.invoice.replaces)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `the next number says what it replaces even if the first version was never sent`() {
        // Act
        val built = opened().afterAlreadySent(false).afterNumberKept(false).toInvoiceToIssue(INVENTED_PERFORMER, ISSUED_NUMBERS)

        // Assert
        assertEquals(REFERENCE_TO_CORRECTED, built.invoice.replaces)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a correction never sent keeps the note about the invoice before it`() {
        // Arrange
        val correctedBefore = TO_CORRECT.copy(invoice = CORRECTED_GIG_INVOICE)

        // Act
        val built = opened(correctedBefore).afterAlreadySent(false).toInvoiceToIssue(INVENTED_PERFORMER, ISSUED_NUMBERS)

        // Assert
        assertEquals(CORRECTED_GIG_INVOICE.replaces, built.invoice.replaces)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a kept number passes the checks in the new year`() {
        // Arrange
        val form = opened().afterInvoiceDatePicked(LocalDate.of(2027, 1, 5))

        // Act
        val problems = form.problems(ISSUED_NUMBERS, LocalDate.of(2027, 1, 5))

        // Assert
        assertNull(problems[FormField.NUMBER])
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `an item line written by hand stays as it is when the gig changes`() {
        // Arrange
        val byHand = TO_CORRECT.copy(invoice = TO_CORRECT.invoice.copy(itemDescription = "DJ-Set in zwei Teilen"))

        // Act
        val built = opened(byHand).afterEventNameTyped("Winter Night").toInvoiceToIssue(INVENTED_PERFORMER, ISSUED_NUMBERS)

        // Assert
        assertEquals("DJ-Set in zwei Teilen", built.invoice.itemDescription)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `an item line from the template follows the gig`() {
        // Act
        val built = opened().afterEventNameTyped("Winter Night").toInvoiceToIssue(INVENTED_PERFORMER, ISSUED_NUMBERS)

        // Assert
        assertTrue(built.invoice.itemDescription.contains("„Winter Night“"))
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a correction comes back from its draft as it was left`() {
        // Arrange
        val left = opened().afterFeeTyped("230").afterAlreadySent(false)

        // Act
        val reopened = left.toDraftContent().toForm(ItemLineTemplate.DEFAULT, REMEMBERED, CORRECTION_DAY, corrected = TO_CORRECT)

        // Assert
        assertEquals(left, reopened)
    }

    /** The form that corrects [invoice], opened on [CORRECTION_DAY]. */
    private fun opened(invoice: StoredInvoice = TO_CORRECT, remembered: Remembered = REMEMBERED): InvoiceFormState =
        invoice.toCorrectionForm(ItemLineTemplate.DEFAULT, remembered, CORRECTION_DAY)

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a correction that only gets its new date and note changes nothing`() {
        assertTrue(changesNothing(opened()))
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `another number is no change`() {
        assertTrue(changesNothing(opened().afterNumberKept(false)))
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `an hourly invoice corrected without a change changes nothing`() {
        assertTrue(changesNothing(opened(STORED_HOURLY_INVOICE), STORED_HOURLY_INVOICE))
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a date the performer picked is a change`() {
        assertFalse(changesNothing(opened().afterInvoiceDatePicked(CORRECTION_DAY)))
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `the invoice's own date picked again is no change`() {
        assertTrue(changesNothing(opened().afterInvoiceDatePicked(TO_CORRECT.invoice.invoiceDate)))
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `another event name is a change`() {
        assertFalse(changesNothing(opened().afterEventNameTyped("Winter Night")))
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `the client's new address is a change without any entry`() {
        // Arrange
        val movedClient = EXAMPLE_EVENTS.copy(client = CORRECTED_GIG_INVOICE.client)
        val remembered = REMEMBERED.copy(clients = listOf(movedClient, NORD_BOOKING))

        // Act and assert
        assertFalse(changesNothing(opened(remembered = remembered)))
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `the performer's new details are a change without any entry`() {
        // Arrange
        val changedPerformer = INVENTED_PERFORMER.copy(name = "Erika Mustermann")

        // Act and assert
        assertFalse(changesNothing(opened(), performer = changedPerformer))
    }

    private fun changesNothing(
        form: InvoiceFormState,
        stored: StoredInvoice = TO_CORRECT,
        performer: Performer = INVENTED_PERFORMER,
    ): Boolean = form.changesNothing(form.toInvoiceToIssue(performer, ISSUED_NUMBERS), stored)
}
