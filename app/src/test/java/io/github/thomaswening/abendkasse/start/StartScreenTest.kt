package io.github.thomaswening.abendkasse.start

import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.thomaswening.abendkasse.components.createAppComposeRule
import io.github.thomaswening.abendkasse.database.IssuedNumberRow
import io.github.thomaswening.abendkasse.database.ListedDraft
import io.github.thomaswening.abendkasse.database.ListedInvoice
import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import io.github.thomaswening.abendkasse.shell.AbendkasseTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Three invented invoices, the newest first, as the archive lists them. */
private val LISTED_INVOICES = listOf(
    ListedInvoice(InvoiceNumber(2026, 3), LocalDate.of(2026, 10, 12), "Halle Nord", 30_000),
    ListedInvoice(InvoiceNumber(2026, 2), LocalDate.of(2026, 9, 21), "Bar Example", 125_000),
    ListedInvoice(InvoiceNumber(2026, 1), LocalDate.of(2026, 8, 17), "Club Example", 25_000),
)

/** Three invented drafts, the one edited last first: complete, without an event, and without a venue. */
private val LISTED_DRAFTS = listOf(
    ListedDraft(id = 3, venueName = "Club Example", eventName = "Winter Night", gigDate = LocalDate.of(2026, 12, 19)),
    ListedDraft(id = 2, venueName = "Bar Muster", eventName = "", gigDate = LocalDate.of(2026, 12, 20)),
    ListedDraft(id = 1, venueName = "", eventName = "Hofkonzert", gigDate = LocalDate.of(2026, 12, 26)),
)

/** [LISTED_INVOICES] after 2026-001 was corrected under the number 2026-004 ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)). */
private val LISTED_WITH_REPLACED =
    listOf(ListedInvoice(InvoiceNumber(2026, 4), LocalDate.of(2026, 10, 14), "Club Example", 23_000)) +
        LISTED_INVOICES.dropLast(1) + LISTED_INVOICES.last().copy(replacedBy = InvoiceNumber(2026, 4))

private val CORRECTION_DRAFT = ListedDraft(
    id = 4,
    venueName = "Bar Example",
    eventName = "Example Night",
    gigDate = LocalDate.of(2026, 9, 19),
    corrected = IssuedNumberRow(2026, 2),
)

/** Where CI collects the screenshots for the pull request's demo report. */
private const val SCREENSHOT_FOLDER = "build/outputs/roborazzi"

