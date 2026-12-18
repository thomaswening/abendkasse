package io.github.thomaswening.abendkasse.settings

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.thomaswening.abendkasse.invoice.INVENTED_PROFILE
import io.github.thomaswening.abendkasse.shell.AbendkasseTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Where CI collects the screenshots for the pull request's demo report. */
private const val SCREENSHOT_FOLDER = "build/outputs/roborazzi"

/** A tall phone, so that one screenshot shows the whole settings page. */
private const val TALL_SCREEN = "w411dp-h1350dp"

private val DEFAULT_DRAFT = SettingsDraft.of(INVENTED_PROFILE)
private val OWN_PATTERN_WITHOUT_NUMBER = DEFAULT_DRAFT.copy(fileNameChoice = FileNameChoice.OWN, fileNamePattern = "{Datum}_{Veranstaltungsort}")

/** Tests of the settings screen, on a simulated phone without a phone. The screenshot tests compare nothing. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel7)
class SettingsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    /** [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020) */
    @Test
    fun `an own pattern without the number says so below the field`() {
        // Act
        showSettings(OWN_PATTERN_WITHOUT_NUMBER)

        // Assert
        composeRule.onNodeWithText("Das Muster braucht {Nummer}, damit jede Datei ihre Rechnungsnummer trägt.").performScrollTo().assertExists()
    }

    /** [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020) */
    @Test
    fun `settings with a refused pattern cannot be saved`() {
        // Act
        showSettings(OWN_PATTERN_WITHOUT_NUMBER)

        // Assert
        composeRule.onNodeWithText("Speichern").assertIsNotEnabled()
    }

    /** [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020) */
    @Test
    fun `the default scheme shows its example file name`() {
        // Act
        showSettings(DEFAULT_DRAFT)

        // Assert
        composeRule.onNodeWithText("Beispiel: Rechnung_2026-003_Club-Example.pdf").performScrollTo().assertExists()
    }

    /** [REQ-047](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-047) */
    @Test
    fun `the settings offer the preview switch`() {
        // Act
        showSettings(DEFAULT_DRAFT)

        // Assert
        composeRule.onNodeWithText("Vorschau vor dem Speichern zeigen").assertExists()
    }

    @Test
    @Config(qualifiers = TALL_SCREEN)
    fun `screenshot of the settings with their defaults`() {
        // Arrange
        showSettings(DEFAULT_DRAFT)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/settings-defaults.png")
    }

    @Test
    @Config(qualifiers = TALL_SCREEN)
    fun `screenshot of the settings with an own pattern without the number`() {
        // Arrange
        showSettings(OWN_PATTERN_WITHOUT_NUMBER)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/settings-own-pattern-missing-number.png")
    }

    @Test
    fun `the back arrow with unsaved changes asks before leaving`() {
        // Arrange
        var hasLeft = false
        showSettings(DEFAULT_DRAFT, hasUnsavedChanges = true, onBack = { hasLeft = true })

        // Act
        composeRule.onNodeWithContentDescription("Zurück").performClick()

        // Assert
        composeRule.onNodeWithText("Änderungen verwerfen?").assertExists()
        assertFalse(hasLeft)
    }

    @Test
    fun `the back arrow without changes leaves at once`() {
        // Arrange
        var hasLeft = false
        showSettings(DEFAULT_DRAFT, onBack = { hasLeft = true })

        // Act
        composeRule.onNodeWithContentDescription("Zurück").performClick()

        // Assert
        assertTrue(hasLeft)
    }

    @Test
    fun `Verwerfen leaves the settings`() {
        // Arrange
        var hasLeft = false
        showSettings(DEFAULT_DRAFT, hasUnsavedChanges = true, onBack = { hasLeft = true })
        composeRule.onNodeWithContentDescription("Zurück").performClick()

        // Act
        composeRule.onNodeWithText("Verwerfen").performClick()

        // Assert
        assertTrue(hasLeft)
    }

    @Test
    fun `Weiter bearbeiten stays in the settings`() {
        // Arrange
        var hasLeft = false
        showSettings(DEFAULT_DRAFT, hasUnsavedChanges = true, onBack = { hasLeft = true })
        composeRule.onNodeWithContentDescription("Zurück").performClick()

        // Act
        composeRule.onNodeWithText("Weiter bearbeiten").performClick()

        // Assert
        composeRule.onNodeWithText("Änderungen verwerfen?").assertDoesNotExist()
        assertFalse(hasLeft)
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun `screenshot of the question before discarding changes`() {
        // Arrange
        showSettings(DEFAULT_DRAFT, hasUnsavedChanges = true)
        composeRule.onNodeWithContentDescription("Zurück").performClick()
        composeRule.waitForIdle()

        // Act and assert: the dialog is a window of its own, so the whole screen is captured.
        captureScreenRoboImage("$SCREENSHOT_FOLDER/settings-discard-question.png")
    }

    private fun showSettings(draft: SettingsDraft, hasUnsavedChanges: Boolean = false, onBack: () -> Unit = {}) {
        composeRule.setContent {
            AbendkasseTheme {
                SettingsScreen(
                    draft = draft,
                    performer = INVENTED_PROFILE.performer,
                    onChange = {},
                    onSave = {},
                    onEditProfile = {},
                    onBack = onBack,
                    hasUnsavedChanges = hasUnsavedChanges,
                )
            }
        }
    }
}
