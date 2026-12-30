package io.github.thomaswening.abendkasse.shell

import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import io.github.thomaswening.abendkasse.backup.StoredData
import io.github.thomaswening.abendkasse.components.createAppComposeRule
import io.github.thomaswening.abendkasse.database.ClientRow
import io.github.thomaswening.abendkasse.database.Drafts
import io.github.thomaswening.abendkasse.database.INVENTED_CLIENT_ROW
import io.github.thomaswening.abendkasse.database.InvoiceArchive
import io.github.thomaswening.abendkasse.database.KnownVenues
import io.github.thomaswening.abendkasse.database.STORED_FLAT_INVOICE
import io.github.thomaswening.abendkasse.database.StoredInvoice
import io.github.thomaswening.abendkasse.database.emptyDatabase
import io.github.thomaswening.abendkasse.database.numbered
import io.github.thomaswening.abendkasse.database.toClient
import io.github.thomaswening.abendkasse.form.TODAY
import io.github.thomaswening.abendkasse.form.formOpenedAt
import io.github.thomaswening.abendkasse.invoice.INVENTED_PROFILE
import io.github.thomaswening.abendkasse.profile.inMemoryProfileStore
import io.github.thomaswening.abendkasse.saving.FAKE_PDF
import io.github.thomaswening.abendkasse.saving.FakeDocuments
import io.github.thomaswening.abendkasse.saving.FakeEmailStep
import io.github.thomaswening.abendkasse.saving.InvoiceEmail
import io.github.thomaswening.abendkasse.saving.OWN_COPIES_FOLDER
import io.github.thomaswening.abendkasse.saving.OwnCopies
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

/** The row of the invented invoice 2026-002 in the list. */
private const val INVOICE_ROW = "2026-002 · 21.09.2026"

/** How many invoices make a list that has to scroll. */
private const val LONG_LIST_LENGTH = 40

