package io.github.thomaswening.abendkasse.form

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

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
        val form = COMPLETE_FORM.afterVenueTyped("Keller Example", KNOWN_VENUES).afterClientTyped("Keller Kultur e. V.", KNOWN_CLIENTS)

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
}
