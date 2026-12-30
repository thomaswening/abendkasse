package io.github.thomaswening.abendkasse.shell

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import io.github.thomaswening.abendkasse.database.Drafts
import io.github.thomaswening.abendkasse.database.INVENTED_CLIENT_ROW
import io.github.thomaswening.abendkasse.database.InvoiceArchive
import io.github.thomaswening.abendkasse.database.KnownVenues
import io.github.thomaswening.abendkasse.database.STORED_FLAT_INVOICE
import io.github.thomaswening.abendkasse.database.VenueRow
import io.github.thomaswening.abendkasse.database.emptyDatabase
import io.github.thomaswening.abendkasse.database.forVenue
import io.github.thomaswening.abendkasse.database.toClient
import io.github.thomaswening.abendkasse.form.TODAY
import io.github.thomaswening.abendkasse.form.formOpenedAt
import io.github.thomaswening.abendkasse.invoice.INVENTED_PROFILE
import io.github.thomaswening.abendkasse.profile.inMemoryProfileStore
import io.github.thomaswening.abendkasse.saving.FakeDocuments
import io.github.thomaswening.abendkasse.saving.FakeEmailStep
import io.github.thomaswening.abendkasse.saving.FakeShareStep
import io.github.thomaswening.abendkasse.saving.OWN_COPIES_FOLDER
import io.github.thomaswening.abendkasse.saving.OwnCopies
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.TemporaryFolder
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** How long a test waits for the store and the database, in milliseconds. */
private const val TIMEOUT_MILLIS = 5_000L

/** Where CI collects the screenshots for the pull request's demo report. */
private const val SCREENSHOT_FOLDER = "build/outputs/roborazzi"

private const val EMAIL = "buchhaltung@example.com"
private const val NEW_EMAIL = "kasse@example.org"
private const val EDIT_CLIENT_LABEL = "Gespeicherte Anschrift oder E-Mail ändern"
private const val VENUE_BIN = "Löschen: Club Example, Hamburg"

