package io.github.thomaswening.abendkasse.shell

import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.thomaswening.abendkasse.backup.StoredData
import io.github.thomaswening.abendkasse.components.createAppComposeRule
import io.github.thomaswening.abendkasse.database.ClientRow
import io.github.thomaswening.abendkasse.database.Drafts
import io.github.thomaswening.abendkasse.database.FormPart
import io.github.thomaswening.abendkasse.database.INVENTED_CLIENT_ROW
import io.github.thomaswening.abendkasse.database.InvoiceArchive
import io.github.thomaswening.abendkasse.database.KnownVenues
import io.github.thomaswening.abendkasse.database.VenueRow
import io.github.thomaswening.abendkasse.database.emptyDatabase
import io.github.thomaswening.abendkasse.form.CLUB_EXAMPLE
import io.github.thomaswening.abendkasse.form.COMPLETE_FORM
import io.github.thomaswening.abendkasse.form.COMPLETE_FORM_WITH_NEW_CLIENT
import io.github.thomaswening.abendkasse.form.COMPLETE_FORM_WITH_OTHER_CLIENT
import io.github.thomaswening.abendkasse.form.EXAMPLE_EVENTS_WITH_EMAIL
import io.github.thomaswening.abendkasse.form.FORM_WITH_EVERY_NOTE
import io.github.thomaswening.abendkasse.form.InvoiceFormState
import io.github.thomaswening.abendkasse.form.REMEMBERED_WITH_EMAIL
import io.github.thomaswening.abendkasse.form.TODAY
import io.github.thomaswening.abendkasse.invoice.INVENTED_PROFILE
import io.github.thomaswening.abendkasse.profile.Profile
import io.github.thomaswening.abendkasse.profile.inMemoryProfileStore
import io.github.thomaswening.abendkasse.saving.FakeDocuments
import io.github.thomaswening.abendkasse.saving.FakeEmailStep
import io.github.thomaswening.abendkasse.saving.InvoiceEmail
import io.github.thomaswening.abendkasse.saving.OWN_COPIES_FOLDER
import io.github.thomaswening.abendkasse.saving.OwnCopies
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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

/** How long a test waits for a message to go away, in milliseconds: a short snackbar shows for four seconds. */
private const val SNACKBAR_TIMEOUT_MILLIS = 10_000L

/** Where CI collects the screenshots for the pull request's demo report. */
private const val SCREENSHOT_FOLDER = "build/outputs/roborazzi"

/** The place an invented performer chose in the save dialog. */
private val CHOSEN_PLACE: Uri = Uri.parse("content://invented.documents/Rechnungen/Rechnung_2026-001_Keller-Example.pdf")

/** A form for a new venue whose new client has an email address. */
private val FORM_WITH_CLIENT_EMAIL = COMPLETE_FORM_WITH_NEW_CLIENT.afterClientEmailTyped("kasse@example.org")

/** A form for a stored venue whose last client has an email address. */
private val FORM_FOR_CLUB = COMPLETE_FORM.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED_WITH_EMAIL)

/** [FORM_FOR_CLUB] going to a new client this time. */
private val FORM_FOR_CLUB_WITH_OTHER_CLIENT = COMPLETE_FORM_WITH_OTHER_CLIENT.afterClientEmailTyped("kasse@example.org")

/** The invented profile with the preview switched off. */
private val PROFILE_WITHOUT_PREVIEW: Profile =
    INVENTED_PROFILE.copy(switches = INVENTED_PROFILE.switches.copy(isPreviewOn = false))

