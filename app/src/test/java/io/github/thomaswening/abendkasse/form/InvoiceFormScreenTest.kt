package io.github.thomaswening.abendkasse.form

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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

/** Taller still, for the form with a message below many of its fields. */
private const val TALLER_SCREEN = "+h1400dp"

/** For a new venue and a new client with a message below each of their fields. */
private const val TALLEST_SCREEN = "+h1900dp"

private const val GENERATE_LABEL = "Rechnung erstellen"
private const val NUMBER_LABEL = "Rechnungsnummer"
private const val QUESTION_TITLE = "Rechnung trotzdem erstellen?"

private const val VENUE_LABEL = "Veranstaltungsort"
private const val ITEM_LINE_LABEL = "Positionszeile auf der Rechnung"
private const val OMITS_GIG_DATA_HINT = "Die Zeile nennt nicht das Datum oder die Zeiten aus den Feldern darüber."

/** The known venue's item line, typed with other times than the time fields hold. */
private const val OTHER_TIMES_LINE =
    "DJ-Tätigkeit am 19.09.2026, von 23:07 Uhr bis 20.09.2026 um 01:05 Uhr, „Example Night“, Club Example, Hamburg"

/** A draft at 50,00 EUR an hour for a venue whose rate is 60,00 EUR by now. */
private val FORM_WITH_CHANGED_RATE =
    COMPLETE_FORM.afterVenuePicked(HALLE_NORD).copy(venue = VenueChoice.Known(HALLE_NORD.copy(hourlyRateCents = 6_000)))

private const val CHANGED_RATE_MESSAGE =
    "Halle Nord hat jetzt den Stundensatz 60,00 EUR. Dieser Entwurf rechnet weiter mit 50,00 EUR."

private const val INVOICE_DATE_AHEAD_MESSAGE =
    "Das Rechnungsdatum liegt in der Zukunft. Du kannst die Rechnung ab dem 23.09.2026 erstellen."

