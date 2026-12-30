package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.database.FormPart
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

/** At 02:00 on this night the clocks go forward to 03:00, so 02:30 does not exist. */
private val NIGHT_CLOCKS_GO_FORWARD = LocalDate.of(2026, 3, 29)

/** Tests of the input checks of the invoice form ([REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016)). */
class FormChecksTest {

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a complete form has no problem`() {
        // Act
        val problems = COMPLETE_FORM.problems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(emptyMap<FormField, FormProblem>(), problems)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `an empty form names every required field it shows`() {
        // Act
        val problems = EMPTY_FORM.problems(ISSUED_NUMBERS, TODAY)

        // Assert
        val expected = listOf(FormField.VENUE, FormField.EVENT_NAME, FormField.START, FormField.END, FormField.FEE)
        assertEquals(expected.associateWith { FormProblem.MISSING }, problems)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `an empty event name is refused`() {
        // Act
        val problems = COMPLETE_FORM.afterEventNameTyped(" ").problems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.EVENT_NAME to FormProblem.MISSING), problems)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016), [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `a new venue needs its city, its client and the new client's address`() {
        // Arrange
        val form = COMPLETE_FORM.afterVenueTyped("Keller Example", REMEMBERED).afterClientTyped("Keller Kultur e. V.", REMEMBERED)

        // Act
        val problems = form.problems(ISSUED_NUMBERS, TODAY)

