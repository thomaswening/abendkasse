package io.github.thomaswening.abendkasse.saving

import android.net.Uri
import io.github.thomaswening.abendkasse.database.ClientOfVenue
import io.github.thomaswening.abendkasse.database.InvoiceArchive
import io.github.thomaswening.abendkasse.database.InvoiceToIssue
import io.github.thomaswening.abendkasse.database.IssueResult
import io.github.thomaswening.abendkasse.database.STORED_FLAT_INVOICE
import io.github.thomaswening.abendkasse.database.VenueOfInvoice
import io.github.thomaswening.abendkasse.database.emptyDatabase
import io.github.thomaswening.abendkasse.database.numbered
import io.github.thomaswening.abendkasse.database.ListedInvoice
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The place an invented performer chose in the save dialog. */
private val CHOSEN_PLACE: Uri = Uri.parse("content://invented.documents/Rechnungen/Rechnung_2026-002_Club-Example.pdf")

/** [STORED_FLAT_INVOICE] as the form hands it over, for a new venue the archive does not know yet. */
private val TO_ISSUE = InvoiceToIssue(
    invoice = STORED_FLAT_INVOICE.invoice,
    gig = STORED_FLAT_INVOICE.gig,
    fee = STORED_FLAT_INVOICE.fee,
    venue = VenueOfInvoice.New(
        name = "Club Example",
        city = "Hamburg",
        client = ClientOfVenue.New(STORED_FLAT_INVOICE.invoice.client),
    ),
)

/** Tests of saving a new invoice ([REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019)). */
@RunWith(RobolectricTestRunner::class)
class InvoiceSavingTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val database = emptyDatabase()
    private val archive = InvoiceArchive(database)

    @After
    fun closeDatabase() = database.close()

    /** [REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019) */
    @Test
    fun `a saved invoice is written to the place the performer chose`() = runTest {
        // Arrange
        val documents = FakeDocuments()

        // Act
        saving(documents).save(TO_ISSUE, FAKE_PDF, CHOSEN_PLACE)

        // Assert
        assertArrayEquals(FAKE_PDF, documents.written[CHOSEN_PLACE])
    }

    /** [REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019) */
    @Test
    fun `a saved invoice is kept in abendkasse's own copy`() = runTest {
        // Arrange
        val ownCopies = ownCopies()

        // Act
        saving(ownCopies = ownCopies).save(TO_ISSUE, FAKE_PDF, CHOSEN_PLACE)

        // Assert
        assertArrayEquals(FAKE_PDF, ownCopies.fileOf("2026-002").readBytes())
    }

    /** [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `a saved invoice uses up its number`() = runTest {
        // Act
        saving().save(TO_ISSUE, FAKE_PDF, CHOSEN_PLACE)

        // Assert
        assertEquals("2026-003", archive.issuedNumbers().next(TO_ISSUE.invoice.invoiceDate).toString())
    }

    /** [REQ-021](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-021) */
    @Test
    fun `the first invoice saved is reported as the first`() = runTest {
        // Act
        val result = saving().save(TO_ISSUE, FAKE_PDF, CHOSEN_PLACE)

        // Assert
        assertEquals(SaveResult.Saved("2026-002", isFirstInvoice = true), result)
    }

    /** [REQ-021](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-021) */
    @Test
    fun `a later invoice is not reported as the first`() = runTest {
        // Arrange
        archive.issue(STORED_FLAT_INVOICE.numbered("2026-001"))

        // Act
        val result = saving().save(TO_ISSUE, FAKE_PDF, CHOSEN_PLACE)

        // Assert
        assertEquals(SaveResult.Saved("2026-002", isFirstInvoice = false), result)
    }

    /** [REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019) */
    @Test
    fun `a file the chosen place refuses leaves the number free`() = runTest {
        // Act
        val result = saving(FakeDocuments(isRefusingWrites = true)).save(TO_ISSUE, FAKE_PDF, CHOSEN_PLACE)

        // Assert
        assertEquals(SaveResult.NotWritten("2026-002"), result)
        assertEquals(emptyList<ListedInvoice>(), archive.listed())
    }

    /** [REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019) */
    @Test
    fun `a file the chosen place refuses leaves no own copy`() = runTest {
        // Arrange
        val ownCopies = ownCopies()

        // Act
        saving(FakeDocuments(isRefusingWrites = true), ownCopies).save(TO_ISSUE, FAKE_PDF, CHOSEN_PLACE)

        // Assert
        assertFalse(ownCopies.fileOf("2026-002").exists())
    }

    /** [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `an invoice whose number was issued meanwhile removes the file it wrote`() = runTest {
        // Arrange
        archive.issue(STORED_FLAT_INVOICE)
        val documents = FakeDocuments()

        // Act
        val result = saving(documents).save(TO_ISSUE, FAKE_PDF, CHOSEN_PLACE)

        // Assert
        assertEquals(SaveResult.NotIssued("2026-002", IssueResult.NumberAlreadyIssued), result)
        assertEquals(listOf(CHOSEN_PLACE), documents.deleted)
    }

    private fun ownCopies(): OwnCopies = OwnCopies(folder.root.resolve(OWN_COPIES_FOLDER))

    private fun saving(documents: FakeDocuments = FakeDocuments(), ownCopies: OwnCopies = ownCopies()): InvoiceSaving =
        InvoiceSaving(archive, documents, ownCopies)
}