/**
 * Tests of opening an issued invoice from the list, sending it again and saving it again
 * ([REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033)).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel7)
class OpenedInvoiceFlowTest {

    /** The outermost rule: the database closes once the app is off the screen and no longer reads it. */
    @get:Rule(order = 0)
    val closingDatabase: TestRule = object : ExternalResource() {
        override fun after() = database.close()
    }

    @get:Rule(order = 1)
    val composeRule = createAppComposeRule()

    @get:Rule(order = 1)
    val folder = TemporaryFolder()

    /** Android closes the app in the background and starts it anew: only what Android itself saved is left. */
    private val appRestart by lazy { StateRestorationTester(composeRule) }

    private val database = emptyDatabase()
    private val archive = InvoiceArchive(database)
    private val saveDialog = FakeSaveDialog(answer = CHOSEN_PLACE)
    private var documents = FakeDocuments()
    private var emailStep = FakeEmailStep()
    private var isNewInvoiceRequested by mutableStateOf(false)
    private val copiesFolder by lazy { folder.root.resolve(OWN_COPIES_FOLDER) }

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033), [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `sending again opens the email with the PDF, the client's address and the filled templates`() {
        // Arrange
        openInvoice()

        // Act
        composeRule.onNodeWithText("Erneut senden").performClick()

        // Assert
        val email = waitForEmail()
        assertEquals("buchhaltung@example.com", email.recipient)
        assertTrue(email.text.subject.startsWith("Rechnung 2026-002 – "))
        assertTrue(email.attachmentName.startsWith("Rechnung_2026-002_"))
        assertArrayEquals(FAKE_PDF, email.pdf.readBytes())
    }

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `sending again goes to the address the client has now`() {
        // Arrange
        openInvoice(client = INVENTED_CLIENT_ROW.copy(email = "neu@example.com"))

        // Act
        composeRule.onNodeWithText("Erneut senden").performClick()

        // Assert
        assertEquals("neu@example.com", waitForEmail().recipient)
    }

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033), [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042) */
    @Test
    fun `an invoice whose client was deleted is sent again without an address`() {
        // Arrange
        openInvoice(client = null)

        // Act
        composeRule.onNodeWithText("Erneut senden").performClick()

        // Assert
        assertEquals("", waitForEmail().recipient)
    }

    /** [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022) */
    @Test
    fun `sending again on a phone without an email app says what is missing`() {
        // Arrange
        emailStep = FakeEmailStep(hasEmailApp = false)
        openInvoice()

        // Act
        composeRule.onNodeWithText("Erneut senden").performClick()

        // Assert
        waitForText("Für den Versand fehlt eine E-Mail-App.")
    }

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033) */
    @Test
    fun `without a file to attach no email opens and the app says so`() {
        // Arrange
        folder.root.resolve(OWN_COPIES_FOLDER).writeText("A file where the folder should be, so that nothing can be kept.")
        openInvoice(hasCopy = false)

        // Act
        composeRule.onNodeWithText("Erneut senden").performClick()

        // Assert
        waitForText("Die PDF konnte nicht an die E-Mail angehängt werden. Vielleicht ist der Speicher des Handys voll.")
        assertEquals(emptyList<InvoiceEmail>(), emailStep.opened)
    }

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033), [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020) */
    @Test
    fun `saving again writes the PDF to the chosen place under the proposed name`() {
        // Arrange
        openInvoice()

        // Act
        composeRule.onNodeWithText("Erneut speichern").performClick()

        // Assert
        waitForText("Rechnung 2026-002 gespeichert")
        assertArrayEquals(FAKE_PDF, documents.written[CHOSEN_PLACE])
        assertTrue(saveDialog.proposedNames.single().startsWith("Rechnung_2026-002_"))
    }

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033), [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `saving again uses no number and keeps the invoice open`() {
        // Arrange
        openInvoice()

        // Act
        composeRule.onNodeWithText("Erneut speichern").performClick()

        // Assert
        waitForText("Rechnung 2026-002 gespeichert")
        composeRule.onNodeWithText("Erneut senden").assertIsDisplayed()
        assertEquals(1, runBlocking { archive.listed() }.size)
    }

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033) */
    @Test
    fun `a cancelled save dialog leaves the invoice open and writes nothing`() {
        // Arrange
        saveDialog.answer = null
        openInvoice()

        // Act
        composeRule.onNodeWithText("Erneut speichern").performClick()

        // Assert
        composeRule.waitUntil(TIMEOUT_MILLIS) { saveDialog.proposedNames.isNotEmpty() }
        composeRule.onNodeWithText("Erneut senden").assertIsDisplayed()
        assertTrue(documents.written.isEmpty())
    }

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033) */
    @Test
    fun `after a cancelled dialog the invoice can be saved again`() {
        // Arrange
        saveDialog.answer = null
        openInvoice()
        composeRule.onNodeWithText("Erneut speichern").performClick()
        composeRule.waitForIdle()
        saveDialog.answer = CHOSEN_PLACE

        // Act
        composeRule.onNodeWithText("Erneut speichern").performClick()

        // Assert
        waitForText("Rechnung 2026-002 gespeichert")
    }

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033) */
    @Test
    fun `a place that refuses the file is reported`() {
        // Arrange
        documents = FakeDocuments(isRefusingWrites = true)
        openInvoice()

        // Act
        composeRule.onNodeWithText("Erneut speichern").performClick()

        // Assert
        waitForText("Die Datei konnte nicht gespeichert werden. Bitte versuche es an einem anderen Ort.")
    }

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033), [REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025) */
    @Test
    fun `an invoice without a copy opens all the same and says that it was drawn again`() {
        // Act
        openInvoice(hasCopy = false)

        // Assert
        composeRule.onNodeWithText("Die PDF-Kopie fehlte.", substring = true).assertIsDisplayed()
    }

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033) */
    @Test
    fun `back from an invoice the list is where it was left`() {
        // Arrange
        showApp(invoices = (1..LONG_LIST_LENGTH).map { sequence -> STORED_FLAT_INVOICE.numbered("2026-%03d".format(sequence)) })
        val row = "2026-001 · 01.03.2026"
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(row))
        composeRule.onNodeWithText(row).performClick()
        waitForText("Erneut senden")

        // Act
        composeRule.onNodeWithContentDescription("Zurück").performClick()

        // Assert
        waitForText(row)
        composeRule.onNodeWithText(row).assertIsDisplayed()
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `the shortcut opens a new invoice from an opened one`() {
        // Arrange
        openInvoice()

        // Act
        isNewInvoiceRequested = true

        // Assert
        waitForText("1 von 2: Auftritt")
    }

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033) */
    @Test
    fun `saving again, answered after Android closed the app, leaves no empty file and says so`() {
        // Arrange
        saveDialog.isLeftOpen = true
        openInvoice()
        composeRule.onNodeWithText("Erneut speichern").performClick()
        appRestart.emulateSavedInstanceStateRestore()

        // Act
        composeRule.runOnIdle { saveDialog.giveAnswer() }

        // Assert
        waitForText("Das Speichern wurde unterbrochen. Bitte speichere die Rechnung noch einmal.")
        assertEquals(listOf(CHOSEN_PLACE), documents.deleted)
    }

    /** [REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025) */
    @Test
    fun `an export whose save dialog is answered after Android closed the app is still written`() {
        // Arrange
        saveDialog.isLeftOpen = true
        val exportFile = folder.newFile("export.json")
        saveDialog.answer = Uri.fromFile(exportFile)
        openInvoice()
        composeRule.onNodeWithContentDescription("Zurück").performClick()
        waitForText("Einstellungen")
        composeRule.onNodeWithText("Einstellungen").performClick()
        composeRule.onNodeWithText("Daten exportieren").performScrollTo().performClick()
        appRestart.emulateSavedInstanceStateRestore()

        // Act
        composeRule.runOnIdle { saveDialog.giveAnswer() }

        // Assert
        composeRule.waitUntil(TIMEOUT_MILLIS) { exportFile.readText().contains("2026") }
    }

    /** Opens the invented invoice 2026-002, written to [client], or to one deleted since if that is null. */
    private fun openInvoice(client: ClientRow? = INVENTED_CLIENT_ROW, hasCopy: Boolean = true) {
        if (client != null) runBlocking { database.clients().insert(client.copy(id = CLIENT_ID)) }
        if (hasCopy) runBlocking { OwnCopies(copiesFolder).keep("2026-002", FAKE_PDF) }
        val invoice = if (client == null) STORED_FLAT_INVOICE else STORED_FLAT_INVOICE.toClient(CLIENT_ID)
        showApp(listOf(invoice))
        composeRule.onNodeWithText(INVOICE_ROW).performClick()
        waitForText("Erneut senden")
    }

    /** Shows the app with [invoices] issued and waits for its list. */
    private fun showApp(invoices: List<StoredInvoice>) {
        val store = inMemoryProfileStore()
        runBlocking {
            store.save(INVENTED_PROFILE)
            invoices.forEach { invoice -> archive.issue(invoice) }
        }
        val files = InvoiceFiles(archive, documents, OwnCopies(copiesFolder), emailStep)
        appRestart.setContent {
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
                        isNewInvoiceRequested = isNewInvoiceRequested,
                        onNewInvoiceOpened = { isNewInvoiceRequested = false },
                    )
                }
            }
        }
        composeRule.waitUntil(TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithText("2026-", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForEmail(): InvoiceEmail {
        composeRule.waitUntil(TIMEOUT_MILLIS) { emailStep.opened.isNotEmpty() }
        return emailStep.opened.single()
    }

    private fun waitForText(text: String) =
        composeRule.waitUntil(TIMEOUT_MILLIS) { composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
}
