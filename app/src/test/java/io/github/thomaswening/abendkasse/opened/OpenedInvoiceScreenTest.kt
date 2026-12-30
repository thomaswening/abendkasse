package io.github.thomaswening.abendkasse.opened

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.thomaswening.abendkasse.components.createAppComposeRule
import io.github.thomaswening.abendkasse.database.STORED_FLAT_INVOICE
import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import io.github.thomaswening.abendkasse.invoice.InvoiceReference
import io.github.thomaswening.abendkasse.saving.FAKE_PDF
import io.github.thomaswening.abendkasse.saving.OpenedInvoice
import io.github.thomaswening.abendkasse.shell.AbendkasseTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Where CI collects the screenshots for the pull request's demo report. */
private const val SCREENSHOT_FOLDER = "build/outputs/roborazzi"

/** A small phone held sideways, where the buttons do not fit below the page. */
private const val SMALL_LANDSCAPE = "w640dp-h360dp-land-mdpi"

/** The largest text Android offers. */
private const val LARGEST_FONT_SCALE = 2f

private const val REDRAWN_NOTE =
    "Die PDF-Kopie fehlte. abendkasse hat sie aus den gespeicherten Daten neu erstellt. " +
        "Maßgeblich bleibt die PDF, die du gespeichert oder gesendet hast."

/** Tests of the screen of an opened invoice ([REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033)), without a phone. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel7)
class OpenedInvoiceScreenTest {

    @get:Rule
    val composeRule = createAppComposeRule()

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033) */
    @Test
    fun `an opened invoice shows its number, its page and both actions`() {
        // Act
        show(isRedrawn = false)

        // Assert
        composeRule.onNodeWithText("Rechnung 2026-002").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Rechnung 2026-002 als PDF").assertIsDisplayed()
        composeRule.onNodeWithText("Erneut senden").assertIsDisplayed()
        composeRule.onNodeWithText("Erneut speichern").assertIsDisplayed()
    }

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033) */
    @Test
    fun `an invoice from its own copy has no note`() {
        // Act
        show(isRedrawn = false)

        // Assert
        composeRule.onNodeWithText(REDRAWN_NOTE).assertDoesNotExist()
    }

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033) */
    @Test
    fun `a redrawn invoice says so`() {
        // Act
        show(isRedrawn = true)

        // Assert
        composeRule.onNodeWithText(REDRAWN_NOTE).assertIsDisplayed()
    }

    @Test
    fun `the back arrow leaves the invoice`() {
        // Arrange
        var backTaps = 0
        show(isRedrawn = false, onBack = { backTaps++ })

        // Act
        composeRule.onNodeWithContentDescription("Zurück").performClick()

        // Assert
        assertEquals(1, backTaps)
    }

    @Test
    @Config(qualifiers = SMALL_LANDSCAPE)
    fun `on a small screen with the largest text a swipe over the page reaches the last button`() {
        // Arrange
        show(isRedrawn = false, fontScale = LARGEST_FONT_SCALE)
        composeRule.onNodeWithText("Erneut speichern").assertIsNotDisplayed()

        // Act
        repeat(SWIPES_TO_THE_END) { composeRule.onRoot().performTouchInput { swipeUp() } }

        // Assert
        composeRule.onNodeWithText("Erneut speichern").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = SMALL_LANDSCAPE)
    fun `a swipe over a zoomed page moves the page and not the screen`() {
        // Arrange
        show(isRedrawn = false)
        composeRule.onRoot().performTouchInput {
            pinch(
                start0 = center - Offset(20f, 0f),
                end0 = center - Offset(200f, 0f),
                start1 = center + Offset(20f, 0f),
                end1 = center + Offset(200f, 0f),
            )
        }
        val buttonPosition = composeRule.onNodeWithText("Erneut senden").fetchSemanticsNode().positionInRoot

        // Act
        composeRule.onRoot().performTouchInput { swipeUp(startY = centerY + 40f, endY = centerY - 40f) }

        // Assert
        assertEquals(buttonPosition, composeRule.onNodeWithText("Erneut senden").fetchSemanticsNode().positionInRoot)
    }

    @Test
    fun `screenshot of an opened invoice`() {
        // Arrange
        show(isRedrawn = false)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/opened-invoice-light.png")
    }

    @Test
    fun `screenshot of a redrawn invoice`() {
        // Arrange
        show(isRedrawn = true)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/opened-invoice-redrawn-light.png")
    }

    @Test
    @Config(qualifiers = "+night")
    fun `screenshot of a redrawn invoice in dark mode`() {
        // Arrange
        show(isRedrawn = true)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/opened-invoice-redrawn-dark.png")
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a replaced invoice names its replacement and the date`() {
        // Act
        show(isRedrawn = false, replacedBy = REPLACEMENT, newest = InvoiceNumber(2026, 4))

        // Assert
        composeRule.onNodeWithText("Ersetzt durch die Rechnung 2026-003 vom 05.10.2026. Korrigieren kannst du nur die neueste Rechnung.").assertExists()
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `an invoice that was not replaced says nothing about it`() {
        // Act
        show(isRedrawn = false)

        // Assert
        composeRule.onNodeWithText("Ersetzt durch", substring = true).assertDoesNotExist()
    }

    @Test
    fun `screenshot of a replaced invoice`() {
        // Arrange
        show(isRedrawn = false, replacedBy = REPLACEMENT, newest = InvoiceNumber(2026, 4))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/opened-invoice-replaced-light.png")
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a replaced invoice leads to the newest one instead of being corrected`() {
        // Arrange
        show(isRedrawn = false, replacedBy = REPLACEMENT, newest = InvoiceNumber(2026, 4))

        // Act
        composeRule.onNodeWithText("Neueste öffnen: 2026-004").performScrollTo().performClick()

        // Assert
        assertEquals(InvoiceNumber(2026, 4), openedNumber)
        composeRule.onNodeWithText("Korrigieren").assertDoesNotExist()
    }

    /** The invoice the button to the newest one asked for, or null. */
    private var openedNumber: InvoiceNumber? = null

    private fun show(isRedrawn: Boolean, fontScale: Float = 1f, replacedBy: InvoiceReference? = null, newest: InvoiceNumber? = null, onBack: () -> Unit = {}) {
        val opened = OpenedInvoice(STORED_FLAT_INVOICE, FAKE_PDF, blankPage(), isRedrawn, replacedBy, newest)
        composeRule.setContent {
            val density = Density(LocalDensity.current.density, fontScale)
            CompositionLocalProvider(LocalDensity provides density) {
                AbendkasseTheme { OpenedInvoiceScreen(opened, onSend = {}, onCorrect = {}, onOpenNewest = { number -> openedNumber = number }, onSaveAgain = {}, onBack = onBack) }
            }
        }
    }
}

/** The invoice that replaced the opened one. */
private val REPLACEMENT = InvoiceReference(InvoiceNumber(2026, 3), LocalDate.of(2026, 10, 5))

/** More swipes than the page is long on [SMALL_LANDSCAPE]. */
private const val SWIPES_TO_THE_END = 6

private const val A4_WIDTH = 210
private const val A4_HEIGHT = 297

/** An empty white sheet of A4: the tests on the computer cannot draw a PDF. */
private fun blankPage(): ImageBitmap =
    Bitmap.createBitmap(A4_WIDTH, A4_HEIGHT, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }.asImageBitmap()
