package io.github.thomaswening.abendkasse.form

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.github.thomaswening.abendkasse.database.FormPart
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

private const val GENERATE_LABEL = "Rechnung erstellen"
private const val NUMBER_LABEL = "Rechnungsnummer"
private const val NEXT_LABEL = "Weiter"
private const val DONE_LABEL = "Übernehmen"
private const val PART_1_HEADING = "1 von 2: Auftritt"
private const val PART_2_HEADING = "2 von 2: Rechnung"
private const val CITY_LABEL = "Stadt des Veranstaltungsorts"
private const val CLIENT_LABEL = "Rechnung an (Firma oder Name)"
private const val QUESTION_TITLE = "Rechnung trotzdem erstellen?"

private const val VENUE_LABEL = "Veranstaltungsort"
private const val ITEM_LINE_LABEL = "Positionszeile auf der Rechnung"
private const val OMITS_GIG_DATA_HINT = "Die Zeile nennt nicht das Datum oder die Zeiten des Auftritts."

/** The known venue's item line, typed with other times than the time fields hold. */
private const val OTHER_TIMES_LINE =
    "DJ-Tätigkeit am 19.09.2026, von 23:07 Uhr bis 20.09.2026 um 01:05 Uhr, „Example Night“, Club Example, Hamburg"

private const val CHANGED_RATE_MESSAGE =
    "Halle Nord hat jetzt den Stundensatz 60,00 EUR. Dieser Entwurf rechnet weiter mit 50,00 EUR."

private const val LAST_FEE_MESSAGE = "Zuletzt für Club Example: 250,00 EUR. Stimmt das Honorar?"

private const val INVOICE_DATE_AHEAD_MESSAGE =
    "Das Rechnungsdatum liegt in der Zukunft. Du kannst die Rechnung ab dem 23.09.2026 erstellen."

private const val GIG_AHEAD_MESSAGE =
    "Der Auftritt liegt in der Zukunft. Du kannst die Rechnung ab dem 23.09.2026 erstellen."

private const val CHANGE_RECIPIENT = "E-Mail-Adresse ändern"
private const val ADD_RECIPIENT = "E-Mail-Adresse hinzufügen"
private const val RECIPIENT_LABEL = "E-Mail-Adresse"
private const val KEEP_RECIPIENT_LABEL = "E-Mail-Adresse für Example Events GmbH merken"
private const val NOT_AN_ADDRESS_MESSAGE = "Eine E-Mail-Adresse sieht so aus: name@beispiel.de."

