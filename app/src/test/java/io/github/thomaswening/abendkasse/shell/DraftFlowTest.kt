package io.github.thomaswening.abendkasse.shell

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.thomaswening.abendkasse.backup.StoredData
import io.github.thomaswening.abendkasse.components.createAppComposeRule
import io.github.thomaswening.abendkasse.database.Drafts
import io.github.thomaswening.abendkasse.database.FormPart
import io.github.thomaswening.abendkasse.database.InvoiceArchive
import io.github.thomaswening.abendkasse.database.KnownVenues
import io.github.thomaswening.abendkasse.database.STORED_FLAT_INVOICE
import io.github.thomaswening.abendkasse.database.emptyDatabase
import io.github.thomaswening.abendkasse.form.TODAY
import io.github.thomaswening.abendkasse.form.formOpenedAt
import io.github.thomaswening.abendkasse.form.toDraftContent
import io.github.thomaswening.abendkasse.invoice.INVENTED_PROFILE
import io.github.thomaswening.abendkasse.profile.inMemoryProfileStore
import io.github.thomaswening.abendkasse.saving.FakeDocuments
import io.github.thomaswening.abendkasse.saving.FakeEmailStep
import io.github.thomaswening.abendkasse.saving.OWN_COPIES_FOLDER
import io.github.thomaswening.abendkasse.saving.OwnCopies
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

/** The button that deletes a draft without a venue. */
private const val DRAFT_BIN = "Entwurf löschen: Noch ohne Veranstaltungsort"

/** How long a test waits for the store and the database, in milliseconds. */
private const val TIMEOUT_MILLIS = 5_000L

/** How long a withdrawn message may take to fade, in milliseconds: far less than the ten seconds it would stay. */
private const val FADE_TIMEOUT_MILLIS = 1_000L

/** Where CI collects the screenshots for the pull request's demo report. */
private const val SCREENSHOT_FOLDER = "build/outputs/roborazzi"

private const val PREVIEW_SWITCH = "Vorschau vor dem Speichern zeigen"
private const val EVENT_LABEL = "Veranstaltung"
private const val KEPT_MESSAGE = "Als Entwurf gespeichert"
private const val DELETED_MESSAGE = "Entwurf gelöscht: Winter Night"

/** The row of the draft for "Winter Night" on the start screen. */
private const val WINTER_NIGHT_ROW = "Winter Night · 20.09.2026"

