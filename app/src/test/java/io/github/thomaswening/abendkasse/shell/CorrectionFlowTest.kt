package io.github.thomaswening.abendkasse.shell

import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.thomaswening.abendkasse.backup.StoredData
import io.github.thomaswening.abendkasse.components.createAppComposeRule
import io.github.thomaswening.abendkasse.database.ClientOfInvoice
import io.github.thomaswening.abendkasse.database.CorrectionColumns
import io.github.thomaswening.abendkasse.database.Drafts
import io.github.thomaswening.abendkasse.database.INVENTED_CLIENT_ROW
import io.github.thomaswening.abendkasse.database.InvoiceArchive
import io.github.thomaswening.abendkasse.database.InvoiceToIssue
import io.github.thomaswening.abendkasse.database.KnownVenues
import io.github.thomaswening.abendkasse.database.STORED_FLAT_INVOICE
import io.github.thomaswening.abendkasse.database.VenueOfInvoice
import io.github.thomaswening.abendkasse.database.VenueRow
import io.github.thomaswening.abendkasse.database.draftOf
import io.github.thomaswening.abendkasse.database.emptyDatabase
import io.github.thomaswening.abendkasse.database.forVenue
import io.github.thomaswening.abendkasse.database.toClient
import io.github.thomaswening.abendkasse.form.TODAY
import io.github.thomaswening.abendkasse.form.formOpenedAt
import io.github.thomaswening.abendkasse.invoice.CORRECTED_GIG_INVOICE
import io.github.thomaswening.abendkasse.invoice.INVENTED_PROFILE
import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import io.github.thomaswening.abendkasse.profile.inMemoryProfileStore
import io.github.thomaswening.abendkasse.saving.FAKE_PDF
import io.github.thomaswening.abendkasse.saving.FakeDocuments
import io.github.thomaswening.abendkasse.saving.FakeEmailStep
import io.github.thomaswening.abendkasse.saving.FakeShareStep
import io.github.thomaswening.abendkasse.saving.OWN_COPIES_FOLDER
import io.github.thomaswening.abendkasse.saving.OwnCopies
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.TemporaryFolder
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** How long a test waits for the store, the database and the files, in milliseconds. */
private const val TIMEOUT_MILLIS = 5_000L

/** The place an invented performer chose in the save dialog. */
private val CHOSEN_PLACE: Uri = Uri.parse("content://invented.documents/Backup/invoice.pdf")

private const val CLIENT_ID = 7L
private const val VENUE_ID = 5L

/** The rows of the invented invoice 2026-002 and of its corrections in the list. */
private const val INVOICE_ROW = "2026-002 · 21.09.2026"
private const val CORRECTED_ROW = "2026-002 · 20.09.2026"
private const val REPLACING_ROW = "2026-003 · 20.09.2026"

private const val GENERATE_LABEL = "Korrigierte Rechnung erstellen"
private const val UNCHANGED_TEXT =
    "An der Rechnung hat sich nichts geändert. Zum erneuten Senden oder Speichern öffne sie in der Liste."
private const val EVENT_LABEL = "Veranstaltung"
private const val DRAFT_ROW = "Korrektur von 2026-002 · Winter Night"

/** The invoice 2026-003, which takes the place of 2026-002. */
private val REPLACING_INVOICE = InvoiceToIssue(
    invoice = CORRECTED_GIG_INVOICE.copy(number = "2026-003"),
    gig = STORED_FLAT_INVOICE.gig,
    fee = STORED_FLAT_INVOICE.fee,
    venue = VenueOfInvoice.Known(VENUE_ID),
    client = ClientOfInvoice.Known(CLIENT_ID),
    corrected = InvoiceNumber(2026, 2),
)

/** Where CI collects the screenshots for the pull request's demo report. */
private const val SCREENSHOT_FOLDER = "build/outputs/roborazzi"

