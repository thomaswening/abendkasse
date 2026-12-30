package io.github.thomaswening.abendkasse.setup

import androidx.compose.ui.test.assertAll
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.thomaswening.abendkasse.components.SystemBack
import io.github.thomaswening.abendkasse.components.createAppComposeRule
import io.github.thomaswening.abendkasse.components.isTallEnoughToTap
import io.github.thomaswening.abendkasse.invoice.INVENTED_PERFORMER
import io.github.thomaswening.abendkasse.invoice.Performer
import io.github.thomaswening.abendkasse.shell.AbendkasseTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Where CI collects the screenshots for the pull request's demo report. */
private const val SCREENSHOT_FOLDER = "build/outputs/roborazzi"

private const val MISSING_TAX_NUMBER_MESSAGE =
    "Bitte gib eine Steuernummer, USt-IdNr. oder Kleinunternehmer-Identifikationsnummer an. Ohne sie darf keine Rechnung erstellt werden."

private val COMPLETE_DRAFT = PerformerDraft.of(INVENTED_PERFORMER)
private val DRAFT_WITHOUT_TAX_NUMBER = COMPLETE_DRAFT.with(PerformerField.TAX_NUMBER, "")

/**
 * Tests of the setup's screen, on a simulated Pixel 7 without a phone ([REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046)). The screenshot
 * tests save pictures of every step for the pull request's demo report. They compare nothing.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel7)
class SetupScreenTest {

    @get:Rule
    val composeRule = createAppComposeRule()

    private val systemBack = SystemBack()

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046), [REQ-005](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-005) (i) */
    @Test
    fun `Weiter without a tax number shows why below the field`() {
        // Arrange
        showSetup(SetupState(draft = DRAFT_WITHOUT_TAX_NUMBER, step = SetupStep.TAX_NUMBER))

        // Act
        composeRule.onNodeWithText("Weiter").performClick()

        // Assert
        composeRule.onNodeWithText(MISSING_TAX_NUMBER_MESSAGE).assertExists()
    }

    /** [REQ-005](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-005) (i) */
    @Test
    fun `the tax step offers the small-business ID`() {
        // Act
        showSetup(SetupState(step = SetupStep.TAX_NUMBER))

        // Assert
        composeRule.onNodeWithText("Kleinunternehmer-Identifikationsnummer").assertExists()
    }

    /** [REQ-005](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-005) (i) */
    @Test
    fun `the tax step does not offer the personal tax ID`() {
        // Act
        showSetup(SetupState(step = SetupStep.TAX_NUMBER))

        // Assert
        composeRule.onNodeWithText("Steuer-ID").assertDoesNotExist()
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046), [REQ-010](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-010) */
    @Test
    fun `Fertig on the last step hands over the performer`() {
        // Arrange
        val finished = mutableListOf<Performer>()
        showSetup(SetupState(draft = COMPLETE_DRAFT, step = SetupStep.BANK_ACCOUNT), onDone = { performer -> finished += performer })

        // Act
        composeRule.onNodeWithText("Fertig").performClick()

        // Assert
        assertEquals(listOf(INVENTED_PERFORMER), finished)
    }

    @Test
    fun `screenshot of step 1, name and address, empty`() {
        // Arrange
        showSetup(SetupState())

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/setup-1-name-and-address.png")
    }

    @Test
    fun `screenshot of step 1 after Weiter with nothing filled in`() {
        // Arrange
        showSetup(SetupState())

        // Act
        composeRule.onNodeWithText("Weiter").performClick()

        // Assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/setup-1-name-and-address-missing.png")
    }

    @Test
    fun `screenshot of step 2, contact`() {
        // Arrange
        showSetup(SetupState(draft = COMPLETE_DRAFT, step = SetupStep.CONTACT))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/setup-2-contact.png")
    }

    @Test
    fun `screenshot of step 3, tax number`() {
        // Arrange
        showSetup(SetupState(draft = COMPLETE_DRAFT, step = SetupStep.TAX_NUMBER))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/setup-3-tax-number.png")
    }

    @Test
    fun `screenshot of step 3 after Weiter without a tax number`() {
        // Arrange
        showSetup(SetupState(draft = DRAFT_WITHOUT_TAX_NUMBER, step = SetupStep.TAX_NUMBER))

        // Act
        composeRule.onNodeWithText("Weiter").performClick()

        // Assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/setup-3-tax-number-missing.png")
    }

    @Test
    fun `every choice of the tax number's kind is tall enough to tap`() {
        // Act
        showSetup(SetupState(step = SetupStep.TAX_NUMBER))

        // Assert
        composeRule.onAllNodes(isSelectable()).assertAll(isTallEnoughToTap())
    }

    @Test
    fun `every choice of the account holder label is tall enough to tap`() {
        // Act
        showSetup(SetupState(step = SetupStep.BANK_ACCOUNT))

        // Assert
        composeRule.onAllNodes(isSelectable()).assertAll(isTallEnoughToTap())
    }

    @Test
    fun `screenshot of step 4, bank details`() {
        // Arrange
        showSetup(SetupState(draft = COMPLETE_DRAFT, step = SetupStep.BANK_ACCOUNT))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/setup-4-bank-account.png")
    }

    @Test
    @Config(qualifiers = "+night")
    fun `screenshot of step 3 without a tax number in dark mode`() {
        // Arrange
        showSetup(SetupState(draft = DRAFT_WITHOUT_TAX_NUMBER, step = SetupStep.TAX_NUMBER))

        // Act
        composeRule.onNodeWithText("Weiter").performClick()

        // Assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/setup-3-tax-number-missing-dark.png")
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `a postal code of four digits shows the expected form below the field`() {
        // Arrange
        showSetup(SetupState(draft = COMPLETE_DRAFT.with(PerformerField.POSTAL_CODE, "2009")))

        // Act
        composeRule.onNodeWithText("Weiter").performClick()

        // Assert
        composeRule.onNodeWithText("Die Postleitzahl hat fünf Ziffern.").assertExists()
    }

    /** [REQ-018](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-018) */
    @Test
    fun `the bank step offers the neutral account holder label`() {
        // Act
        showSetup(SetupState(draft = COMPLETE_DRAFT, step = SetupStep.BANK_ACCOUNT))

        // Assert
        composeRule.onNodeWithText("Kontoinhaber*in").assertExists()
    }

    @Test
    fun `screenshot of step 1 with a postal code of four digits`() {
        // Arrange
        showSetup(SetupState(draft = COMPLETE_DRAFT.with(PerformerField.POSTAL_CODE, "2009")))
        composeRule.onNodeWithText("Weiter").performClick()

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/setup-1-postal-code-malformed.png")
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `on first start the first step offers the import`() {
        // Act
        showSetup(SetupState(), onImport = {})

        // Assert
        composeRule.onNodeWithText("Daten aus Datei übernehmen").assertExists()
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `the import button starts the import`() {
        // Arrange
        var importCount = 0
        showSetup(SetupState(), onImport = { importCount += 1 })

        // Act
        composeRule.onNodeWithText("Daten aus Datei übernehmen").performClick()

        // Assert
        assertEquals(1, importCount)
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `the later steps offer no import`() {
        // Act
        showSetup(SetupState(step = SetupStep.CONTACT), onImport = {})

        // Assert
        composeRule.onNodeWithText("Daten aus Datei übernehmen").assertDoesNotExist()
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `editing the profile offers no import`() {
        // Act
        showSetup(SetupState.editing(INVENTED_PERFORMER))

        // Assert
        composeRule.onNodeWithText("Daten aus Datei übernehmen").assertDoesNotExist()
    }

    @Test
    fun `screenshot of step 1 on first start, with the import`() {
        // Arrange
        showSetup(SetupState(), onImport = {})

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/setup-1-first-start-with-import.png")
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `back returns to the step before with what was typed`() {
        // Arrange
        showSetup(SetupState(draft = COMPLETE_DRAFT))
        composeRule.onNodeWithText(INVENTED_PERFORMER.name).performTextReplacement("Kim Example")
        composeRule.onNodeWithText("Weiter").performClick()

        // Act
        pressBack()

        // Assert
        composeRule.onNodeWithText("Kim Example").assertExists()
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `back on the first step of the first start leaves abendkasse to Android`() {
        // Act
        showSetup(SetupState())

        // Assert
        composeRule.runOnIdle { assertFalse(systemBack.isHandled) }
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `back from a changed profile asks before it discards the changes`() {
        // Arrange
        var leaveCount = 0
        showSetup(SetupState.editing(INVENTED_PERFORMER), onLeave = { leaveCount += 1 })
        composeRule.onNodeWithText(INVENTED_PERFORMER.name).performTextReplacement("Kim Example")

        // Act
        pressBack()

        // Assert
        composeRule.onNodeWithText("Änderungen verwerfen?").assertExists()
        assertEquals(0, leaveCount)
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `Verwerfen leaves the changed profile`() {
        // Arrange
        var leaveCount = 0
        showSetup(SetupState.editing(INVENTED_PERFORMER), onLeave = { leaveCount += 1 })
        composeRule.onNodeWithText(INVENTED_PERFORMER.name).performTextReplacement("Kim Example")
        pressBack()

        // Act
        composeRule.onNodeWithText("Verwerfen").performClick()

        // Assert
        assertEquals(1, leaveCount)
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `back from an unchanged profile leaves without a question`() {
        // Arrange
        var leaveCount = 0
        showSetup(SetupState.editing(INVENTED_PERFORMER), onLeave = { leaveCount += 1 })

        // Act
        pressBack()

        // Assert
        assertEquals(1, leaveCount)
    }

    private fun pressBack() {
        composeRule.runOnIdle { systemBack.press() }
        composeRule.waitForIdle()
    }

    private fun showSetup(initialState: SetupState, onDone: (Performer) -> Unit = {}, onImport: (() -> Unit)? = null, onLeave: (() -> Unit)? = null) {
        composeRule.setContent {
            systemBack.Connect {
                AbendkasseTheme {
                    SetupScreen(onDone = onDone, initialState = initialState, onImport = onImport, onLeave = onLeave)
                }
            }
        }
    }
}