/**
 * Tests of the start screen, on a simulated Pixel 7 without a phone. The screenshot tests save
 * pictures for the pull request's demo report. They compare nothing.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel7)
class StartScreenTest {

    @get:Rule
    val composeRule = createAppComposeRule()

    /** [REQ-009](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-009) */
    @Test
    fun `the button says Neue Rechnung`() {
        // Arrange
        showStartScreen()

        // Act
        val button = composeRule.onNodeWithText("Neue Rechnung")

        // Assert
        button.assertExists()
    }

    @Test
    fun `tapping Neue Rechnung asks for a new invoice`() {
        // Arrange
        var newInvoiceRequests = 0
        showStartScreen(onNewInvoice = { newInvoiceRequests++ })

        // Act
        composeRule.onNodeWithText("Neue Rechnung").performClick()

        // Assert
        assertEquals(1, newInvoiceRequests)
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `tapping Einstellungen opens the settings`() {
        // Arrange
        var settingsRequests = 0
        showStartScreen(onOpenSettings = { settingsRequests++ })

        // Act
        composeRule.onNodeWithText("Einstellungen").performClick()

        // Assert
        assertEquals(1, settingsRequests)
    }

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033) */
    @Test
    fun `an invoice shows its venue, number, date and amount`() {
        // Act
        showStartScreen(invoices = LISTED_INVOICES)

        // Assert
        composeRule.onNodeWithText("Bar Example").assertExists()
        composeRule.onNodeWithText("2026-002 · 21.09.2026").assertExists()
        composeRule.onNodeWithText("1.250,00 EUR").assertExists()
    }

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033) */
    @Test
    fun `tapping an invoice opens that one`() {
        // Arrange
        val opened = mutableListOf<ListedInvoice>()
        showStartScreen(invoices = LISTED_INVOICES, onOpenInvoice = { invoice -> opened += invoice })

        // Act
        composeRule.onNodeWithText("Bar Example").performClick()

        // Assert
        assertEquals(listOf("2026-002"), opened.map { invoice -> invoice.number.toString() })
    }

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033) */
    @Test
    fun `with invoices the note that there are none is gone`() {
        // Act
        showStartScreen(invoices = LISTED_INVOICES)

        // Assert
        composeRule.onNodeWithText("Noch keine Rechnungen").assertDoesNotExist()
    }

    /** [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052) */
    @Test
    fun `a draft shows its venue, event and gig date`() {
        // Act
        showStartScreen(drafts = LISTED_DRAFTS)

        // Assert
        composeRule.onNodeWithText("Entwürfe").assertExists()
        composeRule.onNodeWithText("Club Example").assertExists()
        composeRule.onNodeWithText("Winter Night · 19.12.2026").assertExists()
    }

    /** [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052) */
    @Test
    fun `a draft without an event says so`() {
        // Act
        showStartScreen(drafts = LISTED_DRAFTS)

        // Assert
        composeRule.onNodeWithText("noch ohne Veranstaltung · 20.12.2026").assertExists()
    }

    /** [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052) */
    @Test
    fun `a draft without a venue says so`() {
        // Act
        showStartScreen(drafts = LISTED_DRAFTS)

        // Assert
        composeRule.onNodeWithText("Noch ohne Veranstaltungsort").assertExists()
    }

    /** [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052) */
    @Test
    fun `the drafts stand above the invoices`() {
        // Act
        showStartScreen(invoices = LISTED_INVOICES, drafts = LISTED_DRAFTS)

        // Assert
        assertTrue(topOf("noch ohne Veranstaltung · 20.12.2026") < topOf("2026-003 · 12.10.2026"))
    }

    /** [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052) */
    @Test
    fun `without a draft there is no section for them`() {
        // Act
        showStartScreen(invoices = LISTED_INVOICES)

        // Assert
        composeRule.onNodeWithText("Entwürfe").assertDoesNotExist()
    }

    /** [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052) */
    @Test
    fun `tapping a draft opens it`() {
        // Arrange
        var openedDraft: ListedDraft? = null
        showStartScreen(drafts = LISTED_DRAFTS, onOpenDraft = { draft -> openedDraft = draft })

        // Act
        composeRule.onNodeWithText("Bar Muster").performClick()

        // Assert
        assertEquals(LISTED_DRAFTS[1], openedDraft)
    }

    /** [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052) */
    @Test
    fun `the bin of a row deletes that draft`() {
        // Arrange
        var deletedDraft: ListedDraft? = null
        showStartScreen(drafts = LISTED_DRAFTS, onDeleteDraft = { draft -> deletedDraft = draft })

        // Act
        composeRule.onNodeWithContentDescription("Entwurf löschen: Bar Muster").performClick()

        // Assert
        assertEquals(LISTED_DRAFTS[1], deletedDraft)
    }

    @Test
    fun `screenshot of the start screen with drafts and invoices`() {
        // Arrange
        showStartScreen(invoices = LISTED_INVOICES, drafts = LISTED_DRAFTS)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/start-screen-drafts-light.png")
    }

    @Test
    @Config(qualifiers = "+night")
    fun `screenshot of the start screen with drafts and invoices in dark mode`() {
        // Arrange
        showStartScreen(invoices = LISTED_INVOICES, drafts = LISTED_DRAFTS)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/start-screen-drafts-dark.png")
    }

    @Test
    fun `screenshot of the start screen with drafts and no invoice`() {
        // Arrange
        showStartScreen(drafts = LISTED_DRAFTS)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/start-screen-drafts-only-light.png")
    }

    @Test
    fun `screenshot of the start screen with invoices`() {
        // Arrange
        showStartScreen(invoices = LISTED_INVOICES)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/start-screen-list-light.png")
    }

    @Test
    @Config(qualifiers = "+night")
    fun `screenshot of the start screen with invoices in dark mode`() {
        // Arrange
        showStartScreen(invoices = LISTED_INVOICES)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/start-screen-list-dark.png")
    }

    @Test
    fun `screenshot of the start screen by day`() {
        // Arrange
        showStartScreen()

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/start-screen-light.png")
    }

    @Test
    @Config(qualifiers = "+night")
    fun `screenshot of the start screen in dark mode`() {
        // Arrange
        showStartScreen()

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/start-screen-dark.png")
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a replaced invoice names the number that replaced it`() {
        // Act
        showStartScreen(invoices = LISTED_WITH_REPLACED)

        // Assert
        composeRule.onNodeWithText("Ersetzt durch 2026-004").assertExists()
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `the draft of a correction names the invoice it corrects`() {
        // Act
        showStartScreen(drafts = listOf(CORRECTION_DRAFT))

        // Assert
        composeRule.onNodeWithText("Korrektur von 2026-002 · Example Night").assertExists()
    }

    @Test
    fun `screenshot of the start screen with a replaced invoice and a correction draft`() {
        // Arrange
        showStartScreen(invoices = LISTED_WITH_REPLACED, drafts = listOf(CORRECTION_DRAFT))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/start-screen-corrections-light.png")
    }

    /** How far below the screen's top edge [text] stands. */
    private fun topOf(text: String) = composeRule.onNodeWithText(text).getUnclippedBoundsInRoot().top

    private fun showStartScreen(
        invoices: List<ListedInvoice> = emptyList(),
        onNewInvoice: () -> Unit = {},
        onOpenSettings: () -> Unit = {},
        drafts: List<ListedDraft> = emptyList(),
        onOpenDraft: (ListedDraft) -> Unit = {},
        onDeleteDraft: (ListedDraft) -> Unit = {},
        onOpenInvoice: (ListedInvoice) -> Unit = {},
    ) {
        composeRule.setContent {
            AbendkasseTheme {
                StartScreen(
                    invoices = invoices,
                    onNewInvoice = onNewInvoice,
                    onOpenSettings = onOpenSettings,
                    drafts = drafts,
                    onOpenDraft = onOpenDraft,
                    onDeleteDraft = onDeleteDraft,
                    onOpenInvoice = onOpenInvoice,
                )
            }
        }
    }
}
