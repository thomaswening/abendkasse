package io.github.thomaswening.abendkasse.form

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.github.thomaswening.abendkasse.shell.AbendkasseTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalTime

/** Where CI collects the screenshots for the pull request's demo report. */
private const val SCREENSHOT_FOLDER = "build/outputs/roborazzi"

/** A screen tall enough to show the whole form in one screenshot. */
private const val TALL_SCREEN = "+h1050dp"

private const val VENUE_LABEL = "Veranstaltungsort"
private const val ITEM_LINE_LABEL = "Positionszeile auf der Rechnung"
private const val OMITS_GIG_DATA_HINT = "Die Zeile nennt nicht das Datum oder die Zeiten aus den Feldern darüber."

/** The known venue's item line, typed with other times than the time fields hold. */
private const val OTHER_TIMES_LINE =
    "DJ-Tätigkeit am 19.09.2026, von 23:07 Uhr bis 20.09.2026 um 01:05 Uhr, „Example Night“, Club Example, Hamburg"

private val FORM_WITH_KNOWN_VENUE = EMPTY_FORM
    .afterVenuePicked(CLUB_EXAMPLE)
    .afterEventNameTyped("Example Night")
    .afterGigDatePicked(TODAY.minusDays(1))
    .afterStartPicked(LocalTime.of(23, 0))
    .afterEndPicked(LocalTime.of(1, 0))

