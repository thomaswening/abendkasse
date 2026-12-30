package io.github.thomaswening.abendkasse.database

import io.github.thomaswening.abendkasse.invoice.Fee
import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import io.github.thomaswening.abendkasse.invoice.PAST_MIDNIGHT_GIG
import io.github.thomaswening.abendkasse.invoice.PAST_MIDNIGHT_GIG_INVOICE
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Tests of [Drafts] ([REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051), [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052)), on a database in memory. */
@RunWith(RobolectricTestRunner::class)
class DraftsTest {

    private val database = emptyDatabase()
    private var clockSeconds = 0L
    private val drafts = Drafts(database, now = { Instant.ofEpochSecond(clockSeconds++) })

    @After
    fun closeDatabase() = database.close()

    /** [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052) */
    @Test
    fun `the draft edited last comes first`() = runTest {
        // Arrange
        val winterNight = drafts.keep(null, draftOf("Winter Night"))
        drafts.keep(null, draftOf("Summer Night"))

        // Act
        drafts.keep(winterNight, draftOf("Winter Night 2"))

        // Assert
        assertEquals(listOf("Winter Night 2", "Summer Night"), eventNames())
    }

    /** [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052), [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `a draft for a known venue is listed under its present name`() = runTest {
        // Arrange
        val venueId = storeVenue("Club Beispiel")
        drafts.keep(null, draftOf("Winter Night").copy(venueId = venueId, venueName = "Club Example"))

        // Act
        val listed = drafts.listed.first()

        // Assert
        assertEquals(listOf("Club Beispiel"), listed.map { draft -> draft.venueName })
    }

    /** [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052) */
    @Test
    fun `a deleted draft is gone`() = runTest {
        // Arrange
        val id = drafts.keep(null, draftOf("Winter Night"))

        // Act
        drafts.delete(id)

        // Assert
        assertNull(drafts.content(id))
    }

    /** [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052) */
    @Test
    fun `a deleted draft brought back is unchanged and at its former place`() = runTest {
        // Arrange
        val winterNight = drafts.keep(null, draftOf("Winter Night"))
        drafts.keep(null, draftOf("Summer Night"))
        val deleted = checkNotNull(drafts.delete(winterNight))

        // Act
        drafts.restore(deleted)

        // Assert
        assertEquals(draftOf("Winter Night"), drafts.content(winterNight))
        assertEquals(listOf("Summer Night", "Winter Night"), eventNames())
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `a draft keeps the last details of a deleted venue`() = runTest {
        // Arrange
        val venueId = storeVenue("Club Example")
        val content = draftOf("Winter Night").copy(venueId = venueId, venueName = "Club Example", venueCity = "Hamburg")
        val id = drafts.keep(null, content)

        // Act
        database.venues().delete(checkNotNull(database.venues().venue(venueId)))

        // Assert
        assertEquals(content.copy(venueId = null), drafts.content(id))
    }

    /** [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051) */
    @Test
    fun `issuing the invoice of a draft deletes that draft only`() = runTest {
        // Arrange
        val winterNight = drafts.keep(null, draftOf("Winter Night"))
        drafts.keep(null, draftOf("Summer Night"))

        // Act
        InvoiceArchive(database).issue(invoiceFrom(winterNight))

        // Assert
        assertEquals(listOf("Summer Night"), eventNames())
    }

    /** [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051) */
    @Test
    fun `an invoice refused for its number leaves its draft`() = runTest {
        // Arrange
        val winterNight = drafts.keep(null, draftOf("Winter Night"))
        InvoiceArchive(database).issue(invoiceFrom(draftId = null))

        // Act
        InvoiceArchive(database).issue(invoiceFrom(winterNight))

        // Assert
        assertEquals(listOf("Winter Night"), eventNames())
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `a draft uses up no invoice number`() = runTest {
        // Arrange
        val proposed = InvoiceArchive(database).nextNumber(PAST_MIDNIGHT_GIG_INVOICE.invoiceDate)

        // Act
        drafts.keep(null, draftOf("Winter Night"))

        // Assert
        assertEquals(proposed, InvoiceArchive(database).nextNumber(PAST_MIDNIGHT_GIG_INVOICE.invoiceDate))
    }

    private suspend fun eventNames(): List<String> = drafts.listed.first().map { draft -> draft.eventName }

    /** Stores a venue called [name] and returns its id. */
    private suspend fun storeVenue(name: String): Long = database.venues().insert(VenueRow(name = name, city = "Hamburg"))

    /** The invoice of the gig past midnight for a new venue, written in the draft [draftId]. */
    private fun invoiceFrom(draftId: Long?) = InvoiceToIssue(
        invoice = PAST_MIDNIGHT_GIG_INVOICE,
        gig = PAST_MIDNIGHT_GIG,
        fee = Fee.Flat(cents = 25_000),
        venue = VenueOfInvoice.New("Club Example", "Hamburg"),
        client = ClientOfInvoice.New(PAST_MIDNIGHT_GIG_INVOICE.client),
        draftId = draftId,
    )

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `the draft that corrects an invoice is found by the invoice's number`() = runTest {
        // Arrange
        drafts.keep(null, draftOf("Summer Night"))
        val id = drafts.keep(null, draftOf("Winter Night").copy(correction = CORRECTION_OF_002))

        // Act
        val found = drafts.correctionOf(InvoiceNumber(2026, 2))

        // Assert
        assertEquals(id, found?.id)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `another invoice has no correction draft`() = runTest {
        // Arrange
        drafts.keep(null, draftOf("Winter Night").copy(correction = CORRECTION_OF_002))

        // Act
        val found = drafts.correctionOf(InvoiceNumber(2026, 3))

        // Assert
        assertNull(found)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `the list says which invoice a draft corrects`() = runTest {
        // Arrange
        drafts.keep(null, draftOf("Winter Night").copy(correction = CORRECTION_OF_002))
        drafts.keep(null, draftOf("Summer Night"))

        // Act
        val listed = drafts.listed.first()

        // Assert
        assertEquals(listOf(null, IssuedNumberRow(2026, 2)), listed.map { draft -> draft.corrected })
    }
}

private val CORRECTION_OF_002 = CorrectionColumns(year = 2026, sequence = 2, keepsNumber = true, isAlreadySent = true)