private val FORM_WITH_CLIENT_EMAIL = COMPLETE_FORM.afterVenuePicked(CLUB_WITH_EMAIL)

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
    fun `a new venue asks for its city and client on a screen of its own`() {
        // Arrange
        showForm(EMPTY_FORM)
        composeRule.onNodeWithText(VENUE_LABEL).performTextInput("Keller Example")

        // Act
        composeRule.onNodeWithText("Stadt und Rechnungsadresse eingeben").performClick()

        // Assert
        composeRule.onNodeWithText(CLIENT_LABEL).assertExists()
        composeRule.onNodeWithText("Veranstaltung").assertDoesNotExist()
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `the next key of the keyboard leads from a new venue to its screen`() {
        // Arrange
        showForm(EMPTY_FORM)
        composeRule.onNodeWithText(VENUE_LABEL).performTextInput("Keller Example")

        // Act
        composeRule.onNodeWithText("Keller Example").performImeAction()

        // Assert
        composeRule.onNodeWithText(CITY_LABEL).assertExists()
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `part 1 shows the city and client of a new venue and offers to change them`() {
        // Arrange
        showForm(COMPLETE_FORM_WITH_NEW_CLIENT.afterNewVenueOpened())

        // Act
        composeRule.onNodeWithText(DONE_LABEL).performScrollTo().performClick()

        // Assert
        composeRule.onNodeWithText("Bremen · Rechnung an Keller Kultur e. V.").assertExists()
        composeRule.onNodeWithText("Stadt und Rechnungsadresse ändern").assertExists()
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `the screen for a new venue names an empty field and stays`() {
        // Arrange
        showForm(EMPTY_FORM.afterVenueTyped("Keller Example", KNOWN_VENUES).afterNewVenueOpened())

        // Act
        composeRule.onNodeWithText(DONE_LABEL).performClick()

        // Assert
        composeRule.onNodeWithText("Bitte gib die Stadt des Veranstaltungsorts ein.").assertExists()
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `back from the screen for a new venue leads to part 1`() {
        // Arrange
        val shown = showForm(COMPLETE_FORM_WITH_NEW_CLIENT.afterNewVenueOpened())

        // Act
        composeRule.onNodeWithContentDescription("Zurück").performClick()

        // Assert
        composeRule.onNodeWithText(PART_1_HEADING).assertExists()
        assertEquals(0, shown.backCount)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `Weiter names an empty field below it and stays on part 1`() {
        // Arrange
        showForm(EMPTY_FORM)

        // Act
        composeRule.onNodeWithText(NEXT_LABEL).performClick()

        // Assert
        composeRule.onNodeWithText("Bitte gib den Namen der Veranstaltung ein.").assertExists()
        composeRule.onNodeWithText(PART_1_HEADING).assertExists()
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `Weiter on a complete part 1 shows part 2`() {
        // Arrange
        showForm(COMPLETE_FORM)

        // Act
        composeRule.onNodeWithText(NEXT_LABEL).performClick()

        // Assert
        composeRule.onNodeWithText(PART_2_HEADING).assertExists()
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `back from part 2 shows part 1 with everything entered`() {
        // Arrange
        val shown = showForm(COMPLETE_FORM.at(FormPart.INVOICE))

        // Act
        composeRule.onNodeWithContentDescription("Zurück").performClick()

        // Assert
        composeRule.onNodeWithText("Club Example").assertExists()
        composeRule.onNodeWithText("Example Night").assertExists()
        assertEquals(0, shown.backCount)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016), [REQ-050](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-050) */
    @Test
    fun `Rechnung erstellen for a gig in the future leads to the refused date on part 1`() {
        // Arrange
        showForm(COMPLETE_FORM.afterGigDatePicked(TODAY.plusDays(3)).at(FormPart.INVOICE))

        // Act
        tapGenerate()

        // Assert
        composeRule.onNodeWithText(PART_1_HEADING).assertExists()
        composeRule.onNodeWithText(GIG_AHEAD_MESSAGE).assertExists()
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `an empty fee is named before a problem on part 1`() {
        // Arrange
        showForm(COMPLETE_FORM.afterGigDatePicked(TODAY.plusDays(3)).afterFeeTyped("").at(FormPart.INVOICE))

        // Act
        tapGenerate()

        // Assert
        composeRule.onNodeWithText("Bitte gib das Honorar ein.").assertExists()
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `one question lists every note with what it is about`() {
        // Arrange
        showForm(FORM_WITH_EVERY_NOTE.at(FormPart.INVOICE))

        // Act
        tapGenerate()

        // Assert
        composeRule.onNodeWithText(QUESTION_TITLE).assertExists()
        composeRule.onNodeWithText("• Die Straße „Am Markt“ hat keine Hausnummer.").assertExists()
        composeRule.onNodeWithText("• Stimmen Beginn und Ende? Der Auftritt dauert 23 Std.").assertExists()
        composeRule.onNodeWithText("• In der Positionszeile fehlt: 19.09.2026, 22:00, 21:00.").assertExists()
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016), [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `the question names a changed rate`() {
        // Arrange
        showForm(FORM_WITH_CHANGED_RATE.at(FormPart.INVOICE))

        // Act
        tapGenerate()

        // Assert
        composeRule.onNodeWithText("• $CHANGED_RATE_MESSAGE").assertExists()
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `Prüfen leads to the first field with a note`() {
        // Arrange
        showForm(FORM_WITH_EVERY_NOTE.at(FormPart.INVOICE))
        tapGenerate()

        // Act
        composeRule.onNodeWithText("Prüfen").performClick()

        // Assert
        composeRule.onNodeWithText("Am Markt").assertExists()
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `confirmed notes are not asked about a second time`() {
        // Arrange
        val shown = showForm(FORM_WITH_EVERY_NOTE.at(FormPart.INVOICE))
        tapGenerate()
        composeRule.onNodeWithText("Trotzdem erstellen").performClick()

        // Act
        tapGenerate()

        // Assert
        composeRule.onNodeWithText(QUESTION_TITLE).assertDoesNotExist()
        assertEquals(2, shown.generateCount)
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
        showForm(FORM_WITH_KNOWN_VENUE.at(FormPart.INVOICE))

        // Act
        composeRule.onNodeWithText(ITEM_LINE_LABEL).performTextReplacement("DJ-Set am 19.09.2026 von 23:00 Uhr bis 01:00 Uhr")

        // Assert
        composeRule.onNodeWithText("Nur für diese Rechnung geändert.").assertExists()
    }

    /** [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006), decided by Thomas on 19 December 2026 */
    @Test
    fun `an outdated item line says so below itself`() {
        // Act
        showForm(FORM_WITH_KNOWN_VENUE.afterItemLineEdited("DJ-Set in zwei Teilen").afterStartPicked(LocalTime.of(22, 0)).at(FormPart.INVOICE))

        // Assert
        composeRule.onNodeWithText("Die Zeile passt nicht mehr zu Datum, Zeiten oder Ort.").assertExists()
    }

    /** [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006), decided by Thomas on 19 December 2026 */
    @Test
    fun `an item line typed with other times says so below itself`() {
        // Arrange
        showForm(FORM_WITH_KNOWN_VENUE.at(FormPart.INVOICE))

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
        showForm(COMPLETE_FORM.afterInvoiceDatePicked(TODAY.plusDays(3)).at(FormPart.INVOICE))

        // Assert
        composeRule.onNodeWithText(INVOICE_DATE_AHEAD_MESSAGE).assertExists()
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `an invoice date never picked says that it follows the day while the gig lies in the future`() {
        // Act
        showForm(COMPLETE_FORM.afterGigDatePicked(TODAY.plusDays(3)).at(FormPart.INVOICE))

        // Assert
        composeRule.onNodeWithText("Wird auf den Tag gesetzt, an dem du die Rechnung erstellst.").assertExists()
    }

    /** [REQ-050](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-050), [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a gig in the future is not generated`() {
        // Arrange
        val shown = showForm(COMPLETE_FORM.afterGigDatePicked(TODAY.plusDays(3)).at(FormPart.INVOICE))

        // Act
        tapGenerate()

        // Assert
        assertEquals(0, shown.generateCount)
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `a changed rate names the new rate and the one of the draft`() {
        // Act
        showForm(FORM_WITH_CHANGED_RATE.at(FormPart.INVOICE))

        // Assert
        composeRule.onNodeWithText(CHANGED_RATE_MESSAGE).assertExists()
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `the new rate is taken over with one tap`() {
        // Arrange
        showForm(FORM_WITH_CHANGED_RATE.at(FormPart.INVOICE))

        // Act
        composeRule.onNodeWithText("60,00 EUR übernehmen").performScrollTo().performClick()

        // Assert
        composeRule.onNodeWithText("60,00").assertExists()
        composeRule.onNodeWithText(CHANGED_RATE_MESSAGE).assertDoesNotExist()
    }

    @Test
    fun `screenshot of part 1 empty`() {
        // Arrange
        showForm(EMPTY_FORM)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-1-empty.png")
    }

    @Test
    fun `screenshot of part 1 with a known venue`() {
        // Arrange
        showForm(FORM_WITH_KNOWN_VENUE)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-3-known-venue.png")
    }

    @Test
    @Config(qualifiers = "+night")
    fun `screenshot of part 1 with a known venue in dark mode`() {
        // Arrange
        showForm(FORM_WITH_KNOWN_VENUE)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-3-known-venue-dark.png")
    }

    @Test
    fun `screenshot of part 1 with a new venue`() {
        // Arrange
        showForm(COMPLETE_FORM_WITH_NEW_CLIENT)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-4-new-venue.png")
    }

    @Test
    fun `screenshot of part 1 with a new venue whose details are missing`() {
        // Arrange
        showForm(EMPTY_FORM.afterVenueTyped("Keller Example", KNOWN_VENUES))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-4b-new-venue-incomplete.png")
    }

    @Test
    fun `screenshot of the screen for a new venue`() {
        // Arrange
        showForm(COMPLETE_FORM_WITH_NEW_CLIENT.afterNewVenueOpened())

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-4c-new-venue-screen.png")
    }

    @Test
    fun `screenshot of part 2`() {
        // Arrange
        showForm(COMPLETE_FORM.at(FormPart.INVOICE))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-6b-part-2.png")
    }

    @Test
    @Config(qualifiers = "+night")
    fun `screenshot of part 2 in dark mode`() {
        // Arrange
        showForm(COMPLETE_FORM.at(FormPart.INVOICE))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-6b-part-2-dark.png")
    }

    @Test
    fun `screenshot of the empty fields of part 1 named after Weiter`() {
        // Arrange
        showForm(EMPTY_FORM.afterNextTapped(ISSUED_NUMBERS, TODAY))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-7-empty-fields.png")
    }

    @Test
    fun `screenshot of the empty fields of a new venue and a new client`() {
        // Arrange
        showForm(EMPTY_FORM.afterVenueTyped("Keller Example", KNOWN_VENUES).afterClientTyped("Keller Kultur e. V.", KNOWN_CLIENTS).afterNewVenueOpened().afterPartChecked())

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-8-new-venue-empty-fields.png")
    }

    @Test
    fun `screenshot of a gig in the future refused after Rechnung erstellen`() {
        // Arrange
        showForm(COMPLETE_FORM.afterGigDatePicked(TODAY.plusDays(1)).afterGenerateTapped())

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-9-future-gig-refused.png")
    }

    @Test
    fun `screenshot of a street without a number and a postal code refused`() {
        // Arrange
        showForm(FORM_WITH_EVERY_NOTE.afterClientAddressTyped(ClientAddressField.POSTAL_CODE, "2819").afterNewVenueOpened())

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-12c-notes-and-postal-code.png")
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun `screenshot of the question with several notes`() {
        // Arrange
        showForm(FORM_WITH_EVERY_NOTE.at(FormPart.INVOICE))

        // Act
        tapGenerate()
        composeRule.waitForIdle()

        // Assert
        captureScreenRoboImage("$SCREENSHOT_FOLDER/form-14-question.png")
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun `screenshot of the question about a changed rate and an item line`() {
        // Arrange
        showForm(FORM_WITH_CHANGED_RATE.afterItemLineEdited(OTHER_TIMES_LINE).at(FormPart.INVOICE))

        // Act
        tapGenerate()
        composeRule.waitForIdle()

        // Assert
        captureScreenRoboImage("$SCREENSHOT_FOLDER/form-14b-question-rate.png")
    }

    @Test
    fun `screenshot of a gig in the future, prepared as a draft`() {
        // Arrange
        showForm(COMPLETE_FORM.afterGigDatePicked(TODAY.plusDays(3)))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-15-gig-ahead.png")
    }

    @Test
    fun `screenshot of a venue's rate that changed since the draft began`() {
        // Arrange
        showForm(FORM_WITH_CHANGED_RATE.at(FormPart.INVOICE))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-16-changed-rate.png")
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
    fun `screenshot of an edited item line that no longer matches`() {
        // Arrange
        showForm(FORM_WITH_KNOWN_VENUE.afterItemLineEdited("DJ-Set in zwei Teilen").afterStartPicked(LocalTime.of(22, 0)).at(FormPart.INVOICE))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-5-item-line-outdated.png")
    }

    @Test
    fun `screenshot of an edited item line with other times than the fields`() {
        // Arrange
        showForm(FORM_WITH_KNOWN_VENUE.afterItemLineEdited(OTHER_TIMES_LINE).at(FormPart.INVOICE))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-6-item-line-other-times.png")
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `the button of a form with a problem does not generate`() {
        // Arrange
        val shown = showForm(EMPTY_FORM.at(FormPart.INVOICE))

        // Act
        tapGenerate()

        // Assert
        assertEquals(0, shown.generateCount)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `the button of a complete form generates`() {
        // Arrange
        val shown = showForm(COMPLETE_FORM.at(FormPart.INVOICE))

        // Act
        tapGenerate()

        // Assert
        assertEquals(1, shown.generateCount)
    }

    /** [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006) */
    @Test
    fun `a line that leaves out the gig data asks before generating`() {
        // Arrange
        val shown = showForm(COMPLETE_FORM.afterItemLineEdited(OTHER_TIMES_LINE).at(FormPart.INVOICE))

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
        val shown = showForm(COMPLETE_FORM.afterItemLineEdited(OTHER_TIMES_LINE).at(FormPart.INVOICE))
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
        val shown = showForm(COMPLETE_FORM.afterItemLineEdited(OTHER_TIMES_LINE).at(FormPart.INVOICE))
        tapGenerate()

        // Act
        composeRule.onNodeWithText("Prüfen").performClick()

        // Assert
        assertEquals(0, shown.generateCount)
    }

    /** [REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038) */
    @Test
    fun `the number field proposes the next free number`() {
        // Arrange
        showForm(EMPTY_FORM.at(FormPart.INVOICE))

        // Act
        val field = composeRule.onNodeWithText("2026-006")

        // Assert
        field.assertExists()
    }

    /** [REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038) */
    @Test
    fun `a number issued before is refused while typing`() {
        // Arrange
        showForm(EMPTY_FORM.at(FormPart.INVOICE))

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
        showForm(form.at(FormPart.INVOICE))

        // Assert
        composeRule.onNodeWithText("Honorar: 325,00 EUR für 6 Std. 30 Min.").assertExists()
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `the box to keep a changed rate starts unticked and can be ticked`() {
        // Arrange
        showForm(EMPTY_FORM.afterVenuePicked(HALLE_NORD).afterFeeTyped("60").at(FormPart.INVOICE))

        // Act
        composeRule.onNodeWithText("Stundensatz für Halle Nord merken").performScrollTo().performClick()

        // Assert
        composeRule.onNode(isToggleable()).assertIsOn()
    }

    @Test
    fun `screenshot of a fee that is no amount and a number of another year`() {
        // Arrange
        showForm(COMPLETE_FORM.afterFeeTyped("1.250").afterNumberTyped("2025-010").at(FormPart.INVOICE))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-10-amount-and-year.png")
    }

    @Test
    fun `screenshot of an hourly rate of zero and a number of the wrong form`() {
        // Arrange
        val form = COMPLETE_FORM.afterFeeKindChosen(FeeKind.HOURLY).afterFeeTyped("0").afterNumberTyped("2026-7")
        showForm(form.at(FormPart.INVOICE))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-11-rate-zero-and-form.png")
    }

    @Test
    fun `screenshot of an invoice date in the future`() {
        // Arrange
        showForm(COMPLETE_FORM.afterGigDatePicked(TODAY.plusDays(1)).afterInvoiceDatePicked(TODAY.plusDays(1)).at(FormPart.INVOICE))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-12-future-invoice-date.png")
    }

    @Test
    fun `screenshot of an invoice date before the gig date`() {
        // Arrange
        showForm(COMPLETE_FORM.afterInvoiceDatePicked(TODAY.minusDays(3)).at(FormPart.INVOICE))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-12b-invoice-date-before-gig.png")
    }

    @Test
    fun `screenshot of a venue's hourly rate changed for this gig`() {
        // Arrange
        val form = COMPLETE_HOURLY_FORM
            .afterEndPicked(LocalTime.of(5, 30))
            .afterFeeTyped("60")
        showForm(form.at(FormPart.INVOICE))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-13-hourly-rate.png")
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a fee typed before the venue shows what the venue got last`() {
        // Act
        showForm(FORM_WITH_FEE_TYPED_BEFORE_VENUE.at(FormPart.INVOICE))

        // Assert
        composeRule.onNodeWithText("300").assertExists()
        composeRule.onNodeWithText(LAST_FEE_MESSAGE).assertExists()
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `the note on the fee goes away when the fee is typed again`() {
        // Arrange
        showForm(FORM_WITH_FEE_TYPED_BEFORE_VENUE.at(FormPart.INVOICE))

        // Act
        composeRule.onNodeWithText("Honorar in EUR").performTextReplacement("310")

        // Assert
        composeRule.onNodeWithText(LAST_FEE_MESSAGE).assertDoesNotExist()
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015), [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `the question names the fee the venue got last`() {
        // Arrange
        showForm(FORM_WITH_FEE_TYPED_BEFORE_VENUE.at(FormPart.INVOICE))

        // Act
        tapGenerate()

        // Assert
        composeRule.onNodeWithText("• $LAST_FEE_MESSAGE").assertExists()
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015), [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a flat fee typed before a venue with a rate shows the venue's rate`() {
        // Act
        showForm(COMPLETE_FORM.afterVenuePicked(HALLE_NORD).at(FormPart.INVOICE))

        // Assert
        composeRule.onNodeWithText("Stundensatz für Halle Nord: 50,00 EUR. Stimmt das Honorar?").assertExists()
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a pre-filled flat fee says where it comes from`() {
        // Act
        showForm(EMPTY_FORM.afterVenuePicked(CLUB_WITH_LAST_INVOICE).at(FormPart.INVOICE))

        // Assert
        composeRule.onNodeWithText("Wie auf der letzten Rechnung für diesen Ort.").assertExists()
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `the screen for a new venue says how an email address looks`() {
        // Arrange
        showForm(COMPLETE_FORM_WITH_NEW_CLIENT.afterClientEmailTyped("buchhaltung@club").afterNewVenueOpened())

        // Act
        composeRule.onNodeWithText(DONE_LABEL).performScrollTo().performClick()

        // Assert
        composeRule.onNodeWithText("Eine E-Mail-Adresse sieht so aus: name@beispiel.de.").assertExists()
    }

    @Test
    fun `screenshot of a new client's email address`() {
        // Arrange
        showForm(COMPLETE_FORM_WITH_NEW_CLIENT.afterClientEmailTyped("buchhaltung@example.org").afterNewVenueOpened())

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-17-client-email.png")
    }

    @Test
    fun `screenshot of an email address refused`() {
        // Arrange
        showForm(COMPLETE_FORM_WITH_NEW_CLIENT.afterClientEmailTyped("buchhaltung@club").afterNewVenueOpened())
        composeRule.onNodeWithText(DONE_LABEL).performScrollTo().performClick()

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-17b-client-email-refused.png")
    }

    @Test
    fun `screenshot of a fee pre-filled from the last invoice`() {
        // Arrange
        showForm(FORM_WITH_KNOWN_VENUE.afterVenuePicked(CLUB_WITH_LAST_INVOICE).at(FormPart.INVOICE))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-18-prefilled-fee.png")
    }

    @Test
    fun `screenshot of a fee typed before the venue`() {
        // Arrange
        showForm(FORM_WITH_FEE_TYPED_BEFORE_VENUE.at(FormPart.INVOICE))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-18b-fee-typed-before-venue.png")
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun `screenshot of the question about a fee typed before the venue`() {
        // Arrange
        showForm(FORM_WITH_FEE_TYPED_BEFORE_VENUE.at(FormPart.INVOICE))

        // Act
        tapGenerate()
        composeRule.waitForIdle()

        // Assert
        captureScreenRoboImage("$SCREENSHOT_FOLDER/form-18c-question-fee.png")
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `part 1 shows the address of a known venue's client`() {
        // Act
        showForm(FORM_WITH_CLIENT_EMAIL)

        // Assert
        composeRule.onNodeWithText("E-Mail: buchhaltung@example.com").assertExists()
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `part 1 says when a known venue's client has no address`() {
        // Act
        showForm(COMPLETE_FORM)

        // Assert
        composeRule.onNodeWithText("Keine E-Mail-Adresse").assertExists()
        composeRule.onNodeWithContentDescription(ADD_RECIPIENT).assertExists()
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `an address entered on part 1 replaces the client's and offers to keep it`() {
        // Arrange
        showForm(FORM_WITH_CLIENT_EMAIL)

        // Act
        enterRecipient("kasse@example.org")

        // Assert
        composeRule.onNodeWithText("E-Mail: kasse@example.org").assertExists()
        composeRule.onNodeWithText("Gespeichert ist buchhaltung@example.com.").assertExists()
        composeRule.onNodeWithText(KEEP_RECIPIENT_LABEL).assertExists()
        composeRule.onNode(isToggleable()).assertIsOff()
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `the box to keep an address can be ticked`() {
        // Arrange
        showForm(FORM_WITH_OWN_RECIPIENT)

        // Act
        composeRule.onNodeWithText(KEEP_RECIPIENT_LABEL).performClick()

        // Assert
        composeRule.onNode(isToggleable()).assertIsOn()
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `an emptied address offers to remove the client's too`() {
        // Arrange
        showForm(FORM_WITH_CLIENT_EMAIL)

        // Act
        enterRecipient("")

        // Assert
        composeRule.onNodeWithText("Keine E-Mail-Adresse").assertExists()
        composeRule.onNodeWithText("E-Mail-Adresse auch bei Example Events GmbH löschen").assertExists()
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `an address that cannot be one is refused in the dialog`() {
        // Arrange
        showForm(FORM_WITH_CLIENT_EMAIL)

        // Act
        enterRecipient("kasse@club")

        // Assert
        composeRule.onNodeWithText(NOT_AN_ADDRESS_MESSAGE).assertExists()
        composeRule.onNodeWithText("E-Mail: buchhaltung@example.com").assertExists()
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `cancelling the dialog leaves the client's address`() {
        // Arrange
        showForm(FORM_WITH_CLIENT_EMAIL)
        composeRule.onNodeWithContentDescription(CHANGE_RECIPIENT).performClick()
        composeRule.onNodeWithText(RECIPIENT_LABEL).performTextReplacement("kasse@example.org")

        // Act
        composeRule.onNodeWithText("Abbrechen").performClick()

        // Assert
        composeRule.onNodeWithText("E-Mail: buchhaltung@example.com").assertExists()
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `a new venue of a known client shows the client's address on its screen`() {
        // Arrange
        val newVenue = COMPLETE_FORM.afterVenueTyped("Keller Example", KNOWN_VENUES).afterClientPicked(EXAMPLE_EVENTS_WITH_EMAIL)

        // Act
        showForm(newVenue.afterNewVenueOpened())

        // Assert
        composeRule.onNodeWithText("E-Mail: buchhaltung@example.com").assertExists()
        composeRule.onNodeWithContentDescription(CHANGE_RECIPIENT).assertExists()
    }

    @Test
    fun `screenshot of a known venue's email address`() {
        // Arrange
        showForm(FORM_WITH_CLIENT_EMAIL)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-19-recipient.png")
    }

    @Test
    fun `screenshot of a known venue without an email address`() {
        // Arrange
        showForm(COMPLETE_FORM)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-19b-no-recipient.png")
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun `screenshot of the dialog refusing an email address`() {
        // Arrange
        showForm(FORM_WITH_CLIENT_EMAIL)

        // Act
        enterRecipient("kasse@club")
        composeRule.waitForIdle()

        // Assert
        captureScreenRoboImage("$SCREENSHOT_FOLDER/form-19c-recipient-refused.png")
    }

    @Test
    fun `screenshot of an email address entered for the invoice`() {
        // Arrange
        showForm(FORM_WITH_OWN_RECIPIENT)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-19d-own-recipient.png")
    }

    @Test
    fun `screenshot of an email address emptied for the invoice`() {
        // Arrange
        showForm(FORM_WITH_OWN_RECIPIENT.afterRecipientEntered(""))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-19e-emptied-recipient.png")
    }

    @Test
    fun `screenshot of a new venue of a known client`() {
        // Arrange
        val newVenue = COMPLETE_FORM.afterVenueTyped("Keller Example", KNOWN_VENUES).afterVenueCityTyped("Bremen")
        showForm(newVenue.afterClientPicked(EXAMPLE_EVENTS_WITH_EMAIL).afterNewVenueOpened())

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-19f-new-venue-known-client.png")
    }

    /** Opens the dialog for the recipient, replaces its address with [address] and taps "Übernehmen". */
    private fun enterRecipient(address: String) {
        composeRule.onNodeWithContentDescription(CHANGE_RECIPIENT).performClick()
        composeRule.onNodeWithText(RECIPIENT_LABEL).performTextReplacement(address)
        composeRule.onNodeWithText(DONE_LABEL).performClick()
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
