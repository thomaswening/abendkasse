package io.github.thomaswening.abendkasse.form

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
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
import io.github.thomaswening.abendkasse.components.createAppComposeRule
import io.github.thomaswening.abendkasse.database.FormPart
import io.github.thomaswening.abendkasse.database.KnownClient
import io.github.thomaswening.abendkasse.database.STORED_FLAT_INVOICE
import io.github.thomaswening.abendkasse.database.forVenue
import io.github.thomaswening.abendkasse.database.toClient
import io.github.thomaswening.abendkasse.invoice.Fee
import io.github.thomaswening.abendkasse.invoice.ItemLineTemplate
import io.github.thomaswening.abendkasse.shell.AbendkasseTheme
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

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

private const val LAST_FEE_MESSAGE = "Zuletzt 250,00 EUR (05.09.2026, Example Night). Stimmt das Honorar?"

private const val INVOICE_DATE_AHEAD_MESSAGE =
    "Das Rechnungsdatum liegt in der Zukunft. Du kannst die Rechnung ab dem 23.09.2026 erstellen."

private const val GIG_AHEAD_MESSAGE =
    "Der Auftritt liegt in der Zukunft. Du kannst die Rechnung ab dem 23.09.2026 erstellen."

private const val EDIT_CLIENT_LABEL = "Gespeicherte Anschrift oder E-Mail ändern"
private const val STORED_VENUE_MESSAGE = "„Stadthalle“ in Kiel gibt es schon. Ergänze den Stadtteil, zum Beispiel Kiel-Süd."

/** The screen for a new venue, filled in with the name and city of [STADTHALLE_KIEL]. */
private val SECOND_STADTHALLE_IN_KIEL = COMPLETE_FORM_WITH_NEW_CLIENT
    .afterVenueTyped("Stadthalle", REMEMBERED_WITH_ONE_STADTHALLE)
    .afterNamesakeStarted(REMEMBERED_WITH_ONE_STADTHALLE)
    .afterVenueCityTyped("Kiel", REMEMBERED_WITH_ONE_STADTHALLE)

private val FORM_WITH_CLIENT_EMAIL = COMPLETE_FORM.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED_WITH_EMAIL)
private val NEW_CLIENT_WITH_EMAIL = COMPLETE_FORM_WITH_NEW_CLIENT.afterClientEmailTyped("kasse@example.org")

/** What abendkasse remembers after a New Year's Eve at double the usual fee. */
private val REMEMBERED_AFTER_SPECIAL_NIGHT = REMEMBERED.copy(
    pastInvoices = listOf(
        CLUB_NIGHT.copy(eventName = "Silvesterparty", gigDate = LocalDate.of(2025, 12, 31), fee = Fee.Flat(cents = 50_000)),
        CLUB_NIGHT,
    ),
)

private val NEW_VENUE_OF_KNOWN_CLIENT = COMPLETE_FORM
    .afterVenueTyped("Keller Example", REMEMBERED)
    .afterVenueCityTyped("Bremen", REMEMBERED)
    .afterClientPicked(EXAMPLE_EVENTS_WITH_EMAIL, REMEMBERED)

private val FORM_WITH_KNOWN_VENUE = EMPTY_FORM
    .afterVenuePicked(CLUB_EXAMPLE, REMEMBERED)
    .afterEventNameTyped("Example Night")
    .afterGigDatePicked(TODAY.minusDays(1))
    .afterStartPicked(LocalTime.of(23, 0))
    .afterEndPicked(LocalTime.of(1, 0))

