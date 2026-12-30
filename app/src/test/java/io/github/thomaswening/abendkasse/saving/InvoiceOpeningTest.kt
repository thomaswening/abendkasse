package io.github.thomaswening.abendkasse.saving

import io.github.thomaswening.abendkasse.database.ClientOfInvoice
import io.github.thomaswening.abendkasse.database.InvoiceArchive
import io.github.thomaswening.abendkasse.database.InvoiceToIssue
import io.github.thomaswening.abendkasse.database.STORED_FLAT_INVOICE
import io.github.thomaswening.abendkasse.database.VenueOfInvoice
import io.github.thomaswening.abendkasse.database.emptyDatabase
import io.github.thomaswening.abendkasse.invoice.CORRECTED_GIG_INVOICE
import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import io.github.thomaswening.abendkasse.invoice.InvoiceReference
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** The PDF as it was issued, told apart from [FAKE_PDF], which [FakeDocuments] draws. */
private val ISSUED_PDF = "%PDF-1.4 as issued".toByteArray()

/** The PDF of its correction. */
private val CORRECTED_PDF = "%PDF-1.4 corrected".toByteArray()

private val ISSUED_NUMBER = InvoiceNumber(2026, 2)

/** Tests of opening an issued invoice ([REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033)). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class InvoiceOpeningTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val database = emptyDatabase()
    private val archive = InvoiceArchive(database)
    private val ownCopies by lazy { OwnCopies(folder.root.resolve(OWN_COPIES_FOLDER)) }
    private val opening by lazy { InvoiceOpening(archive, FakeDocuments(), ownCopies) }

    @Before
    fun issueInvoice() {
        runBlocking { archive.issue(STORED_FLAT_INVOICE) }
    }

    @After
    fun closeDatabase() = database.close()

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033) */
    @Test
    fun `an invoice opens from abendkasse's own copy`() = runTest {
        // Arrange
        ownCopies.keep("2026-002", ISSUED_PDF)

        // Act
        val opened = requireNotNull(opening.open(ISSUED_NUMBER))

        // Assert
        assertArrayEquals(ISSUED_PDF, opened.pdf)
        assertFalse(opened.isRedrawn)
    }

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033), [REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025) */
    @Test
    fun `an invoice whose copy is missing is drawn again and says so`() = runTest {
        // Act
        val opened = requireNotNull(opening.open(ISSUED_NUMBER))

        // Assert
        assertArrayEquals(FAKE_PDF, opened.pdf)
        assertTrue(opened.isRedrawn)
    }

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033) */
    @Test
    fun `an invoice whose copy is damaged is drawn again`() = runTest {
        // Arrange
        ownCopies.keep("2026-002", DAMAGED_PDF)

        // Act
        val opened = requireNotNull(opening.open(ISSUED_NUMBER))

        // Assert
        assertArrayEquals(FAKE_PDF, opened.pdf)
        assertTrue(opened.isRedrawn)
    }

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033) */
    @Test
    fun `a redrawn invoice is kept, so the next opening no longer says so`() = runTest {
        // Arrange
        opening.open(ISSUED_NUMBER)

        // Act
        val opened = requireNotNull(opening.open(ISSUED_NUMBER))

        // Assert
        assertFalse(opened.isRedrawn)
    }

    @Test
    fun `a number never issued opens nothing`() = runTest {
        // Act
        val opened = opening.open(InvoiceNumber(2026, 9))

        // Assert
        assertNull(opened)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a replaced invoice opens with the invoice that replaced it`() = runTest {
        // Arrange
        val replacement = InvoiceToIssue(
            invoice = CORRECTED_GIG_INVOICE.copy(number = "2026-003"),
            gig = STORED_FLAT_INVOICE.gig,
            fee = STORED_FLAT_INVOICE.fee,
            venue = VenueOfInvoice.New("Club Example", "Hamburg"),
            client = ClientOfInvoice.New(CORRECTED_GIG_INVOICE.client),
            corrected = ISSUED_NUMBER,
        )
        archive.issue(replacement)

        // Act
        val opened = requireNotNull(opening.open(ISSUED_NUMBER))

        // Assert
        assertEquals(InvoiceReference(InvoiceNumber(2026, 3), CORRECTED_GIG_INVOICE.invoiceDate), opened.replacedBy)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a copy left behind by a correction that was cut off is drawn again`() = runTest {
        // Arrange
        ownCopies.keep("2026-002", ISSUED_PDF)
        ownCopies.prepare("2026-002", CORRECTED_PDF)

        // Act
        val opened = requireNotNull(opening.open(ISSUED_NUMBER))

        // Assert
        assertArrayEquals(FAKE_PDF, opened.pdf)
        assertEquals(listOf("2026-002.pdf"), folder.root.resolve(OWN_COPIES_FOLDER).list()?.toList())
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `an invoice opened while its correction is being saved leaves the corrected copy alone`() = runTest {
        // Arrange
        ownCopies.keep("2026-002", ISSUED_PDF)

        // Act
        ownCopies.whileReplacing("2026-002") {
            ownCopies.prepare("2026-002", CORRECTED_PDF)
            opening.open(ISSUED_NUMBER)
            ownCopies.keepPrepared("2026-002")
        }

        // Assert
        assertArrayEquals(CORRECTED_PDF, ownCopies.fileOf("2026-002").readBytes())
    }
}
