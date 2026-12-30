package io.github.thomaswening.abendkasse.sending

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.github.thomaswening.abendkasse.components.createAppComposeRule
import io.github.thomaswening.abendkasse.shell.AbendkasseTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Where CI collects the screenshots for the pull request's demo report. */
private const val SCREENSHOT_FOLDER = "build/outputs/roborazzi"

/** A small phone held sideways, where the choices do not fit on the screen. */
private const val SMALL_LANDSCAPE = "w640dp-h360dp-land-mdpi"

/** The largest text Android offers. */
private const val LARGEST_FONT_SCALE = 2f

private const val RECIPIENT = "buchhaltung@example.com"

/** Tests of the choice how an invoice goes out ([REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022)). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel7)
class SendSheetTest {

    @get:Rule
    val composeRule = createAppComposeRule()

    private val taps = mutableListOf<String>()

    /** [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `the email names the address it goes to`() {
        // Act
        show(SendOccasion.SAVED)

        // Assert
        composeRule.onNodeWithText("An buchhaltung@example.com").assertIsDisplayed()
    }

    /** [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `without an address the email says so and can still be chosen`() {
        // Arrange
        show(SendOccasion.SAVED, recipient = "")

        // Act
        composeRule.onNodeWithText("Keine E-Mail-Adresse gespeichert").performClick()

        // Assert
        assertEquals(listOf("email"), taps)
    }

    /** [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022) */
    @Test
    fun `another app can be chosen`() {
        // Arrange
        show(SendOccasion.SAVED)

        // Act
        composeRule.onNodeWithText("Mit anderer App teilen").performClick()

        // Assert
        assertEquals(listOf("share"), taps)
    }

    /** [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022) */
    @Test
    fun `sending later closes the choice`() {
        // Arrange
        show(SendOccasion.SAVED)

        // Act
        composeRule.onNodeWithText("Später senden").performClick()

        // Assert
        assertEquals(listOf("close"), taps)
    }

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033) */
    @Test
    fun `an opened invoice is not offered to be sent later`() {
        // Act
        show(SendOccasion.OPENED)

        // Assert
        composeRule.onNodeWithText("Rechnung 2026-004 senden").assertIsDisplayed()
        composeRule.onNodeWithText("Später senden").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = SMALL_LANDSCAPE)
    fun `on a small screen with the largest text the last choice can be reached`() {
        // Arrange
        RuntimeEnvironment.setFontScale(LARGEST_FONT_SCALE)
        show(SendOccasion.SAVED)

        // Act
        composeRule.onNodeWithText("Später senden").performScrollTo().performClick()

        // Assert
        assertEquals(listOf("close"), taps)
    }

    @Test
    fun `screenshot of the choice after saving`() {
        // Arrange
        show(SendOccasion.SAVED)

        // Act and assert
        captureScreenRoboImage("$SCREENSHOT_FOLDER/send-choice-saved-light.png")
    }

    @Test
    @Config(qualifiers = "+night")
    fun `screenshot of the choice after saving in dark mode, without an address`() {
        // Arrange
        show(SendOccasion.SAVED, recipient = "")

        // Act and assert
        captureScreenRoboImage("$SCREENSHOT_FOLDER/send-choice-saved-dark.png")
    }

    @Test
    fun `screenshot of the choice for an opened invoice`() {
        // Arrange
        show(SendOccasion.OPENED)

        // Act and assert
        captureScreenRoboImage("$SCREENSHOT_FOLDER/send-choice-opened-light.png")
    }

    private fun show(occasion: SendOccasion, recipient: String = RECIPIENT) {
        composeRule.setContent {
            AbendkasseTheme {
                SendSheet(
                    number = "2026-004",
                    occasion = occasion,
                    recipient = recipient,
                    onEmail = { taps += "email" },
                    onShare = { taps += "share" },
                    onClose = { taps += "close" },
                )
            }
        }
        composeRule.waitForIdle()
    }
}
