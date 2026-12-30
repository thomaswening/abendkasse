package io.github.thomaswening.abendkasse.settings

import androidx.compose.ui.test.assertAll
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.thomaswening.abendkasse.components.createAppComposeRule
import io.github.thomaswening.abendkasse.components.isTallEnoughToTap
import io.github.thomaswening.abendkasse.invoice.INVENTED_PROFILE
import io.github.thomaswening.abendkasse.shell.AbendkasseTheme
import org.junit.Assert.assertEquals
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
private const val TALL_SCREEN = "w411dp-h2280dp"

/** Taller still, because large text wraps the labels. */
private const val LARGE_TEXT_SCREEN = "w411dp-h3160dp"
private const val LARGE_FONT_SCALE = 1.5f

/** What the delete question says happens to the counter (REQ-042). */
private const val COUNTER_CONSEQUENCE =
    "Danach beginnt der Zähler wieder bei 001 und kann eine Nummer vorschlagen, die eine Rechnung schon hat."

/** The delete question's hint at setting the counter by hand (REQ-042, REQ-038). */
private const val OWN_NUMBER_HINT =
    "Trag auf der nächsten Rechnung die richtige Nummer ein, dann zählt abendkasse von dort weiter."

/** The note on tax advice and responsibility, as Thomas approved it (REQ-032). */
private const val NO_TAX_ADVICE =
    "abendkasse ist keine Steuerberatung. Du bist selbst dafür verantwortlich, dass deine Rechnungen stimmen."

private val DEFAULT_DRAFT = SettingsDraft.of(INVENTED_PROFILE)
private val OWN_PATTERN_WITHOUT_NUMBER = DEFAULT_DRAFT.copy(fileNameChoice = FileNameChoice.OWN, fileNamePattern = "{Datum}_{Veranstaltungsort}")

/** Tests of the settings screen, on a simulated phone without a phone. The screenshot tests compare nothing. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel7)
class SettingsScreenTest {

    @get:Rule
    val composeRule = createAppComposeRule()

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
    fun `every file-name choice is tall enough to tap`() {
        // Act
        showSettings(DEFAULT_DRAFT)

        // Assert
        composeRule.onAllNodes(isSelectable()).assertAll(isTallEnoughToTap())
    }

    @Test
    fun `every switch is tall enough to tap`() {
        // Act
        showSettings(DEFAULT_DRAFT)

        // Assert
        composeRule.onAllNodes(isToggleable()).assertAll(isTallEnoughToTap())
    }

    @Test
    @Config(qualifiers = LARGE_TEXT_SCREEN, fontScale = LARGE_FONT_SCALE)
    fun `screenshot of the settings with large text`() {
        // Arrange
        showSettings(DEFAULT_DRAFT)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/settings-large-text.png")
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

    /** [REQ-032](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-032) */
    @Test
    fun `the settings say that abendkasse is no tax advice and who is responsible`() {
        // Act
        showSettings(DEFAULT_DRAFT)

        // Assert
        composeRule.onNodeWithText(NO_TAX_ADVICE).performScrollTo().assertExists()
    }

    /** [REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025) */
    @Test
    fun `the settings offer the export`() {
        // Act
        showSettings(DEFAULT_DRAFT)

        // Assert
        composeRule.onNodeWithText("Daten exportieren").performScrollTo().assertExists()
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `the settings offer the import`() {
        // Act
        showSettings(DEFAULT_DRAFT)

        // Assert
        composeRule.onNodeWithText("Daten aus Datei übernehmen").performScrollTo().assertExists()
    }

    /** [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042) */
    @Test
    fun `deleting all data asks first and names the consequence for the counter`() {
        // Arrange
        showSettings(DEFAULT_DRAFT)

        // Act
        composeRule.onNodeWithText("Alle Daten löschen").performScrollTo().performClick()

        // Assert
        composeRule.onNodeWithText(COUNTER_CONSEQUENCE, substring = true).assertExists()
    }

    /** [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042) */
    @Test
    fun `the delete question says how to set the counter by hand`() {
        // Arrange
        showSettings(DEFAULT_DRAFT)

        // Act
        composeRule.onNodeWithText("Alle Daten löschen").performScrollTo().performClick()

        // Assert
        composeRule.onNodeWithText(OWN_NUMBER_HINT, substring = true).assertExists()
    }

    /** [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042) */
    @Test
    fun `confirming the delete question deletes all data`() {
        // Arrange
        var deletionCount = 0
        showSettings(DEFAULT_DRAFT, onDeleteAll = { deletionCount++ })
        composeRule.onNodeWithText("Alle Daten löschen").performScrollTo().performClick()

        // Act
        composeRule.onNodeWithText("Löschen").performClick()

        // Assert
        assertEquals(1, deletionCount)
    }

    /** [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042) */
    @Test
    fun `cancelling the delete question deletes nothing`() {
        // Arrange
        var deletionCount = 0
        showSettings(DEFAULT_DRAFT, onDeleteAll = { deletionCount++ })
        composeRule.onNodeWithText("Alle Daten löschen").performScrollTo().performClick()

        // Act
        composeRule.onNodeWithText("Abbrechen").performClick()

        // Assert
        composeRule.onNodeWithText("Alle Daten löschen?").assertDoesNotExist()
        assertEquals(0, deletionCount)
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun `screenshot of the question before deleting all data`() {
        // Arrange
        showSettings(DEFAULT_DRAFT)
        composeRule.onNodeWithText("Alle Daten löschen").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Act and assert: the dialog is a window of its own, so the whole screen is captured.
        captureScreenRoboImage("$SCREENSHOT_FOLDER/settings-delete-all-question.png")
    }

    private fun showSettings(
        draft: SettingsDraft,
        hasUnsavedChanges: Boolean = false,
        onBack: () -> Unit = {},
        onDeleteAll: () -> Unit = {},
    ) {
        composeRule.setContent {
            AbendkasseTheme {
                SettingsScreen(
                    draft = draft,
                    performer = INVENTED_PROFILE.performer,
                    onChange = {},
                    onSave = {},
                    onEditProfile = {},
                    onOpenVenues = {},
                    onOpenClients = {},
                    onBack = onBack,
                    hasUnsavedChanges = hasUnsavedChanges,
                    dataActions = DataActions(onExport = {}, onImport = {}, onDeleteAll = onDeleteAll),
                )
            }
        }
    }
}
