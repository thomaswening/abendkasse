package io.github.thomaswening.abendkasse.start

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.thomaswening.abendkasse.shell.AbendkasseTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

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

    private fun showStartScreen(onNewInvoice: () -> Unit = {}, onOpenSettings: () -> Unit = {}) {
        composeRule.setContent {
            AbendkasseTheme {
                StartScreen(onNewInvoice = onNewInvoice, onOpenSettings = onOpenSettings)
            }
        }
    }
}