/**
 * Tests of the invoice form's screen, on a simulated Pixel 7 without a phone
 * ([REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)).
 * The screenshot tests save pictures for the pull request's demo report. They compare nothing.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel7)
class InvoiceFormScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `tapping the venue field lists the known venues without typing`() {
        // Arrange
        showForm(EMPTY_FORM)

        // Act
        composeRule.onNodeWithText(VENUE_LABEL).performClick()

        // Assert
        composeRule.onNodeWithText("Halle Nord").assertExists()
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `picking a known venue shows its city and client`() {
        // Arrange
        showForm(EMPTY_FORM)
        composeRule.onNodeWithText(VENUE_LABEL).performClick()

        // Act
        composeRule.onNodeWithText("Halle Nord").performClick()

        // Assert
        composeRule.onNodeWithText("Hamburg · Rechnung an Nord Booking UG").assertExists()
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `a new venue asks for its city and client in the same form`() {
        // Arrange
        showForm(EMPTY_FORM)

        // Act
        composeRule.onNodeWithText(VENUE_LABEL).performTextInput("Keller Example")

        // Assert
        composeRule.onNodeWithText("Rechnung an (Firma oder Name)").assertExists()
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `a known venue asks for no client`() {
        // Act
        showForm(FORM_WITH_KNOWN_VENUE)

        // Assert
        composeRule.onNodeWithText("Rechnung an (Firma oder Name)").assertDoesNotExist()
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014), [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006) */
    @Test
    fun `the item line can be changed by typing into it`() {
        // Arrange
        showForm(FORM_WITH_KNOWN_VENUE)

        // Act
        composeRule.onNodeWithText(ITEM_LINE_LABEL).performTextReplacement("DJ-Set am 19.09.2026 von 23:00 Uhr bis 01:00 Uhr")

        // Assert
        composeRule.onNodeWithText("Nur für diese Rechnung geändert.").assertExists()
    }

    /** [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006), decided by Thomas on 19 December 2026 */
    @Test
    fun `an outdated item line says so below itself`() {
        // Act
        showForm(FORM_WITH_KNOWN_VENUE.afterItemLineEdited("DJ-Set in zwei Teilen").afterStartPicked(LocalTime.of(22, 0)))

        // Assert
        composeRule.onNodeWithText("Die Zeile passt nicht mehr zu Datum, Zeiten oder Ort.").assertExists()
    }

    /** [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006), decided by Thomas on 19 December 2026 */
    @Test
    fun `an item line typed with other times says so below itself`() {
        // Arrange
        showForm(FORM_WITH_KNOWN_VENUE)

        // Act
        composeRule.onNodeWithText(ITEM_LINE_LABEL).performTextReplacement(OTHER_TIMES_LINE)

        // Assert
        composeRule.onNodeWithText(OMITS_GIG_DATA_HINT).assertExists()
    }

    @Test
    fun `back from a changed form asks before discarding it`() {
        // Arrange
        showForm(EMPTY_FORM)
        composeRule.onNodeWithText(VENUE_LABEL).performTextInput("Keller Example")

        // Act
        composeRule.onNodeWithContentDescription("Zurück").performClick()

        // Assert
        composeRule.onNodeWithText("Rechnung verwerfen?").assertExists()
    }

    @Test
    fun `back from an untouched form leaves at once`() {
        // Arrange
        val shown = showForm(EMPTY_FORM)

        // Act
        composeRule.onNodeWithContentDescription("Zurück").performClick()

        // Assert
        assertEquals(1, shown.backCount)
    }

    @Test
    @Config(qualifiers = TALL_SCREEN)
    fun `screenshot of the empty form`() {
        // Arrange
        showForm(EMPTY_FORM)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-1-empty.png")
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun `screenshot of the known venues after tapping the venue field`() {
        // Arrange
        showForm(EMPTY_FORM)

        // Act
        composeRule.onNodeWithText(VENUE_LABEL).performClick()
        composeRule.waitForIdle()

        // Assert
        captureScreenRoboImage("$SCREENSHOT_FOLDER/form-2-venue-list.png")
    }

    @Test
    @Config(qualifiers = TALL_SCREEN)
    fun `screenshot of the form with a known venue`() {
        // Arrange
        showForm(FORM_WITH_KNOWN_VENUE)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-3-known-venue.png")
    }

    @Test
    @Config(qualifiers = TALL_SCREEN)
    fun `screenshot of the form with a new venue and a new client`() {
        // Arrange
        val form = EMPTY_FORM
            .afterVenueTyped("Keller Example", KNOWN_VENUES)
            .afterVenueCityTyped("Bremen")
            .afterClientTyped("Keller Kultur e. V.", KNOWN_CLIENTS)
            .afterClientAddressTyped(ClientAddressField.STREET, "Kellerweg 1")
            .afterClientAddressTyped(ClientAddressField.POSTAL_CODE, "28195")
            .afterClientAddressTyped(ClientAddressField.CITY, "Bremen")
            .afterEventNameTyped("Example Night")
        showForm(form)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-4-new-venue.png")
    }

    @Test
    @Config(qualifiers = TALL_SCREEN)
    fun `screenshot of an edited item line that no longer matches`() {
        // Arrange
        showForm(FORM_WITH_KNOWN_VENUE.afterItemLineEdited("DJ-Set in zwei Teilen").afterStartPicked(LocalTime.of(22, 0)))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-5-item-line-outdated.png")
    }

    @Test
    @Config(qualifiers = TALL_SCREEN)
    fun `screenshot of an edited item line with other times than the fields`() {
        // Arrange
        showForm(FORM_WITH_KNOWN_VENUE.afterItemLineEdited(OTHER_TIMES_LINE))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-6-item-line-other-times.png")
    }

    @Test
    @Config(qualifiers = "$TALL_SCREEN-night")
    fun `screenshot of the form with a known venue in dark mode`() {
        // Arrange
        showForm(FORM_WITH_KNOWN_VENUE)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-3-known-venue-dark.png")
    }

    /** Shows the form, which keeps its own state as the app does, starting from [initial]. */
    private fun showForm(initial: InvoiceFormState): ShownForm {
        val shown = ShownForm()
        composeRule.setContent {
            var state by remember { mutableStateOf(initial) }
            AbendkasseTheme {
                InvoiceFormScreen(
                    state = state,
                    knownVenues = KNOWN_VENUES,
                    knownClients = KNOWN_CLIENTS,
                    onChange = { changed -> state = changed },
                    onBack = { shown.backCount += 1 },
                    hasUnsavedChanges = state != initial,
                )
            }
        }
        return shown
    }

    /** How often the shown form was left. */
    private class ShownForm {
        var backCount = 0
    }
}