/**
 * Tests of the way to the editors of a stored venue and a stored client, from the settings and from an invoice
 * ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011),
 * [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042)).
 * One invoice for "Club Example" is stored, with its client.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel7)
class AddressBookFlowTest {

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
    private var isNewInvoiceRequested by mutableStateOf(false)

    @Before
    fun storeInvoice() = runBlocking<Unit> {
        val venueId = database.venues().insert(VenueRow(name = "Club Example", city = "Hamburg"))
        val clientId = database.clients().insert(INVENTED_CLIENT_ROW)
        InvoiceArchive(database).issue(STORED_FLAT_INVOICE.forVenue(venueId).toClient(clientId))
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `a venue changed from the settings is stored and listed`() {
        // Arrange
        showApp()
        openFromSettings("Veranstaltungsorte")
        tap("Hamburg")
        replace("Hamburg", "Kiel")

        // Act
        tap("Speichern")

        // Assert
        waitForText("Gespeichert")
        waitForText("Kiel")
        waitForText("Veranstaltungsorte")
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `a client changed from an invoice is stored and shown there`() {
        // Arrange
        showApp()
        openInvoiceForClub()
        tapBelow(EDIT_CLIENT_LABEL)
        replace(EMAIL, NEW_EMAIL)

        // Act
        tap("Speichern")

        // Assert
        waitForText("1 von 2: Auftritt")
        composeRule.waitUntil(TIMEOUT_MILLIS) { composeRule.onAllNodesWithText(NEW_EMAIL, substring = true).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(NEW_EMAIL, runBlocking { database.clients().all() }.single().email)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `back from the client's editor shows the invoice as it was`() {
        // Arrange
        showApp()
        openInvoiceForClub()
        tapBelow(EDIT_CLIENT_LABEL)
        waitForText("Rechnungsadresse")

        // Act
        composeRule.onNodeWithContentDescription("Zurück").performClick()

        // Assert
        waitForText("Club Example")
        waitForText("1 von 2: Auftritt")
    }

    /** [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042) */
    @Test
    fun `a deleted venue leaves the list and its invoice stays`() {
        // Arrange
        showApp()
        openFromSettings("Veranstaltungsorte")

        // Act
        composeRule.onNodeWithContentDescription(VENUE_BIN).performClick()

        // Assert
        waitForText("Gelöscht: Club Example")
        waitForText("Noch keine Veranstaltungsorte. abendkasse merkt sich jeden mit seiner ersten Rechnung.")
        assertEquals(1, runBlocking { database.invoices().allInvoices() }.size)
    }

    /** [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042) */
    @Test
    fun `Rückgängig brings a deleted venue back`() {
        // Arrange
        showApp()
        openFromSettings("Veranstaltungsorte")
        composeRule.onNodeWithContentDescription(VENUE_BIN).performClick()

        // Act
        tap("Rückgängig")

        // Assert
        waitForText("Hamburg")
    }

    /** [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042) */
    @Test
    fun `Rückgängig brings a deleted client back`() {
        // Arrange
        showApp()
        openFromSettings("Rechnungsadressen")
        val stored = runBlocking { database.clients().all() }
        composeRule.onNodeWithContentDescription("Löschen: ${INVENTED_CLIENT_ROW.name}", substring = true).performClick()

        // Act
        tap("Rückgängig")

        // Assert
        waitForText(INVENTED_CLIENT_ROW.name)
        assertEquals(stored, runBlocking { database.clients().all() })
    }

    /** [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042) */
    @Test
    fun `venues deleted one after the other come back together`() {
        // Arrange
        runBlocking { database.venues().insert(VenueRow(name = "Stadthalle", city = "Kiel")) }
        showApp()
        openFromSettings("Veranstaltungsorte")
        composeRule.onNodeWithContentDescription(VENUE_BIN).performClick()
        waitForText("Gelöscht: Club Example")
        composeRule.onNodeWithContentDescription("Löschen: Stadthalle", substring = true).performClick()
        waitForText("2 Veranstaltungsorte gelöscht")

        // Act
        tap("Rückgängig")

        // Assert
        waitForText("Hamburg")
        waitForText("Kiel")
    }

    /** [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042) */
    @Test
    fun `clients deleted one after the other are counted in one message`() {
        // Arrange
        runBlocking { database.clients().insert(INVENTED_CLIENT_ROW.copy(id = 0, name = "Muster Konzerte GmbH")) }
        showApp()
        openFromSettings("Rechnungsadressen")
        composeRule.onNodeWithContentDescription("Löschen: Muster Konzerte GmbH", substring = true).performClick()
        waitForText("Gelöscht: Muster Konzerte GmbH")

        // Act
        composeRule.onNodeWithContentDescription("Löschen: ${INVENTED_CLIENT_ROW.name}", substring = true).performClick()

        // Assert
        waitForText("2 Rechnungsadressen gelöscht")
    }

    @Test
    fun `a message can be closed`() {
        // Arrange
        showApp()
        openFromSettings("Veranstaltungsorte")
        composeRule.onNodeWithContentDescription(VENUE_BIN).performClick()
        waitForText("Rückgängig")

        // Act
        composeRule.onNodeWithContentDescription("Dismiss", substring = true).performClick()

        // Assert
        composeRule.waitUntil(TIMEOUT_MILLIS) { countOf("Rückgängig") == 0 }
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `the shortcut waits for a changed client to be saved or discarded`() {
        // Arrange
        showApp()
        openInvoiceForClub()
        tapBelow(EDIT_CLIENT_LABEL)
        replace(EMAIL, NEW_EMAIL)

        // Act
        isNewInvoiceRequested = true
        composeRule.waitForIdle()

        // Assert
        composeRule.onNodeWithText(NEW_EMAIL).assertExists()
        assertTrue(isNewInvoiceRequested)
    }

    @Test
    fun `screenshot of a deleted venue that can be brought back`() {
        // Arrange
        runBlocking { database.venues().insert(VenueRow(name = "Stadthalle", city = "Kiel")) }
        showApp()
        openFromSettings("Veranstaltungsorte")
        composeRule.onNodeWithContentDescription(VENUE_BIN).performClick()
        waitForText("Rückgängig")

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/venue-deleted.png")
    }

    private fun showApp() {
        val store = inMemoryProfileStore()
        runBlocking { store.save(INVENTED_PROFILE) }
        val files = InvoiceFiles(InvoiceArchive(database), FakeDocuments(), OwnCopies(folder.root.resolve(OWN_COPIES_FOLDER)), FakeEmailStep(), FakeShareStep())
        composeRule.setContent {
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
        waitForText("Neue Rechnung")
    }

    private fun openFromSettings(list: String) {
        tap("Einstellungen")
        tapBelow(list)
        composeRule.waitUntil(TIMEOUT_MILLIS) { countOf("Speichern") == 0 }
        composeRule.waitForIdle()
    }

    private fun openInvoiceForClub() {
        tap("Neue Rechnung")
        tap("Veranstaltungsort")
        tap("Club Example")
    }

    private fun tap(text: String) {
        waitForText(text)
        composeRule.onNodeWithText(text).performClick()
    }

    /** Taps [text] further down a page that scrolls. */
    private fun tapBelow(text: String) {
        waitForText(text)
        composeRule.onNodeWithText(text).performScrollTo().performClick()
    }

    private fun replace(old: String, new: String) {
        waitForText(old)
        composeRule.onNodeWithText(old).performTextReplacement(new)
    }

    private fun waitForText(text: String) = composeRule.waitUntil(TIMEOUT_MILLIS) { countOf(text) > 0 }

    private fun countOf(text: String): Int = composeRule.onAllNodesWithText(text).fetchSemanticsNodes().size
}