/**
 * Tests of correcting an invoice from the opened invoice to the list
 * ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)). It is the evening of [TODAY] in all of them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel7)
class CorrectionFlowTest {

    /** The outermost rule: the database closes once the app is off the screen and no longer reads it. */
    @get:Rule(order = 0)
    val closingDatabase: TestRule = object : ExternalResource() {
        override fun after() = database.close()
    }

    @get:Rule(order = 1)
    val composeRule = createAppComposeRule()

    @get:Rule(order = 1)
    val folder = TemporaryFolder()

    private val database = emptyDatabase()
    private val archive = InvoiceArchive(database)
    private val saveDialog = FakeSaveDialog(answer = CHOSEN_PLACE)
    private var documents = FakeDocuments()
    private val emailStep = FakeEmailStep()

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `Korrigieren opens the form with what the invoice holds`() {
        // Arrange
        openInvoice()

        // Act
        tap("Korrigieren")

        // Assert
        waitForText("2026-002 korrigieren")
        composeRule.onNodeWithText("Example Night").assertExists()
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `leaving an untouched correction keeps no draft`() {
        // Arrange
        openCorrection()
        goToPart2()
        leaveForm()
        waitForText("1 von 2: Auftritt")

        // Act
        leaveForm()

        // Assert
        waitForText(INVOICE_ROW)
        // A draft is stored in the background: once the invoice was read again, it would be there.
        composeRule.onNodeWithText(INVOICE_ROW).performClick()
        waitForText("Senden")
        assertEquals(0, draftCount())
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `leaving a changed correction keeps it as a draft and the invoice as it was`() {
        // Arrange
        openCorrection()
        typeEvent()

        // Act
        leaveForm()

        // Assert
        waitForText(DRAFT_ROW)
        assertEquals("Example Night", storedGigName())
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `Korrigieren opens the waiting correction instead of a second one`() {
        // Arrange
        openCorrection()
        typeEvent()
        leaveForm()
        waitForText(DRAFT_ROW)
        composeRule.onNodeWithText(INVOICE_ROW).performClick()

        // Act
        tap("Korrigieren")

        // Assert
        waitForText("Winter Night")
        assertEquals(1, draftCount())
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a deleted correction cannot come back next to a new one`() {
        // Arrange
        openCorrection()
        typeEvent()
        leaveForm()
        waitForText(DRAFT_ROW)
        composeRule.onNodeWithContentDescription("Entwurf löschen: ", substring = true).performClick()
        waitForText("Rückgängig")
        composeRule.onNodeWithText(INVOICE_ROW).performClick()

        // Act
        tap("Korrigieren")

        // Assert
        waitForText("Example Night")
        composeRule.onNodeWithText("Rückgängig").assertDoesNotExist()
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `the draft of a correction opens as a correction`() {
        // Arrange
        openCorrection()
        typeEvent()
        leaveForm()
        waitForText(DRAFT_ROW)

        // Act
        composeRule.onNodeWithText(DRAFT_ROW).performClick()

        // Assert
        waitForText("2026-002 korrigieren")
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a correction under the same number replaces the invoice in the list and says so`() {
        // Arrange
        openCorrection()

        // Act
        generateAndSave()

        // Assert
        waitForText("Rechnung 2026-002 korrigiert")
        waitForText(CORRECTED_ROW)
        assertEquals(1, runBlocking { archive.listed() }.size)
        assertEquals("Winter Night", storedGigName())
        assertEquals(0, draftCount())
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a correction of the only invoice brings no retention notice`() {
        // Arrange
        openCorrection()

        // Act
        generateAndSave()

        // Assert
        waitForText(CORRECTED_ROW)
        tap("Später senden")
        composeRule.onNodeWithText("Rechnungen aufbewahren").assertDoesNotExist()
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a corrected invoice is saved and sent under a name that says so`() {
        // Arrange
        openCorrection()

        // Act
        generateAndSave()
        tap("Per E-Mail senden")

        // Assert
        composeRule.waitUntil(TIMEOUT_MILLIS) { emailStep.opened.isNotEmpty() }
        assertEquals(listOf("Rechnung_2026-002_Club-Example_berichtigt.pdf"), saveDialog.proposedNames)
        assertEquals("Rechnung_2026-002_Club-Example_berichtigt.pdf", emailStep.opened.single().attachmentName)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a corrected invoice never sent keeps its usual file name`() {
        // Arrange
        openCorrection()
        typeEvent()
        goToPart2()
        tap("Ich habe 2026-002 schon verschickt")

        // Act
        generate()

        // Assert
        waitForText(CORRECTED_ROW)
        assertEquals(listOf("Rechnung_2026-002_Club-Example.pdf"), saveDialog.proposedNames)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a correction under the next number keeps the old invoice and marks it`() {
        // Arrange
        openCorrection()
        typeEvent()
        goToPart2()
        tap("Neue Nummer: 2026-003")

        // Act
        generate()

        // Assert
        waitForText("Rechnung 2026-003 gespeichert")
        waitForText(REPLACING_ROW)
        composeRule.onNodeWithText("Ersetzt durch 2026-003").assertExists()
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a correction that cannot be written says that the invoice is as it was`() {
        // Arrange
        documents = FakeDocuments(isRefusingWrites = true)
        openCorrection()

        // Act
        generateAndSave()

        // Assert
        waitForText("Die Datei konnte nicht gespeichert werden. Die Rechnung 2026-002 ist, wie sie war.")
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a correction changes neither the stored client nor the stored venue`() {
        // Arrange
        openCorrection()
        val clients = runBlocking { database.clients().all() }
        val venues = runBlocking { database.venues().all() }

        // Act
        generateAndSave()

        // Assert
        waitForText(CORRECTED_ROW)
        assertEquals(clients, runBlocking { database.clients().all() })
        assertEquals(venues, runBlocking { database.venues().all() })
    }

    @Test
    fun `screenshot of the list after a correction under the same number`() {
        // Arrange
        openCorrection()
        generateAndSave()
        waitForText(CORRECTED_ROW)
        tap("Später senden")

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/correction-list-same-number.png")
    }

    @Test
    fun `screenshot of the list after a correction under the next number`() {
        // Arrange
        openCorrection()
        typeEvent()
        goToPart2()
        tap("Neue Nummer: 2026-003")
        generate()
        waitForText(REPLACING_ROW)
        waitForText("Rechnung 2026-003 gespeichert")

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/correction-list-new-number.png")
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a replaced invoice leads to the newest one, which can be corrected`() {
        // Arrange
        openInvoice(isReplaced = true)

        // Act
        tap("Neueste öffnen: 2026-003")

        // Assert
        waitForText("Rechnung 2026-003")
        composeRule.onNodeWithText("Korrigieren").assertExists()
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a waiting correction of an invoice replaced since opens that invoice and says why`() {
        // Arrange
        openInvoice(isReplaced = true)
        runBlocking { Drafts(database).keep(null, draftOf("Winter Night").copy(correction = CorrectionColumns(2026, 2, true, true))) }
        leaveForm()
        waitForText(DRAFT_ROW)

        // Act
        composeRule.onNodeWithText(DRAFT_ROW).performClick()

        // Assert
        waitForText("2026-002 wurde schon durch 2026-003 ersetzt. Diese Korrektur geht nicht mehr.")
        composeRule.onNodeWithText("Neueste öffnen: 2026-003").assertExists()
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a correction without a change is refused and saves nothing`() {
        // Arrange
        openCorrection()
        goToPart2()

        // Act
        tap(GENERATE_LABEL)

        // Assert
        waitForText(UNCHANGED_TEXT)
        composeRule.onNodeWithText("2 von 2: Rechnung").assertExists()
        assertEquals(emptyList<String>(), saveDialog.proposedNames)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `the refusal disappears with the next change`() {
        // Arrange
        openCorrection()
        goToPart2()
        tap(GENERATE_LABEL)
        waitForText(UNCHANGED_TEXT)

        // Act
        tap("Neue Nummer: 2026-003")

        // Assert
        composeRule.waitForIdle()
        composeRule.onNodeWithText(UNCHANGED_TEXT).assertDoesNotExist()
    }

    @Test
    fun `screenshot of a refused correction`() {
        // Arrange
        openCorrection()
        goToPart2()
        tap(GENERATE_LABEL)
        waitForText(UNCHANGED_TEXT)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/correction-unchanged.png")
    }

    private fun openCorrection() {
        openInvoice()
        tap("Korrigieren")
        waitForText("2026-002 korrigieren")
    }

    private fun typeEvent() {
        composeRule.onNodeWithText(EVENT_LABEL).performScrollTo().performTextReplacement("Winter Night")
    }

    private fun goToPart2() {
        tap("Weiter")
        waitForText("2 von 2: Rechnung")
    }

    /** Changes the event and goes on from part 1 to the saved invoice, whose save dialog [saveDialog] answers. */
    private fun generateAndSave() {
        typeEvent()
        goToPart2()
        generate()
    }

    private fun generate() {
        tap(GENERATE_LABEL)
        waitForText("Vorschau", substring = true)
        tap("Speichern")
    }

    private fun leaveForm() = composeRule.onNodeWithContentDescription("Zurück").performClick()

    /** Taps the node with [text] at the start of its label, scrolled into view first. */
    private fun tap(text: String) {
        waitForText(text, substring = true)
        val node = composeRule.onAllNodesWithText(text, substring = true)[0]
        runCatching { node.performScrollTo() }
        node.performClick()
    }

    private fun storedGigName(): String? =
        runBlocking { archive.invoice(InvoiceNumber(2026, 2)) }?.gig?.eventName

    private fun draftCount(): Int = runBlocking { Drafts(database).listed.first() }.size

    /**
     * Opens the invented invoice 2026-002, written for a stored venue to a stored client, in the app. If it [isReplaced],
     * 2026-003 took its place.
     */
    private fun openInvoice(isReplaced: Boolean = false) {
        val store = inMemoryProfileStore()
        runBlocking {
            store.save(INVENTED_PROFILE)
            database.clients().insert(INVENTED_CLIENT_ROW.copy(id = CLIENT_ID))
            database.venues().insert(VenueRow(VENUE_ID, "Club Example", "Hamburg"))
            archive.issue(STORED_FLAT_INVOICE.forVenue(VENUE_ID).toClient(CLIENT_ID))
            if (isReplaced) archive.issue(REPLACING_INVOICE)
            OwnCopies(copiesFolder()).keep("2026-002", FAKE_PDF)
        }
        val files = InvoiceFiles(archive, documents, OwnCopies(copiesFolder()), emailStep, FakeShareStep())
        composeRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides saveDialog) {
                AbendkasseTheme {
                    AbendkasseApp(
                        store = store,
                        storedData = StoredData(database, store, files.ownCopies),
                        knownVenues = KnownVenues(database),
                        drafts = Drafts(database),
                        files = files,
                        currentDay = { TODAY },
                        newInvoiceForm = { formOpenedAt(TODAY.atTime(21, 0)) },
                    )
                }
            }
        }
        waitForText(INVOICE_ROW)
        composeRule.onNodeWithText(INVOICE_ROW).performClick()
        waitForText("Senden")
    }

    private fun copiesFolder() = folder.root.resolve(OWN_COPIES_FOLDER)

    private fun waitForText(text: String, substring: Boolean = false) = composeRule.waitUntil(TIMEOUT_MILLIS) {
        composeRule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
    }
}