/** The form that corrects the invented invoice 2026-002 of 21 September 2026 ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)). */
private val CORRECTION_FORM = STORED_FLAT_INVOICE.forVenue(CLUB_EXAMPLE.id).toClient(EXAMPLE_EVENTS.id)
    .toCorrectionForm(ItemLineTemplate.DEFAULT, REMEMBERED, TODAY)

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
    val composeRule = createAppComposeRule()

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
    fun `picking a stored venue shows its city and fills in its last client`() {
        // Arrange
        showForm(EMPTY_FORM)
        composeRule.onNodeWithText(VENUE_LABEL).performClick()

        // Act
        composeRule.onNodeWithText("Halle Nord").performClick()

        // Assert
        composeRule.onNodeWithText("Hamburg").assertExists()
        composeRule.onNodeWithText("Nord Booking UG").assertExists()
        composeRule.onNodeWithText("Hafenstraße 3, 20457 Hamburg").assertExists()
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
        showForm(COMPLETE_FORM_WITH_NEW_CLIENT.afterDetailsOpened())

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
        showForm(EMPTY_FORM.afterVenueTyped("Keller Example", REMEMBERED).afterDetailsOpened())

        // Act
        composeRule.onNodeWithText(DONE_LABEL).performClick()

        // Assert
        composeRule.onNodeWithText("Bitte gib die Stadt des Veranstaltungsorts ein.").assertExists()
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `back from the screen for a new venue leads to part 1`() {
        // Arrange
        val shown = showForm(COMPLETE_FORM_WITH_NEW_CLIENT.afterDetailsOpened())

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
        showForm(EMPTY_FORM.afterVenueTyped("Keller Example", REMEMBERED))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-4b-new-venue-incomplete.png")
    }

    @Test
    fun `screenshot of the screen for a new venue`() {
        // Arrange
        showForm(COMPLETE_FORM_WITH_NEW_CLIENT.afterDetailsOpened())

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
        showForm(EMPTY_FORM.afterVenueTyped("Keller Example", REMEMBERED).afterClientTyped("Keller Kultur e. V.", REMEMBERED).afterDetailsOpened().afterPartChecked())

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
        showForm(FORM_WITH_EVERY_NOTE.afterClientAddressTyped(ClientAddressField.POSTAL_CODE, "2819").afterDetailsOpened())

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

    @Test
    fun `screenshot of a gig in the future, prepared as a draft`() {
        // Arrange
        showForm(COMPLETE_FORM.afterGigDatePicked(TODAY.plusDays(3)))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-15-gig-ahead.png")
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
    fun `a suggested hourly rate shows the calculated fee and which gig the rate is from`() {
        // Arrange
        val form = EMPTY_FORM.afterVenuePicked(HALLE_NORD, REMEMBERED).afterStartPicked(LocalTime.of(23, 0)).afterEndPicked(LocalTime.of(5, 30))

        // Act
        showForm(form.at(FormPart.INVOICE))

        // Assert
        composeRule.onNodeWithText("Honorar: 325,00 EUR für 6 Std. 30 Min.\nWie am 29.08.2026, Hafenrave").assertExists()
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
    fun `screenshot of a suggested hourly rate changed for this gig`() {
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
    fun `a fee typed before the venue shows what was charged last`() {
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
    fun `the question names the fee charged last`() {
        // Arrange
        showForm(FORM_WITH_FEE_TYPED_BEFORE_VENUE.at(FormPart.INVOICE))

        // Act
        tapGenerate()

        // Assert
        composeRule.onNodeWithText("• $LAST_FEE_MESSAGE").assertExists()
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015), [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a flat fee typed before a venue charged by the hour shows the rate charged last`() {
        // Act
        showForm(COMPLETE_FORM.afterVenuePicked(BAR_EXAMPLE, REMEMBERED).afterFeeTyped("300").afterVenuePicked(HALLE_NORD, REMEMBERED).at(FormPart.INVOICE))

        // Assert
        composeRule.onNodeWithText("Zuletzt 50,00 EUR pro Stunde (29.08.2026, Hafenrave). Stimmt das Honorar?").assertExists()
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a suggested flat fee says which gig it comes from`() {
        // Act
        showForm(EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED_WITH_EVERY_SWITCH).at(FormPart.INVOICE))

        // Assert
        composeRule.onNodeWithText("Wie am 05.09.2026, Example Night").assertExists()
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `the screen for a new venue says how an email address looks`() {
        // Arrange
        showForm(COMPLETE_FORM_WITH_NEW_CLIENT.afterClientEmailTyped("buchhaltung@club").afterDetailsOpened())

        // Act
        composeRule.onNodeWithText(DONE_LABEL).performScrollTo().performClick()

        // Assert
        composeRule.onNodeWithText("Eine E-Mail-Adresse sieht so aus: name@beispiel.de.").assertExists()
    }

    @Test
    fun `screenshot of a new client's email address`() {
        // Arrange
        showForm(COMPLETE_FORM_WITH_NEW_CLIENT.afterClientEmailTyped("buchhaltung@example.org").afterDetailsOpened())

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-17-client-email.png")
    }

    @Test
    fun `screenshot of an email address refused`() {
        // Arrange
        showForm(COMPLETE_FORM_WITH_NEW_CLIENT.afterClientEmailTyped("buchhaltung@club").afterDetailsOpened())
        composeRule.onNodeWithText(DONE_LABEL).performScrollTo().performClick()

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-17b-client-email-refused.png")
    }

    @Test
    fun `screenshot of a fee pre-filled from the last invoice`() {
        // Arrange
        showForm(FORM_WITH_KNOWN_VENUE.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED_WITH_EVERY_SWITCH).at(FormPart.INVOICE))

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
    fun `part 1 shows the address of the client of a stored venue`() {
        // Act
        showForm(FORM_WITH_CLIENT_EMAIL)

        // Assert
        composeRule.onNodeWithText("E-Mail: buchhaltung@example.com").assertExists()
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `part 1 says when the client of a stored venue has no address`() {
        // Act
        showForm(COMPLETE_FORM)

        // Assert
        composeRule.onNodeWithText("Keine E-Mail-Adresse").assertExists()
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `part 1 shows the address typed for a new venue's new client`() {
        // Act
        showForm(NEW_CLIENT_WITH_EMAIL)

        // Assert
        composeRule.onNodeWithText("E-Mail: kasse@example.org").assertExists()
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `part 1 says when a new venue's new client has no address`() {
        // Act
        showForm(COMPLETE_FORM_WITH_NEW_CLIENT)

        // Assert
        composeRule.onNodeWithText("Keine E-Mail-Adresse").assertExists()
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `part 1 shows the address of a new venue's known client`() {
        // Act
        showForm(NEW_VENUE_OF_KNOWN_CLIENT)

        // Assert
        composeRule.onNodeWithText("E-Mail: buchhaltung@example.com").assertExists()
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `part 1 says nothing about an address while a new venue's details are missing`() {
        // Act
        showForm(EMPTY_FORM.afterVenueTyped("Keller Example", REMEMBERED))

        // Assert
        composeRule.onNodeWithText("Keine E-Mail-Adresse").assertDoesNotExist()
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `part 1 says nothing about an address before a venue is entered`() {
        // Act
        showForm(EMPTY_FORM)

        // Assert
        composeRule.onNodeWithText("Keine E-Mail-Adresse").assertDoesNotExist()
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `a new venue's screen shows the address of its known client`() {
        // Act
        showForm(NEW_VENUE_OF_KNOWN_CLIENT.afterDetailsOpened())

        // Assert
        composeRule.onNodeWithText("E-Mail: buchhaltung@example.com").assertExists()
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `a new venue's screen offers no field for the address of its known client`() {
        // Act
        showForm(NEW_VENUE_OF_KNOWN_CLIENT.afterDetailsOpened())

        // Assert
        composeRule.onNodeWithText("E-Mail für Rechnungen (freiwillig)").assertDoesNotExist()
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

    @Test
    fun `screenshot of a new venue with the email address of its new client`() {
        // Arrange
        showForm(NEW_CLIENT_WITH_EMAIL)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-19c-new-venue-recipient.png")
    }

    @Test
    fun `screenshot of a new venue of a known client`() {
        // Arrange
        showForm(NEW_VENUE_OF_KNOWN_CLIENT.afterDetailsOpened())

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-19d-new-venue-known-client.png")
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `the client of a stored venue can be changed to another stored one from the list`() {
        // Arrange
        showForm(COMPLETE_FORM)
        composeRule.onNodeWithText("Example Events GmbH").performClick()

        // Act
        composeRule.onNodeWithText("Nord Booking UG").performClick()

        // Assert
        composeRule.onNodeWithText("Hafenstraße 3, 20457 Hamburg").assertExists()
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `a new client of a stored venue asks for the address on a screen of its own`() {
        // Arrange
        showForm(COMPLETE_FORM)
        composeRule.onNodeWithText("Example Events GmbH").performTextReplacement("Keller Kultur e. V.")

        // Act
        composeRule.onNodeWithText("Anschrift eingeben").performScrollTo().performClick()

        // Assert
        composeRule.onNodeWithText("Neue Rechnungsadresse").assertExists()
        composeRule.onNodeWithText(CITY_LABEL).assertDoesNotExist()
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `part 1 shows the address of a new client of a stored venue and offers to change it`() {
        // Arrange
        showForm(COMPLETE_FORM_WITH_OTHER_CLIENT.afterDetailsOpened())

        // Act
        composeRule.onNodeWithText(DONE_LABEL).performScrollTo().performClick()

        // Assert
        composeRule.onNodeWithText("Kellerweg 1, 28195 Bremen").assertExists()
        composeRule.onNodeWithText("Anschrift ändern").assertExists()
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a stored venue without an invoice names the missing client after Weiter`() {
        // Arrange
        showForm(EMPTY_FORM.afterVenuePicked(BAR_EXAMPLE, REMEMBERED))

        // Act
        composeRule.onNodeWithText(NEXT_LABEL).performScrollTo().performClick()

        // Assert
        composeRule.onNodeWithText("Bitte gib an, an wen die Rechnung geht.").assertExists()
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a fee suggested from another venue names that venue`() {
        // Arrange
        val form = COMPLETE_FORM.afterFeeTyped("").afterVenuePicked(BAR_EXAMPLE, REMEMBERED).afterClientPicked(EXAMPLE_EVENTS, REMEMBERED)

        // Act
        showForm(form.at(FormPart.INVOICE))

        // Assert
        composeRule.onNodeWithText("Wie am 05.09.2026, Example Night, Club Example").assertExists()
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a suggested fee the performer changes no longer says where it comes from`() {
        // Arrange
        showForm(EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED).at(FormPart.INVOICE))

        // Act
        composeRule.onNodeWithText("Honorar in EUR").performTextReplacement("300")

        // Assert
        composeRule.onNodeWithText("Wie am 05.09.2026, Example Night").assertDoesNotExist()
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun `screenshot of the clients offered for a stored venue`() {
        // Arrange
        showForm(FORM_WITH_CLIENT_EMAIL, REMEMBERED_WITH_EMAIL)

        // Act
        composeRule.onNodeWithText("Example Events GmbH").performClick()
        composeRule.waitForIdle()

        // Assert
        captureScreenRoboImage("$SCREENSHOT_FOLDER/form-20-client-list.png")
    }

    @Test
    fun `screenshot of another stored client chosen for this invoice`() {
        // Arrange
        showForm(COMPLETE_FORM.afterClientPicked(NORD_BOOKING, REMEMBERED))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-20b-other-client.png")
    }

    @Test
    fun `screenshot of a new client whose address is missing`() {
        // Arrange
        showForm(COMPLETE_FORM.afterClientTyped("Keller Kultur e. V.", REMEMBERED))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-20c-new-client-incomplete.png")
    }

    @Test
    fun `screenshot of the screen for a new client of a stored venue`() {
        // Arrange
        showForm(COMPLETE_FORM_WITH_OTHER_CLIENT.afterClientEmailTyped("kasse@example.org").afterDetailsOpened())

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-20d-new-client-screen.png")
    }

    @Test
    fun `screenshot of a stored venue with a new client`() {
        // Arrange
        showForm(COMPLETE_FORM_WITH_OTHER_CLIENT.afterClientEmailTyped("kasse@example.org"))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-20e-new-client.png")
    }

    @Test
    fun `screenshot of a fee suggested from a special night`() {
        // Arrange
        val form = EMPTY_FORM.afterVenuePicked(CLUB_EXAMPLE, REMEMBERED_AFTER_SPECIAL_NIGHT).afterEventNameTyped("Example Night")
        showForm(form.afterStartPicked(LocalTime.of(23, 0)).afterEndPicked(LocalTime.of(4, 0)).at(FormPart.INVOICE))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-21-special-night.png")
    }

    @Test
    fun `screenshot of a fee suggested from another venue`() {
        // Arrange
        val form = COMPLETE_FORM.afterFeeTyped("").afterVenuePicked(BAR_EXAMPLE, REMEMBERED).afterClientPicked(EXAMPLE_EVENTS, REMEMBERED)
        showForm(form.at(FormPart.INVOICE))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-21b-other-venue.png")
    }

    @Test
    fun `screenshot of a suggested hourly rate`() {
        // Arrange
        showForm(COMPLETE_HOURLY_FORM.at(FormPart.INVOICE))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-21c-hourly-rate.png")
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `the stored client's button asks for its editor`() {
        // Arrange
        val shown = showForm(FORM_WITH_KNOWN_VENUE)

        // Act
        composeRule.onNodeWithText(EDIT_CLIENT_LABEL).performScrollTo().performClick()

        // Assert
        assertEquals(EXAMPLE_EVENTS, shown.editedClient)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `a new client has no stored details to change`() {
        // Act
        showForm(COMPLETE_FORM_WITH_OTHER_CLIENT)

        // Assert
        composeRule.onNodeWithText(EDIT_CLIENT_LABEL).assertDoesNotExist()
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `the list of a stored name ends with a new venue of that name`() {
        // Arrange
        showForm(EMPTY_FORM, REMEMBERED_WITH_ONE_STADTHALLE)
        composeRule.onNodeWithText(VENUE_LABEL).performTextInput("Stadthalle")

        // Act
        composeRule.onNodeWithText("„Stadthalle“ neu anlegen").performClick()

        // Assert
        composeRule.onNodeWithText(CITY_LABEL).assertExists()
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `Weiter asks to pick one of several venues with the typed name`() {
        // Arrange
        showForm(FORM_WITH_KNOWN_VENUE.afterVenueTyped("Stadthalle", REMEMBERED_WITH_TWO_STADTHALLEN), REMEMBERED_WITH_TWO_STADTHALLEN)

        // Act
        composeRule.onNodeWithText(NEXT_LABEL).performScrollTo().performClick()

        // Assert
        composeRule.onNodeWithText("Diesen Namen gibt es mehrmals. Bitte wähle den Ort aus der Liste.").assertExists()
        composeRule.onNodeWithText(PART_1_HEADING).assertExists()
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `the screen for a new venue refuses the name and city of a stored one`() {
        // Arrange
        showForm(SECOND_STADTHALLE_IN_KIEL, REMEMBERED_WITH_ONE_STADTHALLE)

        // Act
        composeRule.onNodeWithText(DONE_LABEL).performScrollTo().performClick()

        // Assert
        composeRule.onNodeWithText(STORED_VENUE_MESSAGE).assertExists()
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun `screenshot of two venues with the same name in the list`() {
        // Arrange
        showForm(EMPTY_FORM, REMEMBERED_WITH_TWO_STADTHALLEN)
        composeRule.onNodeWithText(VENUE_LABEL).performTextInput("Stadthalle")
        composeRule.waitForIdle()

        // Act and assert
        captureScreenRoboImage("$SCREENSHOT_FOLDER/form-22-same-name.png")
    }

    @Test
    fun `screenshot of a new venue refused because it is stored already`() {
        // Arrange
        showForm(SECOND_STADTHALLE_IN_KIEL, REMEMBERED_WITH_ONE_STADTHALLE)
        composeRule.onNodeWithText(DONE_LABEL).performScrollTo().performClick()

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-23-venue-stored-already.png")
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a correction is named after its invoice and offers both numbers`() {
        // Act
        showForm(CORRECTION_FORM.at(FormPart.INVOICE))

        // Assert
        composeRule.onNodeWithText("2026-002 korrigieren").assertExists()
        composeRule.onNodeWithText("2026-002 behalten").assertIsSelected()
        composeRule.onNodeWithText("Neue Nummer: 2026-006").assertIsNotSelected()
        composeRule.onNodeWithText("Ich habe 2026-002 schon verschickt", substring = true).assertIsOn()
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `without the tick a correction says that the invoice looks like any other`() {
        // Arrange
        showForm(CORRECTION_FORM.at(FormPart.INVOICE))

        // Act
        composeRule.onNodeWithText("Ich habe 2026-002 schon verschickt", substring = true).performScrollTo().performClick()

        // Assert
        composeRule.onNodeWithText("Die Rechnung sieht aus wie jede andere.", substring = true).assertExists()
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `under the next number a correction asks for no tick and warns of no saved file`() {
        // Arrange
        showForm(CORRECTION_FORM.at(FormPart.INVOICE))

        // Act
        composeRule.onNodeWithText("Neue Nummer: 2026-006").performScrollTo().performClick()

        // Assert
        composeRule.onNodeWithText("2026-002 bleibt in der Liste.", substring = true).assertExists()
        composeRule.onNodeWithText("schon verschickt", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("kann abendkasse nicht ersetzen", substring = true).assertDoesNotExist()
    }

    @Test
    fun `screenshot of a correction that keeps its number`() {
        // Arrange
        showForm(CORRECTION_FORM.at(FormPart.INVOICE))
        composeRule.onNodeWithText("Korrigierte Rechnung erstellen").performScrollTo()

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/correction-same-number.png")
    }

    @Test
    @Config(qualifiers = "+night")
    fun `screenshot of a correction that keeps its number in dark mode`() {
        // Arrange
        showForm(CORRECTION_FORM.at(FormPart.INVOICE))
        composeRule.onNodeWithText("Korrigierte Rechnung erstellen").performScrollTo()

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/correction-same-number-dark.png")
    }

    @Test
    fun `screenshot of a correction under the next number`() {
        // Arrange
        showForm(CORRECTION_FORM.at(FormPart.INVOICE).afterNumberKept(false))
        composeRule.onNodeWithText("Korrigierte Rechnung erstellen").performScrollTo()

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/correction-new-number.png")
    }

    @Test
    fun `screenshot of the first part of a correction`() {
        // Arrange
        showForm(CORRECTION_FORM)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/correction-part-1.png")
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039), [REQ-021](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-021) */
    @Test
    fun `a correction that keeps its number asks to keep the PDF of a version already sent`() {
        // Act
        showForm(CORRECTION_FORM.at(FormPart.INVOICE))

        // Assert
        composeRule.onNodeWithText("Hast du sie schon verschickt, bewahre sie acht Jahre lang auf", substring = true).assertExists()
    }

    private fun tapGenerate() {
        composeRule.onNodeWithText(GENERATE_LABEL).performScrollTo().performClick()
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016), [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006) */
    @Test
    fun `an empty item line is refused with a message below it`() {
        // Arrange
        val shown = showForm(FORM_WITH_KNOWN_VENUE.at(FormPart.INVOICE).afterItemLineEdited(""))

        // Act
        tapGenerate()

        // Assert
        composeRule.onNodeWithText("Bitte gib die Positionszeile ein.", substring = true, useUnmergedTree = true).assertExists()
        assertEquals(0, shown.generateCount)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016), [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a rate that gives no fee says so below the rate`() {
        // Arrange
        val form = COMPLETE_HOURLY_FORM.afterGigDatePicked(LocalDate.of(2026, 3, 29))
            .afterStartPicked(LocalTime.of(2, 30)).afterEndPicked(LocalTime.of(3, 0))

        // Act
        showForm(form.at(FormPart.INVOICE))

        // Assert
        composeRule.onNodeWithText("ergeben kein Honorar über 0,00 EUR", substring = true, useUnmergedTree = true).assertExists()
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `an invoice generated after midnight has the new day as its date`() {
        // Arrange
        val shown = showForm(COMPLETE_FORM.at(FormPart.INVOICE), currentDay = { TODAY.plusDays(1) })

        // Act
        tapGenerate()

        // Assert
        assertEquals(TODAY.plusDays(1), shown.generated?.invoiceDate)
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053), [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `a number typed for the old year is refused when the notes are confirmed in the new year`() {
        // Arrange
        var day = TODAY
        val shown = showForm(FORM_WITH_EVERY_NOTE.at(FormPart.INVOICE).afterNumberTyped("2026-009"), currentDay = { day })
        tapGenerate()
        day = LocalDate.of(2027, 1, 1)

        // Act
        composeRule.onNodeWithText("Trotzdem erstellen").performClick()

        // Assert
        composeRule.waitForIdle()
        assertEquals(0, shown.generateCount)
    }

    @Test
    fun `screenshot of a refused item line and a rate that gives no fee`() {
        // Arrange
        val form = COMPLETE_HOURLY_FORM.afterGigDatePicked(LocalDate.of(2026, 3, 29))
            .afterStartPicked(LocalTime.of(2, 30)).afterEndPicked(LocalTime.of(3, 0)).afterItemLineEdited("")
        showForm(form.at(FormPart.INVOICE))
        tapGenerate()

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/form-24-no-item-line-no-fee.png")
    }

    /** Shows the form, which keeps its own state as the app does, starting from [initial]. */
    private fun showForm(initial: InvoiceFormState, remembered: Remembered = REMEMBERED, currentDay: () -> LocalDate = { TODAY }): ShownForm {
        val shown = ShownForm()
        composeRule.setContent {
            var state by remember { mutableStateOf(initial) }
            AbendkasseTheme {
                InvoiceFormScreen(
                    state = state,
                    remembered = remembered,
                    issuedNumbers = ISSUED_NUMBERS,
                    today = TODAY,
                    currentDay = currentDay,
                    onChange = { changed -> state = changed },
                    onGenerate = { generated ->
                        shown.generated = generated
                        shown.generateCount += 1
                    },
                    onBack = { shown.backCount += 1 },
                    onEditClient = { client -> shown.editedClient = client },
                    onDelete = { shown.deleteCount += 1 }.takeIf { state.hasEntries },
                )
            }
        }
        return shown
    }

    /** How often the shown form was left, how often its draft was deleted, and how often it passed its checks and asked to generate. */
    private class ShownForm {
        /** The client whose editor was asked for, or null. */
        var editedClient: KnownClient? = null
        var backCount = 0
        var deleteCount = 0
        var generateCount = 0

        /** The form as it was last generated, or null. */
        var generated: InvoiceFormState? = null
    }
}