/**
 * Tests of how a draft comes and goes between the form and the start screen
 * ([REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051), [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052), [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053)).
 * It is the evening of [TODAY] in all of them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel7)
class DraftFlowTest {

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
    private val drafts = Drafts(database)
    private var today = TODAY

    /** Whether the shortcut "Neue Rechnung" was tapped and the app has not answered yet. */
    private var isNewInvoiceRequested by mutableStateOf(false)

    /** Raised to show the app anew, with nothing but what the phone stored. */
    private var startCount by mutableStateOf(1)

    /** [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051) */
    @Test
    fun `leaving the form keeps the draft and says so`() {
        // Arrange
        showApp()
        openNewInvoice()
        typeEvent("Winter Night")

        // Act
        leaveForm()

        // Assert
        waitForText(KEPT_MESSAGE)
        waitForText(WINTER_NIGHT_ROW)
    }

    /** [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051) */
    @Test
    fun `leaving an untouched form leaves no draft and says nothing`() {
        // Arrange
        showApp()
        openNewInvoice()

        // Act
        leaveForm()

        // Assert
        waitForText("Noch keine Rechnungen")
        assertEquals(0, countOf(KEPT_MESSAGE))
    }

    /** [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051) */
    @Test
    fun `an app that ends in the middle of an invoice shows the draft at the next start`() {
        // Arrange
        showApp()
        openNewInvoice()
        typeEvent("Winter Night")
        waitForDrafts("Winter Night")

        // Act
        startCount += 1

        // Assert
        waitForText(WINTER_NIGHT_ROW)
    }

    /** [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052), [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `tapping a draft opens it with its entries`() {
        // Arrange
        storeDraft("Winter Night")
        showApp()

        // Act
        tapRow()

        // Assert
        waitForText("Entwurf")
        waitForText("Winter Night")
    }

    /** [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052), [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051) */
    @Test
    fun `a draft left at part 2 opens at part 2`() {
        // Arrange
        storeDraft("Winter Night", FormPart.INVOICE)
        showApp()

        // Act
        tapRow()

        // Assert
        waitForText("2 von 2: Rechnung")
    }

    /** [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052) */
    @Test
    fun `Neue Rechnung starts a new invoice next to a draft`() {
        // Arrange
        storeDraft("Winter Night")
        showApp()
        openNewInvoice()
        typeEvent("Summer Night")

        // Act
        leaveForm()

        // Assert
        waitForDrafts("Summer Night", "Winter Night")
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `a draft opened on a later day is dated that day and proposes the next free number`() {
        // Arrange
        storeDraft("Winter Night", FormPart.INVOICE)
        showApp()
        issueInvoice()
        today = TODAY.plusDays(3)
        startCount += 1

        // Act
        tapRow()

        // Assert
        waitForText("23.09.2026")
        waitForText("2026-003")
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `a draft opened after midnight is dated the new day, though the app stayed in front`() {
        // Arrange
        storeDraft("Winter Night", FormPart.INVOICE)
        showApp()
        today = TODAY.plusDays(1)

        // Act
        tapRow()

        // Assert
        waitForText("21.09.2026")
    }

    /** [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052) */
    @Test
    fun `a draft deleted from its row disappears without a question`() {
        // Arrange
        storeDraft("Winter Night")
        showApp()

        // Act
        deleteFromRow()

        // Assert
        waitForText("Rückgängig")
        waitForDrafts()
    }

    /** [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052) */
    @Test
    fun `Rückgängig brings a draft deleted from its row back`() {
        // Arrange
        storeDraft("Winter Night")
        showApp()
        deleteFromRow()
        waitForText("Rückgängig")

        // Act
        composeRule.onNodeWithText("Rückgängig").performClick()

        // Assert
        waitForText(WINTER_NIGHT_ROW)
    }

    /** [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052) */
    @Test
    fun `Rückgängig brings a draft deleted from the form back`() {
        // Arrange
        showApp()
        openNewInvoice()
        typeEvent("Winter Night")
        composeRule.onNodeWithContentDescription("Entwurf löschen").performClick()
        waitForText(DELETED_MESSAGE)

        // Act
        composeRule.onNodeWithText("Rückgängig").performClick()

        // Assert
        waitForText(WINTER_NIGHT_ROW)
    }

    /** [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042), [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052) */
    @Test
    fun `after deleting all data no deleted draft can be brought back`() {
        // Arrange
        storeDraft("Winter Night")
        showApp()
        deleteFromRow()
        waitForText("Rückgängig")

        // Act
        deleteAllData()

        // Assert
        waitForText("Name und Anschrift")
        composeRule.waitUntil(FADE_TIMEOUT_MILLIS) { countOf("Rückgängig") == 0 }
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `the shortcut opens a new invoice`() {
        // Arrange
        showApp()

        // Act
        isNewInvoiceRequested = true

        // Assert
        waitForText(EVENT_LABEL)
        assertFalse(isNewInvoiceRequested)
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046), [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051) */
    @Test
    fun `the shortcut keeps the invoice being written as a draft and opens an empty one`() {
        // Arrange
        showApp()
        openNewInvoice()
        typeEvent("Winter Night")

        // Act
        isNewInvoiceRequested = true

        // Assert
        composeRule.waitUntil(TIMEOUT_MILLIS) { countOf("Winter Night") == 0 }
        waitForText(EVENT_LABEL)
        waitForDrafts("Winter Night")
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `the shortcut waits for changed settings to be saved or discarded`() {
        // Arrange
        showApp()
        composeRule.onNodeWithText("Einstellungen").performClick()
        waitForText(PREVIEW_SWITCH)
        composeRule.onNodeWithText(PREVIEW_SWITCH).performClick()

        // Act
        isNewInvoiceRequested = true
        composeRule.waitForIdle()

        // Assert
        composeRule.onNodeWithText(PREVIEW_SWITCH).assertExists()
        assertTrue(isNewInvoiceRequested)
    }

    /** [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052) */
    @Test
    fun `drafts deleted one after the other come back together`() {
        // Arrange
        storeDraft("Rotation Night")
        storeDraft("Winter Night")
        showApp()
        deleteTopRow(thenLeft = arrayOf("Rotation Night"))
        deleteTopRow(thenLeft = emptyArray())
        waitForText("2 Entwürfe gelöscht")

        // Act
        composeRule.onNodeWithText("Rückgängig").performClick()

        // Assert
        waitForDrafts("Winter Night", "Rotation Night")
    }

    @Test
    fun `screenshot of a deleted draft that can be brought back`() {
        // Arrange
        storeDraft("Winter Night")
        showApp()
        deleteFromRow()
        waitForText("Rückgängig")

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/draft-deleted-light.png")
    }

    @Test
    fun `screenshot of two deleted drafts that can be brought back together`() {
        // Arrange
        storeDraft("Rotation Night")
        storeDraft("Winter Night")
        showApp()
        deleteTopRow(thenLeft = arrayOf("Rotation Night"))
        deleteTopRow(thenLeft = emptyArray())
        waitForText("2 Entwürfe gelöscht")

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/drafts-deleted-light.png")
    }

    private fun showApp() {
        val store = inMemoryProfileStore()
        runBlocking { store.save(INVENTED_PROFILE) }
        val files = InvoiceFiles(InvoiceArchive(database), FakeDocuments(), OwnCopies(folder.root.resolve(OWN_COPIES_FOLDER)), FakeEmailStep())
        composeRule.setContent {
            key(startCount) {
                AbendkasseTheme {
                    AbendkasseApp(
                        store = store,
                        storedData = StoredData(database, store, files.ownCopies),
                        knownVenues = KnownVenues(database),
                        drafts = drafts,
                        files = files,
                        currentDay = { today },
                        newInvoiceForm = { formOpenedAt(today.atTime(21, 0)) },
                        isNewInvoiceRequested = isNewInvoiceRequested,
                        onNewInvoiceOpened = { isNewInvoiceRequested = false },
                    )
                }
            }
        }
        waitForText("Neue Rechnung")
    }

    private fun openNewInvoice() {
        composeRule.onNodeWithText("Neue Rechnung").performClick()
        waitForText(EVENT_LABEL)
    }

    private fun typeEvent(name: String) = composeRule.onNodeWithText(EVENT_LABEL).performTextInput(name)

    private fun leaveForm() = composeRule.onNodeWithContentDescription("Zurück").performClick()

    /** Stores a draft with only the event [name], as the form left it at [part] on the evening of [TODAY]. */
    private fun storeDraft(name: String, part: FormPart = FormPart.GIG) = runBlocking {
        drafts.keep(null, formOpenedAt(TODAY.atTime(21, 0)).afterEventNameTyped(name).at(part).toDraftContent())
    }

    private fun deleteFromRow() {
        waitForText(WINTER_NIGHT_ROW)
        composeRule.onNodeWithContentDescription(DRAFT_BIN).performClick()
    }

    /** Deletes the draft listed first and waits until only those for the events [thenLeft] are stored. */
    private fun deleteTopRow(thenLeft: Array<String>) {
        composeRule.waitUntil(TIMEOUT_MILLIS) { countOfBins() == thenLeft.size + 1 }
        composeRule.onAllNodesWithContentDescription(DRAFT_BIN).onFirst().performClick()
        waitForDrafts(*thenLeft)
    }

    private fun countOfBins(): Int = composeRule.onAllNodesWithContentDescription(DRAFT_BIN).fetchSemanticsNodes().size

    private fun tapRow() {
        waitForText(WINTER_NIGHT_ROW)
        composeRule.onNodeWithText(WINTER_NIGHT_ROW).performClick()
    }

    private fun deleteAllData() {
        composeRule.onNodeWithText("Einstellungen").performClick()
        waitForText("Alle Daten löschen")
        // The message with "Rückgängig" covers the button, so the test taps it without a finger's position.
        composeRule.onNodeWithText("Alle Daten löschen").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithText("Löschen").performClick()
    }

    /** Issues the invented invoice 2026-002, as another form would while the draft waits. */
    private fun issueInvoice() = runBlocking { InvoiceArchive(database).issue(STORED_FLAT_INVOICE) }

    /** Waits until exactly the drafts for [events] are stored, the one edited last first. */
    private fun waitForDrafts(vararg events: String) = composeRule.waitUntil(TIMEOUT_MILLIS) {
        runBlocking { drafts.listed.first() }.map { draft -> draft.eventName } == events.toList()
    }

    private fun waitForText(text: String) = composeRule.waitUntil(TIMEOUT_MILLIS) { countOf(text) > 0 }

    private fun countOf(text: String): Int = composeRule.onAllNodesWithText(text).fetchSemanticsNodes().size
}
