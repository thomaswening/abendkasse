package io.github.thomaswening.abendkasse.start

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.thomaswening.abendkasse.database.ListedInvoice
import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import io.github.thomaswening.abendkasse.shell.AbendkasseTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Three invented invoices, the newest first, as the archive lists them. */
private val LISTED_INVOICES = listOf(
    ListedInvoice(InvoiceNumber(2026, 3), LocalDate.of(2026, 10, 12), "Halle Nord", 30_000),
    ListedInvoice(InvoiceNumber(2026, 2), LocalDate.of(2026, 9, 21), "Bar Example", 125_000),
    ListedInvoice(InvoiceNumber(2026, 1), LocalDate.of(2026, 8, 17), "Club Example", 25_000),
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
    val composeRule = createComposeRule()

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
    fun `with invoices the note that there are none is gone`() {
        // Act
        showStartScreen(invoices = LISTED_INVOICES)

        // Assert
        composeRule.onNodeWithText("Noch keine Rechnungen").assertDoesNotExist()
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

    private fun showStartScreen(
        invoices: List<ListedInvoice> = emptyList(),
        onNewInvoice: () -> Unit = {},
        onOpenSettings: () -> Unit = {},
    ) {
        composeRule.setContent {
            AbendkasseTheme {
                StartScreen(invoices = invoices, onNewInvoice = onNewInvoice, onOpenSettings = onOpenSettings)
            }
        }
    }
}