/**
 * Tests of what follows "Rechnung erstellen": the preview, the save dialog, the retention notice and the list
 * ([REQ-047](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-047),
 * [REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019)).
 * Every form starts filled in for a new venue, so that the first invoice is 2026-001.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel7)
class SaveFlowTest {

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
    private var today = TODAY
    private val archive = InvoiceArchive(database)
    private val documents = FakeDocuments()
    private var emailStep = FakeEmailStep()
    private val saveDialog = FakeSaveDialog(answer = CHOSEN_PLACE)

    /** [REQ-047](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-047) */
    @Test
    fun `with the preview on, the button shows the preview`() {
        // Arrange
        openForm()

        // Act
        tapGenerate()

        // Assert
        waitForText("Vorschau 2026-001")
        assertEquals(emptyList<String>(), saveDialog.proposedNames)
    }

    /** [REQ-047](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-047) */
    @Test
    fun `back from the preview returns to the form as it was filled in`() {
        // Arrange
        openForm()
        tapGenerate()
        waitForText("Vorschau 2026-001")

        // Act
        composeRule.onNodeWithContentDescription("Zurück zum Formular").performClick()

        // Assert
        waitForText("2 von 2: Rechnung")
        waitForText("300")
    }

    /** [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020) */
    @Test
    fun `Speichern opens the save dialog with the proposed file name`() {
        // Arrange
        saveDialog.answer = null
        openForm()
        tapGenerate()
        waitForText("Vorschau 2026-001")

        // Act
        composeRule.onNodeWithText("Speichern").performClick()

        // Assert
        assertEquals(listOf("Rechnung_2026-001_Keller-Example.pdf"), saveDialog.proposedNames)
    }

    /** [REQ-047](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-047) */
    @Test
    fun `with the preview off, the button opens the save dialog at once`() {
        // Arrange
        saveDialog.answer = null
        openForm(PROFILE_WITHOUT_PREVIEW)

        // Act
        tapGenerate()

        // Assert
        composeRule.waitUntil(TIMEOUT_MILLIS) { saveDialog.proposedNames.isNotEmpty() }
    }

    /** [REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019) */
    @Test
    fun `a cancelled save returns to the form`() {
        // Arrange
        saveDialog.answer = null
        openForm()
        tapGenerate()
        waitForText("Vorschau 2026-001")

        // Act
        composeRule.onNodeWithText("Speichern").performClick()

        // Assert
        waitForText("Rechnung erstellen")
    }

    /** [REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019) */
    @Test
    fun `a cancelled save uses no number`() {
        // Arrange
        saveDialog.answer = null
        openForm(PROFILE_WITHOUT_PREVIEW)

        // Act
        tapGenerate()

        // Assert
        waitForSaveDialog()
        assertTrue(runBlocking { archive.listed() }.isEmpty())
    }

    /** [REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019) */
    @Test
    fun `a saved invoice is written to the place chosen in the dialog`() {
        // Arrange
        openForm(PROFILE_WITHOUT_PREVIEW)

        // Act
        tapGenerate()

        // Assert
        waitForSavedInvoice()
        assertTrue(CHOSEN_PLACE in documents.written)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `after confirmed notes and a cancelled save the question does not come again`() {
        // Arrange
        saveDialog.answer = null
        openForm(PROFILE_WITHOUT_PREVIEW, FORM_WITH_EVERY_NOTE)
        tapGenerate()
        composeRule.onNodeWithText("Trotzdem erstellen").performClick()
        composeRule.waitUntil(TIMEOUT_MILLIS) { saveDialog.proposedNames.size == 1 }

        // Act
        tapGenerate()

        // Assert
        composeRule.waitUntil(TIMEOUT_MILLIS) { saveDialog.proposedNames.size == 2 }
    }

    /** [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051) */
    @Test
    fun `a cancelled save keeps the draft`() {
        // Arrange
        saveDialog.answer = null
        openForm(PROFILE_WITHOUT_PREVIEW)

        // Act
        tapGenerate()

        // Assert
        waitForSaveDialog()
        assertEquals(listOf("Keller Example"), draftVenues())
    }

    /** [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051) */
    @Test
    fun `a saved invoice takes its draft with it`() {
        // Arrange
        openForm(PROFILE_WITHOUT_PREVIEW)

        // Act
        tapGenerate()

        // Assert
        waitForSavedInvoice()
        assertEquals(emptyList<String>(), draftVenues())
    }

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033), [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `after saving, the start screen lists the new invoice`() {
        // Arrange
        openForm(PROFILE_WITHOUT_PREVIEW)

        // Act
        tapGenerate()

        // Assert
        waitForSavedInvoice()
    }

    /** [REQ-021](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-021) */
    @Test
    fun `the first saved invoice brings the retention notice`() {
        // Arrange
        openForm(PROFILE_WITHOUT_PREVIEW)

        // Act
        tapGenerate()

        // Assert
        waitForText("Rechnungen aufbewahren")
        waitForSavedInvoice()
    }

    /** [REQ-021](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-021) */
    @Test
    fun `the second saved invoice brings no retention notice`() {
        // Arrange
        openForm(PROFILE_WITHOUT_PREVIEW)
        tapGenerate()
        waitForText("Verstanden")
        composeRule.onNodeWithText("Verstanden").performClick()
        // The message about the first invoice covers the form's button until it is gone.
        waitForTextGone("Rechnung 2026-001 gespeichert")
        saveDialog.answer = Uri.parse("content://invented.documents/Rechnungen/Rechnung_2026-002_Keller-Example.pdf")
        composeRule.onNodeWithText("Neue Rechnung").performClick()

        // Act
        tapGenerate()

        // Assert
        waitForText("2026-002 · 20.09.2026")
        assertEquals(0, composeRule.onAllNodesWithText("Rechnungen aufbewahren").fetchSemanticsNodes().size)
    }

    /** [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023), [REQ-001](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-001) */
    @Test
    fun `a saved invoice opens the email with the PDF, the recipient and the filled templates`() {
        // Act
        openForm(PROFILE_WITHOUT_PREVIEW, FORM_WITH_CLIENT_EMAIL)
        tapGenerate()

        // Assert
        waitForSavedInvoice()
        val email = emailStep.opened.single()
        assertEquals("kasse@example.org", email.recipient)
        assertEquals("Rechnung 2026-001 – Example Night, 19.09.2026", email.text.subject)
        assertEquals("Rechnung_2026-001_Keller-Example.pdf", email.attachmentName)
        assertTrue(email.pdf.exists())
    }

    /** [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022), [REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019) */
    @Test
    fun `a cancelled save opens no email`() {
        // Arrange
        saveDialog.answer = null
        openForm(PROFILE_WITHOUT_PREVIEW)

        // Act
        tapGenerate()

        // Assert
        waitForSaveDialog()
        assertEquals(emptyList<InvoiceEmail>(), emailStep.opened)
    }

    /** [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022) */
    @Test
    fun `on a phone without an email app the invoice is saved and the app says what is missing`() {
        // Arrange
        emailStep = FakeEmailStep(hasEmailApp = false)
        openForm(PROFILE_WITHOUT_PREVIEW)

        // Act
        tapGenerate()

        // Assert
        waitForText("Rechnung 2026-001 gespeichert. Für den Versand fehlt eine E-Mail-App.")
        waitForSavedInvoice()
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023), [REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019) */
    @Test
    fun `a cancelled save stores no new venue and no new client`() {
        // Arrange
        saveDialog.answer = null
        openForm(PROFILE_WITHOUT_PREVIEW, FORM_WITH_CLIENT_EMAIL)

        // Act
        tapGenerate()

        // Assert
        waitForSaveDialog()
        assertEquals(emptyList<ClientRow>(), storedClients())
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `a saved invoice stores a new client with the address typed for it`() {
        // Arrange
        openForm(PROFILE_WITHOUT_PREVIEW, FORM_WITH_CLIENT_EMAIL)

        // Act
        tapGenerate()

        // Assert
        waitForSavedInvoice()
        assertEquals("kasse@example.org", storedClients().single().email)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `an invoice for a stored venue goes to the address of the client filled in`() {
        // Arrange
        storeClub()
        openForm(PROFILE_WITHOUT_PREVIEW, FORM_FOR_CLUB)

        // Act
        tapGenerate()

        // Assert
        waitForSavedInvoice()
        assertEquals("buchhaltung@example.com", emailStep.opened.single().recipient)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `an invoice for a stored venue to a new client stores that client and leaves the other one as it was`() {
        // Arrange
        storeClub()
        val before = storedClients()
        openForm(PROFILE_WITHOUT_PREVIEW, FORM_FOR_CLUB_WITH_OTHER_CLIENT)

        // Act
        tapGenerate()

        // Assert
        waitForSavedInvoice()
        assertEquals(before, storedClients().filter { client -> client.name != "Keller Kultur e. V." })
        assertEquals(2, storedClients().size)
        assertEquals("kasse@example.org", emailStep.opened.single().recipient)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019) */
    @Test
    fun `a cancelled save for a stored venue stores no new client`() {
        // Arrange
        saveDialog.answer = null
        storeClub()
        openForm(PROFILE_WITHOUT_PREVIEW, FORM_FOR_CLUB_WITH_OTHER_CLIENT)

        // Act
        tapGenerate()

        // Assert
        waitForSaveDialog()
        assertEquals(listOf(INVENTED_CLIENT_ROW.name), storedClients().map { client -> client.name })
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `the client of a saved invoice is filled in for the next one`() {
        // Arrange
        storeClub()
        openForm(PROFILE_WITHOUT_PREVIEW, FORM_FOR_CLUB_WITH_OTHER_CLIENT)
        tapGenerate()
        waitForSavedInvoice()

        // Act
        val last = runBlocking { KnownVenues(database).pastInvoices() }.first()

        // Assert
        assertEquals(CLUB_EXAMPLE.id, last.venueId)
        assertEquals("Keller Kultur e. V.", storedClients().single { client -> client.id == last.clientId }.name)
    }

    /** [REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019) */
    @Test
    fun `a second tap on Speichern opens no second save dialog`() {
        // Arrange
        saveDialog.isLeftOpen = true
        openForm()
        tapGenerate()
        waitForText("Vorschau 2026-001")
        composeRule.onNodeWithText("Speichern").performClick()

        // Act
        composeRule.onNodeWithText("Speichern").performClick()

        // Assert
        assertEquals(1, saveDialog.proposedNames.size)
    }

    /** [REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019) */
    @Test
    fun `a save dialog answered after Android closed the app leaves no empty file and says so`() {
        // Arrange
        saveDialog.isLeftOpen = true
        openForm(PROFILE_WITHOUT_PREVIEW)
        tapGenerate()
        waitForSaveDialog()
        appRestart.emulateSavedInstanceStateRestore()

        // Act
        composeRule.runOnIdle { saveDialog.giveAnswer() }

        // Assert
        waitForText("Das Speichern wurde unterbrochen. Die Rechnung wurde nicht gespeichert.")
        composeRule.waitUntil(TIMEOUT_MILLIS) { documents.deleted == listOf(CHOSEN_PLACE) }
    }

    /** [REQ-021](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-021) */
    @Test
    fun `the retention notice is still there after Android closed the app behind the email`() {
        // Arrange
        openForm(PROFILE_WITHOUT_PREVIEW)
        tapGenerate()
        waitForSavedInvoice()
        waitForText("Rechnungen aufbewahren")

        // Act
        appRestart.emulateSavedInstanceStateRestore()

        // Assert
        waitForText("Rechnungen aufbewahren")
        waitForSavedInvoice()
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053), [REQ-047](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-047) */
    @Test
    fun `a preview left open past midnight is saved with the date it shows`() {
        // Arrange
        openForm()
        tapGenerate()
        waitForText("Vorschau 2026-001")
        today = TODAY.plusDays(1)

        // Act
        composeRule.onNodeWithText("Speichern").performClick()

        // Assert
        waitForSavedInvoice()
        assertEquals(TODAY, runBlocking { archive.listed() }.single().invoiceDate)
    }

    @Test
    fun `screenshot of the preview`() {
        // Arrange
        openForm()
        tapGenerate()
        waitForText("Vorschau 2026-001")

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/preview-light.png")
    }

    @Test
    fun `screenshot of the retention notice`() {
        // Arrange
        openForm(PROFILE_WITHOUT_PREVIEW)
        tapGenerate()
        waitForText("Rechnungen aufbewahren")
        waitForSavedInvoice()

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/retention-notice-light.png")
    }

    /** Shows the app with [profile] and opens part 2 of [form], by default one filled in for a new venue. */
    private fun openForm(profile: Profile = INVENTED_PROFILE, form: InvoiceFormState = COMPLETE_FORM_WITH_NEW_CLIENT) {
        val store = inMemoryProfileStore()
        runBlocking { store.save(profile) }
        val files = InvoiceFiles(archive, documents, OwnCopies(folder.root.resolve(OWN_COPIES_FOLDER)), emailStep)
        appRestart.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides saveDialog) {
                AbendkasseTheme {
                    AbendkasseApp(
                        store = store,
                        storedData = StoredData(database, store, files.ownCopies),
                        knownVenues = KnownVenues(database),
                        drafts = Drafts(database),
                        files = files,
                        currentDay = { today },
                        newInvoiceForm = { form.at(FormPart.INVOICE) },
                    )
                }
            }
        }
        waitForText("Neue Rechnung")
        composeRule.onNodeWithText("Neue Rechnung").performClick()
        waitForText("Rechnung erstellen")
    }

    /** Stores the venue and the client of [FORM_FOR_CLUB] under the ids the form knows them by. */
    private fun storeClub() = runBlocking {
        database.clients().insert(INVENTED_CLIENT_ROW.copy(id = EXAMPLE_EVENTS_WITH_EMAIL.id))
        database.venues().insert(VenueRow(CLUB_EXAMPLE.id, CLUB_EXAMPLE.name, CLUB_EXAMPLE.city))
    }

    private fun storedClients(): List<ClientRow> = runBlocking { database.clients().all() }

    private fun draftVenues(): List<String> = runBlocking { Drafts(database).listed.first() }.map { draft -> draft.venueName }

    private fun tapGenerate() {
        waitForText("Rechnung erstellen")
        composeRule.onNodeWithText("Rechnung erstellen").performScrollTo().performClick()
    }

    /** Waits until the save dialog was shown and answered. The form alone says nothing: it stays while the PDF is made. */
    private fun waitForSaveDialog() = composeRule.waitUntil(TIMEOUT_MILLIS) {
        composeRule.waitForIdle()
        saveDialog.proposedNames.isNotEmpty()
    }

    /**
     * Waits until the start screen lists the saved invoice. Only then has the app finished with the database: a test
     * that ends earlier closes it while the app still uses it, and fails now and then.
     */
    private fun waitForSavedInvoice() = waitForText("2026-001 · 20.09.2026")

    private fun waitForTextGone(text: String) {
        composeRule.waitUntil(SNACKBAR_TIMEOUT_MILLIS) { composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty() }
    }

    private fun waitForText(text: String) {
        composeRule.waitUntil(TIMEOUT_MILLIS) { composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }
}