private const val GIG_AHEAD_MESSAGE =
    "Der Auftritt liegt in der Zukunft. Du kannst die Rechnung ab dem 23.09.2026 erstellen."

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

    /** [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051) */
    @Test
    fun `back from a changed form leaves without a question`() {
        // Arrange
        val shown = showForm(EMPTY_FORM)
        composeRule.onNodeWithText(VENUE_LABEL).performTextInput("Keller Example")

        // Act
        composeRule.onNodeWithContentDescription("Zurück").performClick()

        // Assert
        assertEquals(1, shown.backCount)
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

    /** [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052) */
    @Test
    fun `an empty form offers nothing to delete`() {
        // Act
        showForm(EMPTY_FORM)

        // Assert
        composeRule.onNodeWithContentDescription("Entwurf löschen").assertDoesNotExist()
    }

    /** [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052) */
    @Test
    fun `the bin of a form with an entry deletes the draft`() {
        // Arrange
        val shown = showForm(FORM_WITH_KNOWN_VENUE)

        // Act
        composeRule.onNodeWithContentDescription("Entwurf löschen").performClick()

        // Assert
        assertEquals(1, shown.deleteCount)
    }

    /** [REQ-050](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-050) */
    @Test
    fun `a gig in the future says from which day on the invoice can be generated`() {
        // Act
        showForm(COMPLETE_FORM.afterGigDatePicked(TODAY.plusDays(3)))

        // Assert
        composeRule.onNodeWithText(GIG_AHEAD_MESSAGE).assertExists()
    }

    /** [REQ-050](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-050), [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `an invoice date in the future says from which day on the invoice can be generated`() {
        // Act
        showForm(COMPLETE_FORM.afterInvoiceDatePicked(TODAY.plusDays(3)))

        // Assert
        composeRule.onNodeWithText(INVOICE_DATE_AHEAD_MESSAGE).assertExists()
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `an invoice date never picked says that it follows the day while the gig lies in the future`() {
        // Act
        showForm(COMPLETE_FORM.afterGigDatePicked(TODAY.plusDays(3)))

        // Assert
        composeRule.onNodeWithText("Wird auf den Tag gesetzt, an dem du die Rechnung erstellst.").assertExists()
    }

    /** [REQ-050](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-050), [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a gig in the future is not generated`() {
        // Arrange
        val shown = showForm(COMPLETE_FORM.afterGigDatePicked(TODAY.plusDays(3)))

        // Act
        tapGenerate()

        // Assert
        assertEquals(0, shown.generateCount)
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `a changed rate names the new rate and the one of the draft`() {
        // Act
        showForm(FORM_WITH_CHANGED_RATE)

        // Assert
        composeRule.onNodeWithText(CHANGED_RATE_MESSAGE).assertExists()
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `the new rate is taken over with one tap`() {
        // Arrange
        showForm(FORM_WITH_CHANGED_RATE)

        // Act
        composeRule.onNodeWithText("60,00 EUR übernehmen").performScrollTo().performClick()

        // Assert
        composeRule.onNodeWithText("60,00").assertExists()
        composeRule.onNodeWithText(CHANGED_RATE_MESSAGE).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = TALL_SCREEN)
    fun `screenshot of a gig in the future, prepared as a draft`() {
        // Arrange
        showForm(COMPLETE_FORM.afterGigDatePicked(TODAY.plusDays(3)))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-15-gig-ahead.png")
    }

    @Test
    @Config(qualifiers = TALLER_SCREEN)
    fun `screenshot of a venue's rate that changed since the draft began`() {
        // Arrange
        showForm(FORM_WITH_CHANGED_RATE)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-16-changed-rate.png")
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

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `the button names an empty field below it`() {
        // Arrange
        showForm(EMPTY_FORM)

        // Act
        tapGenerate()

        // Assert
        composeRule.onNodeWithText("Bitte gib den Namen der Veranstaltung ein.").assertExists()
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `the button of a form with a problem does not generate`() {
        // Arrange
        val shown = showForm(EMPTY_FORM)

        // Act
        tapGenerate()

        // Assert
        assertEquals(0, shown.generateCount)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `the button of a complete form generates`() {
        // Arrange
        val shown = showForm(COMPLETE_FORM)

        // Act
        tapGenerate()

        // Assert
        assertEquals(1, shown.generateCount)
    }

    /** [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006) */
    @Test
    fun `a line that leaves out the gig data asks before generating`() {
        // Arrange
        val shown = showForm(COMPLETE_FORM.afterItemLineEdited(OTHER_TIMES_LINE))

        // Act
        tapGenerate()

        // Assert
        composeRule.onNodeWithText(QUESTION_TITLE).assertExists()
        assertEquals(0, shown.generateCount)
    }

    /** [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006) */
    @Test
    fun `generating anyway after the question generates`() {
        // Arrange
        val shown = showForm(COMPLETE_FORM.afterItemLineEdited(OTHER_TIMES_LINE))
        tapGenerate()

        // Act
        composeRule.onNodeWithText("Trotzdem erstellen").performClick()

        // Assert
        assertEquals(1, shown.generateCount)
    }

    /** [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006) */
    @Test
    fun `checking the line after the question does not generate`() {
        // Arrange
        val shown = showForm(COMPLETE_FORM.afterItemLineEdited(OTHER_TIMES_LINE))
        tapGenerate()

        // Act
        composeRule.onNodeWithText("Zeile prüfen").performClick()

        // Assert
        assertEquals(0, shown.generateCount)
    }

    /** [REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038) */
    @Test
    fun `the number field proposes the next free number`() {
        // Arrange
        showForm(EMPTY_FORM)

        // Act
        val field = composeRule.onNodeWithText("2026-006")

        // Assert
        field.assertExists()
    }

    /** [REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038) */
    @Test
    fun `a number issued before is refused while typing`() {
        // Arrange
        showForm(EMPTY_FORM)

        // Act
        composeRule.onNodeWithText(NUMBER_LABEL).performScrollTo().performTextReplacement("2026-003")

        // Assert
        composeRule.onNodeWithText("Die Nummer 2026-003 ist schon vergeben. Frei ist zum Beispiel 2026-006.").assertExists()
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `an hourly rate shows the calculated fee`() {
        // Arrange
        val form = EMPTY_FORM.afterVenuePicked(HALLE_NORD).afterStartPicked(LocalTime.of(23, 0)).afterEndPicked(LocalTime.of(5, 30))

        // Act
        showForm(form)

        // Assert
        composeRule.onNodeWithText("Honorar: 325,00 EUR für 6 Std. 30 Min.").assertExists()
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `the box to keep a changed rate starts unticked and can be ticked`() {
        // Arrange
        showForm(EMPTY_FORM.afterVenuePicked(HALLE_NORD).afterFeeTyped("60"))

        // Act
        composeRule.onNodeWithText("Stundensatz für Halle Nord merken").performScrollTo().performClick()

        // Assert
        composeRule.onNode(isToggleable()).assertIsOn()
    }

    @Test
    @Config(qualifiers = TALLER_SCREEN)
    fun `screenshot of the empty fields named after tapping the button`() {
        // Arrange
        showForm(EMPTY_FORM.afterGenerateTapped())

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-7-empty-fields.png")
    }

    @Test
    @Config(qualifiers = TALLEST_SCREEN)
    fun `screenshot of the empty fields of a new venue and a new client`() {
        // Arrange
        val form = COMPLETE_FORM
            .afterVenueTyped("Keller Example", KNOWN_VENUES)
            .afterClientTyped("Keller Kultur e. V.", KNOWN_CLIENTS)
            .afterGenerateTapped()
        showForm(form)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-8-new-venue-empty-fields.png")
    }

    @Test
    @Config(qualifiers = TALLER_SCREEN)
    fun `screenshot of a gig in the future, a fee of zero and a number issued before`() {
        // Arrange
        val form = COMPLETE_FORM
            .afterGigDatePicked(TODAY.plusDays(1))
            .afterFeeTyped("0")
            .afterNumberTyped("2026-003")
            .afterGenerateTapped()
        showForm(form)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-9-future-zero-issued.png")
    }

    @Test
    @Config(qualifiers = TALLER_SCREEN)
    fun `screenshot of a fee that is no amount and a number of another year`() {
        // Arrange
        showForm(COMPLETE_FORM.afterFeeTyped("1.250").afterNumberTyped("2025-010"))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-10-amount-and-year.png")
    }

    @Test
    @Config(qualifiers = TALLER_SCREEN)
    fun `screenshot of an hourly rate of zero and a number of the wrong form`() {
        // Arrange
        val form = COMPLETE_FORM.afterFeeKindChosen(FeeKind.HOURLY).afterFeeTyped("0").afterNumberTyped("2026-7")
        showForm(form)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-11-rate-zero-and-form.png")
    }

    @Test
    @Config(qualifiers = TALLER_SCREEN)
    fun `screenshot of an invoice date in the future`() {
        // Arrange
        showForm(COMPLETE_FORM.afterGigDatePicked(TODAY.plusDays(1)).afterInvoiceDatePicked(TODAY.plusDays(1)))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-12-future-invoice-date.png")
    }

    @Test
    @Config(qualifiers = TALLEST_SCREEN)
    fun `screenshot of the notes for a street without a number and a long gig, and a postal code refused`() {
        // Arrange
        val form = COMPLETE_FORM_WITH_NEW_CLIENT
            .afterClientAddressTyped(ClientAddressField.STREET, "Am Markt")
            .afterClientAddressTyped(ClientAddressField.POSTAL_CODE, "2819")
            .afterStartPicked(LocalTime.of(22, 0))
            .afterEndPicked(LocalTime.of(21, 0))
        showForm(form)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-12c-notes-and-postal-code.png")
    }

    @Test
    @Config(qualifiers = TALLER_SCREEN)
    fun `screenshot of an invoice date before the gig date`() {
        // Arrange
        showForm(COMPLETE_FORM.afterInvoiceDatePicked(TODAY.minusDays(3)))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-12b-invoice-date-before-gig.png")
    }

    @Test
    @Config(qualifiers = TALLER_SCREEN)
    fun `screenshot of a venue's hourly rate changed for this gig`() {
        // Arrange
        val form = COMPLETE_FORM
            .afterVenuePicked(HALLE_NORD)
            .afterEndPicked(LocalTime.of(5, 30))
            .afterFeeTyped("60")
        showForm(form)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-13-hourly-rate.png")
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun `screenshot of the question before generating with a line that leaves out the gig data`() {
        // Arrange
        showForm(COMPLETE_FORM.afterItemLineEdited(OTHER_TIMES_LINE))

        // Act
        tapGenerate()

        // Assert
        captureScreenRoboImage("$SCREENSHOT_FOLDER/form-14-item-line-question.png")
    }

    private fun tapGenerate() {
        composeRule.onNodeWithText(GENERATE_LABEL).performScrollTo().performClick()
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
                    issuedNumbers = ISSUED_NUMBERS,
                    today = TODAY,
                    onChange = { changed -> state = changed },
                    onGenerate = { shown.generateCount += 1 },
                    onBack = { shown.backCount += 1 },
                    onDelete = { shown.deleteCount += 1 }.takeIf { state.hasEntries },
                )
            }
        }
        return shown
    }

    /** How often the shown form was left, how often its draft was deleted, and how often it passed its checks and asked to generate. */
    private class ShownForm {
        var backCount = 0
        var deleteCount = 0
        var generateCount = 0
    }
}