        // Assert
        val expected = listOf(FormField.VENUE_CITY, FormField.CLIENT_STREET, FormField.CLIENT_POSTAL_CODE, FormField.CLIENT_CITY)
        assertEquals(expected.associateWith { FormProblem.MISSING }, problems)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a gig date in the future is refused`() {
        // Act
        val problems = COMPLETE_FORM.afterGigDatePicked(TODAY.plusDays(1)).problems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.GIG_DATE to FormProblem.IN_FUTURE), problems)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a gig today is accepted`() {
        // Act
        val problems = COMPLETE_FORM.afterGigDatePicked(TODAY).problems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(emptyMap<FormField, FormProblem>(), problems)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a flat fee of zero is refused`() {
        // Act
        val problems = COMPLETE_FORM.afterFeeTyped("0,00").problems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.FEE to FormProblem.NOT_ABOVE_ZERO), problems)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a negative fee is refused as not an amount`() {
        // Act
        val problems = COMPLETE_FORM.afterFeeTyped("-50").problems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.FEE to FormProblem.NOT_AN_AMOUNT), problems)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `an hourly rate of zero is refused`() {
        // Act
        val problems = COMPLETE_FORM.afterFeeKindChosen(FeeKind.HOURLY).afterFeeTyped("0").problems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.FEE to FormProblem.NOT_ABOVE_ZERO), problems)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016), [REQ-007](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-007) */
    @Test
    fun `an end time equal to the start time is accepted`() {
        // Act
        val problems = COMPLETE_FORM.afterEndPicked(LocalTime.of(23, 0)).problems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(emptyMap<FormField, FormProblem>(), problems)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a new client's postal code of four digits is refused`() {
        // Arrange
        val form = COMPLETE_FORM_WITH_NEW_CLIENT.afterClientAddressTyped(ClientAddressField.POSTAL_CODE, "2819")

        // Act
        val problems = form.problems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.CLIENT_POSTAL_CODE to FormProblem.NOT_FIVE_DIGITS), problems)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a new client's postal code of six digits is refused`() {
        // Arrange
        val form = COMPLETE_FORM_WITH_NEW_CLIENT.afterClientAddressTyped(ClientAddressField.POSTAL_CODE, "281950")

        // Act
        val problems = form.problems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.CLIENT_POSTAL_CODE to FormProblem.NOT_FIVE_DIGITS), problems)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a complete form has no note`() {
        // Act
        val notes = COMPLETE_FORM_WITH_NEW_CLIENT.notes(TODAY)

        // Assert
        assertEquals(emptyMap<FormField, FormNote>(), notes)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a new client's street without a digit is noted, not refused`() {
        // Arrange
        val form = COMPLETE_FORM_WITH_NEW_CLIENT.afterClientAddressTyped(ClientAddressField.STREET, "Am Markt")

        // Act
        val notes = form.notes(TODAY)

        // Assert
        assertEquals(mapOf(FormField.CLIENT_STREET to FormNote.NO_HOUSE_NUMBER), notes)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a gig of 23 hours is noted, not refused`() {
        // Arrange
        val form = COMPLETE_FORM.afterStartPicked(LocalTime.of(22, 0)).afterEndPicked(LocalTime.of(21, 0))

        // Act
        val notes = form.notes(TODAY)

        // Assert
        assertEquals(mapOf(FormField.END to FormNote.LONG_GIG), notes)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a gig of exactly 12 hours is not noted`() {
        // Arrange
        val form = COMPLETE_FORM.afterStartPicked(LocalTime.of(13, 0)).afterEndPicked(LocalTime.of(1, 0))

        // Act
        val notes = form.notes(TODAY)

        // Assert
        assertEquals(emptyMap<FormField, FormNote>(), notes)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016), [REQ-007](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-007) */
    @Test
    fun `a gig whose end equals its start is noted as long`() {
        // Act
        val notes = COMPLETE_FORM.afterEndPicked(LocalTime.of(23, 0)).notes(TODAY)

        // Assert
        assertEquals(mapOf(FormField.END to FormNote.LONG_GIG), notes)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `an invoice date in the future is refused`() {
        // Act
        val problems = COMPLETE_FORM.afterInvoiceDatePicked(TODAY.plusDays(1)).problems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.INVOICE_DATE to FormProblem.IN_FUTURE), problems)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `an invoice date before the gig date is refused`() {
        // Act
        val problems = COMPLETE_FORM.afterInvoiceDatePicked(TODAY.minusDays(2)).problems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.INVOICE_DATE to FormProblem.BEFORE_GIG), problems)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `an invoice dated the gig day is accepted`() {
        // Act
        val problems = COMPLETE_FORM.afterInvoiceDatePicked(TODAY.minusDays(1)).problems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(emptyMap<FormField, FormProblem>(), problems)
    }

    /** [REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038) */
    @Test
    fun `a number issued before is refused`() {
        // Act
        val problems = COMPLETE_FORM.afterNumberTyped("2026-003").problems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.NUMBER to FormProblem.NUMBER_ISSUED), problems)
    }

    /** [REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038), [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `a number not of the form YYYY-NNN is refused`() {
        // Act
        val problems = COMPLETE_FORM.afterNumberTyped("2026-7").problems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.NUMBER to FormProblem.NOT_A_NUMBER), problems)
    }

    /** [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `a number of another year than the invoice date is refused`() {
        // Act
        val problems = COMPLETE_FORM.afterNumberTyped("2025-010").problems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.NUMBER to FormProblem.NUMBER_YEAR_DIFFERS), problems)
    }

    /** [REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038) */
    @Test
    fun `a free number typed by hand is accepted`() {
        // Act
        val problems = COMPLETE_FORM.afterNumberTyped("2026-010").problems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(emptyMap<FormField, FormProblem>(), problems)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `before the button is tapped an empty field is not named`() {
        // Act
        val shown = EMPTY_FORM.afterFeeTyped("abc").shownProblems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.FEE to FormProblem.NOT_AN_AMOUNT), shown)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `after the button is tapped an empty field is named`() {
        // Act
        val shown = EMPTY_FORM.afterGenerateTapped().shownProblems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(FormProblem.MISSING, shown[FormField.VENUE])
    }

    /** [REQ-050](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-050) */
    @Test
    fun `a gig date in the future is noted, not refused, before the first tap of Rechnung erstellen`(){
        // Arrange
        val form = COMPLETE_FORM.afterGigDatePicked(TODAY.plusDays(3))

        // Act
        val shown = form.shownProblems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(emptyMap<FormField, FormProblem>(), shown)
        assertEquals(FormNote.GIG_AHEAD, form.notes(TODAY)[FormField.GIG_DATE])
    }

    /** [REQ-050](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-050), [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a gig date in the future is shown as refused after the tap`(){
        // Arrange
        val form = COMPLETE_FORM.afterGigDatePicked(TODAY.plusDays(3)).afterGenerateTapped()

        // Act
        val shown = form.shownProblems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.GIG_DATE to FormProblem.IN_FUTURE), shown)
    }

    /** [REQ-050](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-050), [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `an invoice date in the future is noted, not refused, before the first tap of Rechnung erstellen`(){
        // Arrange
        val form = COMPLETE_FORM.afterInvoiceDatePicked(TODAY.plusDays(3))

        // Act
        val shown = form.shownProblems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(emptyMap<FormField, FormProblem>(), shown)
        assertEquals(mapOf(FormField.INVOICE_DATE to FormNote.INVOICE_DATE_AHEAD), form.notes(TODAY))
    }

    /** [REQ-050](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-050), [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `an invoice date in the future is shown as refused after the tap`(){
        // Arrange
        val form = COMPLETE_FORM.afterInvoiceDatePicked(TODAY.plusDays(3)).afterGenerateTapped()

        // Act
        val shown = form.shownProblems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.INVOICE_DATE to FormProblem.IN_FUTURE), shown)
    }

    /** [REQ-050](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-050), [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a future invoice date before a gig still further ahead is refused at once`(){
        // Arrange
        val form = COMPLETE_FORM.afterGigDatePicked(TODAY.plusDays(3)).afterInvoiceDatePicked(TODAY.plusDays(1))

        // Act
        val shown = form.shownProblems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.INVOICE_DATE to FormProblem.BEFORE_GIG), shown)
    }

    /** [REQ-050](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-050), [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `today picked as the invoice date of a gig in the future is refused at once`(){
        // Arrange
        val form = COMPLETE_FORM.afterGigDatePicked(TODAY.plusDays(2)).afterInvoiceDatePicked(TODAY)

        // Act
        val shown = form.shownProblems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.INVOICE_DATE to FormProblem.BEFORE_GIG), shown)
    }

    /** [REQ-050](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-050), [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `an invoice date never picked is no problem while the gig lies in the future`(){
        // Arrange
        val form = COMPLETE_FORM.afterGigDatePicked(TODAY.plusDays(2)).afterGenerateTapped()

        // Act
        val shown = form.shownProblems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.GIG_DATE to FormProblem.IN_FUTURE), shown)
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `an invoice date never picked is noted to follow the day while the gig lies in the future`(){
        // Act
        val notes = COMPLETE_FORM.afterGigDatePicked(TODAY.plusDays(2)).notes(TODAY)

        // Assert
        assertEquals(FormNote.INVOICE_DATE_FOLLOWS_TODAY, notes[FormField.INVOICE_DATE])
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `a picked invoice date is not noted to follow the day`(){
        // Act
        val notes = COMPLETE_FORM.afterGigDatePicked(TODAY.plusDays(2)).afterInvoiceDatePicked(TODAY).notes(TODAY)

        // Assert
        assertEquals(null, notes[FormField.INVOICE_DATE])
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `an invoice date never picked has no note once the gig is over`(){
        // Act
        val notes = COMPLETE_FORM.afterGigDatePicked(TODAY).notes(TODAY)

        // Assert
        assertEquals(null, notes[FormField.INVOICE_DATE])
    }

    /** [REQ-050](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-050) */
    @Test
    fun `a prepared invoice passes on the day of the gig`(){
        // Arrange
        val form = COMPLETE_FORM.afterGigDatePicked(TODAY.plusDays(3))

        // Act
        val problems = form.datedOn(TODAY.plusDays(3)).problems(ISSUED_NUMBERS, TODAY.plusDays(3))

        // Assert
        assertEquals(emptyMap<FormField, FormProblem>(), problems)
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053), [REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038) */
    @Test
    fun `a typed number issued while the draft waited is refused`(){
        // Arrange
        val form = COMPLETE_FORM.afterNumberTyped("2026-005")

        // Act
        val problems = form.problems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.NUMBER to FormProblem.NUMBER_ISSUED), problems)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `Weiter on an empty part 1 names its fields, not those of part 2`() {
        // Act
        val next = EMPTY_FORM.afterNextTapped(ISSUED_NUMBERS, TODAY)

        // Assert
        val expected = listOf(FormField.VENUE, FormField.EVENT_NAME, FormField.START, FormField.END)
        assertEquals(expected.associateWith { FormProblem.MISSING }, next.shownProblems(ISSUED_NUMBERS, TODAY))
        assertEquals(FormPart.GIG, next.part)
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014), [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `Weiter on a complete part 1 leads to part 2`() {
        // Act
        val next = COMPLETE_FORM.afterFeeTyped("").afterNextTapped(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(FormPart.INVOICE, next.part)
        assertEquals(emptyMap<FormField, FormProblem>(), next.shownProblems(ISSUED_NUMBERS, TODAY))
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016), [REQ-050](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-050) */
    @Test
    fun `Weiter lets a gig date in the future pass`() {
        // Act
        val next = COMPLETE_FORM.afterGigDatePicked(TODAY.plusDays(3)).afterNextTapped(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(FormPart.INVOICE, next.part)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016), [REQ-050](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-050) */
    @Test
    fun `a gig date in the future stays a grey note when Weiter refuses another field`() {
        // Arrange
        val form = COMPLETE_FORM.afterGigDatePicked(TODAY.plusDays(3)).afterEventNameTyped("")

        // Act
        val next = form.afterNextTapped(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.EVENT_NAME to FormProblem.MISSING), next.shownProblems(ISSUED_NUMBERS, TODAY))
        assertEquals(mapOf(FormField.EVENT_NAME to FormProblem.MISSING), form.problemsBeforeNext(ISSUED_NUMBERS, TODAY))
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014), [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `Weiter with a new venue without details leads to its screen, with nothing refused yet`() {
        // Arrange
        val form = COMPLETE_FORM.afterVenueTyped("Keller Example", REMEMBERED)

        // Act
        val next = form.afterNextTapped(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(FormPart.NEW_VENUE, next.part)
        assertEquals(emptyMap<FormField, FormProblem>(), next.shownProblems(ISSUED_NUMBERS, TODAY))
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `the screen for a new venue names its own empty fields and stays`() {
        // Arrange
        val form = EMPTY_FORM.afterVenueTyped("Keller Example", REMEMBERED).afterDetailsOpened()

        // Act
        val next = form.afterDetailsDone(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.VENUE_CITY to FormProblem.MISSING, FormField.CLIENT to FormProblem.MISSING), next.shownProblems(ISSUED_NUMBERS, TODAY))
        assertEquals(FormPart.NEW_VENUE, next.part)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `the screen for a new venue refuses a postal code of four digits`() {
        // Arrange
        val form = COMPLETE_FORM_WITH_NEW_CLIENT.afterClientAddressTyped(ClientAddressField.POSTAL_CODE, "2819").afterDetailsOpened()

        // Act
        val next = form.afterDetailsDone(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(FormPart.NEW_VENUE, next.part)
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `a complete new venue leads back to part 1`() {
        // Act
        val next = COMPLETE_FORM_WITH_NEW_CLIENT.afterDetailsOpened().afterDetailsDone(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(FormPart.GIG, next.part)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `every note the question lists is asked about, in the order of the form`() {
        // Act
        val asked = FORM_WITH_EVERY_NOTE.unconfirmedNotes(TODAY)

        // Assert
        assertEquals(listOf(FormField.CLIENT_STREET, FormField.END, FormField.ITEM_LINE), asked.toList())
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016), [REQ-050](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-050) */
    @Test
    fun `the notes on dates ahead are not asked about`() {
        // Arrange
        val form = COMPLETE_FORM.afterGigDatePicked(TODAY.plusDays(3))

        // Act
        val asked = form.unconfirmedNotes(TODAY)

        // Assert
        assertEquals(emptySet<FormField>(), asked)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `confirmed notes are not asked about again`() {
        // Act
        val confirmed = FORM_WITH_EVERY_NOTE.afterNotesConfirmed(TODAY)

        // Assert
        assertEquals(emptySet<FormField>(), confirmed.unconfirmedNotes(TODAY))
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a confirmed long gig is asked about again once it has another length`() {
        // Arrange
        val confirmed = COMPLETE_FORM.afterEndPicked(LocalTime.of(22, 0)).afterNotesConfirmed(TODAY)

        // Act
        val asked = confirmed.afterEndPicked(LocalTime.of(20, 0)).unconfirmedNotes(TODAY)

        // Assert
        assertEquals(setOf(FormField.END), asked)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a note that is new after confirming another is asked about alone`() {
        // Arrange
        val confirmed = COMPLETE_FORM.afterEndPicked(LocalTime.of(22, 0)).afterNotesConfirmed(TODAY)

        // Act
        val asked = confirmed.afterItemLineEdited("DJ-Set in zwei Teilen").unconfirmedNotes(TODAY)

        // Assert
        assertEquals(setOf(FormField.ITEM_LINE), asked)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016), [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006) */
    @Test
    fun `a confirmed item line is asked about again when it leaves out something else`() {
        // Arrange
        val confirmed = COMPLETE_FORM.afterItemLineEdited("DJ-Set am 19.09.2026").afterNotesConfirmed(TODAY)

        // Act
        val asked = confirmed.afterGigDatePicked(TODAY).unconfirmedNotes(TODAY)

        // Assert
        assertEquals(setOf(FormField.ITEM_LINE), asked)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `a new client needs no email address`() {
        // Act
        val problems = COMPLETE_FORM_WITH_NEW_CLIENT.afterClientEmailTyped(" ").problems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(emptyMap<FormField, FormProblem>(), problems)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `an email address with a full domain is accepted`() {
        // Act
        val problems = COMPLETE_FORM_WITH_NEW_CLIENT.afterClientEmailTyped("buch.haltung+dj@post.example.com").problems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(emptyMap<FormField, FormProblem>(), problems)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `an email address whose domain has no dot is refused`() {
        // Act
        val problems = COMPLETE_FORM_WITH_NEW_CLIENT.afterClientEmailTyped("buchhaltung@club").problems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.CLIENT_EMAIL to FormProblem.NOT_AN_EMAIL_ADDRESS), problems)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `an email address without an at sign is refused`() {
        // Act
        val problems = COMPLETE_FORM_WITH_NEW_CLIENT.afterClientEmailTyped("club.example").problems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.CLIENT_EMAIL to FormProblem.NOT_AN_EMAIL_ADDRESS), problems)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `an email address half typed is not named before the button is tapped`() {
        // Arrange
        val form = COMPLETE_FORM_WITH_NEW_CLIENT.afterDetailsOpened().afterClientEmailTyped("kasse@")

        // Act
        val shown = form.shownProblems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(emptyMap<FormField, FormProblem>(), shown)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `the screen for a new venue refuses an email address that cannot be one`() {
        // Arrange
        val form = COMPLETE_FORM_WITH_NEW_CLIENT.afterDetailsOpened().afterClientEmailTyped("kasse@")

        // Act
        val next = form.afterDetailsDone(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(FormPart.NEW_VENUE, next.part)
        assertEquals(setOf(FormField.CLIENT_EMAIL), next.shownProblems(ISSUED_NUMBERS, TODAY).keys)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015), [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a fee typed before the venue that differs from the last one is asked about`() {
        // Act
        val asked = FORM_WITH_FEE_TYPED_BEFORE_VENUE.unconfirmedNotes(TODAY)

        // Assert
        assertEquals(setOf(FormField.FEE), asked)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015), [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a differing fee confirmed is asked about again for a venue with another last fee`() {
        // Arrange
        val confirmed = FORM_WITH_FEE_TYPED_BEFORE_VENUE.afterNotesConfirmed(TODAY)

        // Act
        val asked = confirmed.afterVenuePicked(HALLE_NORD, REMEMBERED).unconfirmedNotes(TODAY)

        // Assert
        assertEquals(setOf(FormField.FEE), asked)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `Weiter for a stored venue without a client names the client field on part 1`() {
        // Arrange
        val form = COMPLETE_FORM.afterVenuePicked(BAR_EXAMPLE, REMEMBERED)

        // Act
        val next = form.afterNextTapped(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(FormPart.GIG, next.part)
        assertEquals(mapOf(FormField.CLIENT to FormProblem.MISSING), next.shownProblems(ISSUED_NUMBERS, TODAY))
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `Weiter for a stored venue with a new client without an address leads to its screen`() {
        // Arrange
        val form = COMPLETE_FORM.afterClientTyped("Keller Kultur e. V.", REMEMBERED)

        // Act
        val next = form.afterNextTapped(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(FormPart.NEW_VENUE, next.part)
        assertEquals(emptyMap<FormField, FormProblem>(), next.shownProblems(ISSUED_NUMBERS, TODAY))
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `Weiter for a stored venue with a complete new client leads to part 2`() {
        // Act
        val next = COMPLETE_FORM_WITH_OTHER_CLIENT.afterNextTapped(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(FormPart.INVOICE, next.part)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015), [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a fee typed before the client that differs from the last one is asked about`() {
        // Arrange
        val form = COMPLETE_FORM.afterVenuePicked(BAR_EXAMPLE, REMEMBERED).afterFeeTyped("300")

        // Act
        val asked = form.afterClientPicked(EXAMPLE_EVENTS, REMEMBERED).unconfirmedNotes(TODAY)

        // Assert
        assertEquals(setOf(FormField.FEE), asked)
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014), [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a name several venues have asks which one is meant`() {
        // Arrange
        val form = COMPLETE_FORM.afterVenueTyped("Stadthalle", REMEMBERED_WITH_TWO_STADTHALLEN)

        // Act
        val problem = form.problems(ISSUED_NUMBERS, TODAY)[FormField.VENUE]

        // Assert
        assertEquals(FormProblem.SEVERAL_HAVE_THE_NAME, problem)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a new venue with the name and city of a stored one is refused at its city`() {
        // Arrange
        val form = COMPLETE_FORM_WITH_NEW_CLIENT.afterVenueTyped("Stadthalle", REMEMBERED_WITH_ONE_STADTHALLE)
            .afterNamesakeStarted(REMEMBERED_WITH_ONE_STADTHALLE)

        // Act
        val problem = form.afterVenueCityTyped("Kiel", REMEMBERED_WITH_ONE_STADTHALLE).problems(ISSUED_NUMBERS, TODAY)[FormField.VENUE_CITY]

        // Assert
        assertEquals(FormProblem.ALREADY_STORED, problem)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016), [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006) */
    @Test
    fun `an empty item line is refused`() {
        // Act
        val problems = COMPLETE_FORM.afterItemLineEdited(" \n").problems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.ITEM_LINE to FormProblem.MISSING), problems)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016), [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a gig that starts in the hour the clocks skip gives no fee and is refused`() {
        // Arrange
        val form = COMPLETE_HOURLY_FORM.afterGigDatePicked(NIGHT_CLOCKS_GO_FORWARD)
            .afterStartPicked(LocalTime.of(2, 30)).afterEndPicked(LocalTime.of(3, 0))

        // Act
        val problems = form.problems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.FEE to FormProblem.CALCULATED_NOT_ABOVE_ZERO), problems)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016), [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a rate too small to give a cent for the gig is refused`() {
        // Arrange
        val form = COMPLETE_HOURLY_FORM.afterFeeTyped("0,01").afterEndPicked(LocalTime.of(23, 10))

        // Act
        val problems = form.problems(ISSUED_NUMBERS, TODAY)

        // Assert
        assertEquals(mapOf(FormField.FEE to FormProblem.CALCULATED_NOT_ABOVE_ZERO), problems)
    }
}
