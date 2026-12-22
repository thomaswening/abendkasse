package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import io.github.thomaswening.abendkasse.invoice.IssuedNumbers
import io.github.thomaswening.abendkasse.profile.isValidPostalCode
import java.time.Duration
import java.time.LocalDate

/** The fields of the invoice form that can be refused, in the order the form shows them. */
internal enum class FormField {
    VENUE,
    VENUE_CITY,
    CLIENT,
    CLIENT_STREET,
    CLIENT_POSTAL_CODE,
    CLIENT_CITY,
    EVENT_NAME,
    GIG_DATE,
    START,
    END,
    FEE,
    INVOICE_DATE,
    NUMBER,
}

/** Why a field of the invoice form is refused ([REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016)). */
internal enum class FormProblem {
    /** A required field is empty. */
    MISSING,

    /** The fee or rate is not an amount in euro. */
    NOT_AN_AMOUNT,

    /** The fee or rate is zero. */
    NOT_ABOVE_ZERO,

    /** A new client's postal code is not five digits. */
    NOT_FIVE_DIGITS,

    /** The gig date or the invoice date is after today. */
    IN_FUTURE,

    /** The invoice date is before the gig date. The gig day itself is allowed: the invoice is written that night at the earliest. */
    BEFORE_GIG,

    /** The number does not have the form `YYYY-NNN` ([REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012)). */
    NOT_A_NUMBER,

    /** The number was issued before ([REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038)). */
    NUMBER_ISSUED,

    /** The number's year is not the invoice date's ([REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012)). */
    NUMBER_YEAR_DIFFERS,
}

/** A remark below a field that never blocks generating ([REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016)). */
internal enum class FormNote {
    /** A new client's street holds no digit, so it probably lacks the house number. */
    NO_HOUSE_NUMBER,

    /** The gig lasts longer than [LONG_GIG], which is more often a slip in the time picker than a real gig. */
    LONG_GIG,

    /**
     * The gig lies in the future: the invoice is being prepared and can be generated from the day of the gig on
     * ([REQ-050](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-050)). Generating before is refused with [FormProblem.IN_FUTURE].
     */
    GIG_AHEAD,

    /** The invoice date lies in the future, as [GIG_AHEAD]: the invoice can be generated from that day on. */
    INVOICE_DATE_AHEAD,

    /**
     * The gig lies in the future and the performer never picked an invoice date: it shows today, but moves to the day
     * the invoice is generated ([REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053)).
     */
    INVOICE_DATE_FOLLOWS_TODAY,
}

/** Above this length a gig gets [FormNote.LONG_GIG] ([REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016)). */
internal val LONG_GIG: Duration = Duration.ofHours(12)

/** The notes of the form as it is on [today], at most one per field. */
internal fun InvoiceFormState.notes(today: LocalDate): Map<FormField, FormNote> = listOfNotNull(
    (FormField.CLIENT_STREET to FormNote.NO_HOUSE_NUMBER).takeIf { newClient()?.street?.let(::lacksHouseNumber) == true },
    (FormField.GIG_DATE to FormNote.GIG_AHEAD).takeIf { gigDate.isAfter(today) },
    (FormField.INVOICE_DATE to FormNote.INVOICE_DATE_AHEAD).takeIf { invoiceDateProblem(today) == FormProblem.IN_FUTURE },
    (FormField.INVOICE_DATE to FormNote.INVOICE_DATE_FOLLOWS_TODAY).takeIf { !isInvoiceDatePicked && gigDate.isAfter(today) },
    (FormField.END to FormNote.LONG_GIG).takeIf { gigLength?.let { length -> length > LONG_GIG } == true },
).toMap()

private fun lacksHouseNumber(street: String): Boolean = street.isNotBlank() && street.none(Char::isDigit)

/**
 * Every problem of the form as it is, one per field, in the order of [FormField]
 * ([REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016),
 * [REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038)).
 * [issued] are the numbers issued so far; [today] decides what counts as the future.
 */
internal fun InvoiceFormState.problems(issued: IssuedNumbers, today: LocalDate): Map<FormField, FormProblem> =
    FormField.entries
        .mapNotNull { field -> problemWith(field, issued, today)?.let { problem -> field to problem } }
        .toMap()

/**
 * The problems the form shows below their fields. A field with the wrong content is named at once; an empty field
 * only after the first tap of the button that generates, so that a fresh form is not all red. So is a gig or
 * an invoice date in the future: until then its [FormNote] says from when on the invoice can be generated
 * ([REQ-050](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-050)).
 */
internal fun InvoiceFormState.shownProblems(issued: IssuedNumbers, today: LocalDate): Map<FormField, FormProblem> {
    val all = problems(issued, today)
    return if (isShowingAllProblems) all else all.filterNot { (_, problem) -> problem in WAITING_FOR_GENERATE }
}

/** The problems of a form still being filled in, shown only once the performer taps the button that generates. */
private val WAITING_FOR_GENERATE = setOf(FormProblem.MISSING, FormProblem.IN_FUTURE)

private fun InvoiceFormState.problemWith(field: FormField, issued: IssuedNumbers, today: LocalDate): FormProblem? = when (field) {
    FormField.VENUE -> missingIf(venue.name.isBlank())
    FormField.VENUE_CITY -> missingIf(newVenue()?.city?.isBlank() == true)
    FormField.CLIENT -> missingIf(newVenue()?.client?.name?.isBlank() == true)
    FormField.CLIENT_STREET -> missingIf(newClient()?.street?.isBlank() == true)
    FormField.CLIENT_POSTAL_CODE -> newClient()?.postalCode?.let(::postalCodeProblem)
    FormField.CLIENT_CITY -> missingIf(newClient()?.city?.isBlank() == true)
    FormField.EVENT_NAME -> missingIf(eventName.isBlank())
    FormField.GIG_DATE -> FormProblem.IN_FUTURE.takeIf { gigDate.isAfter(today) }
    FormField.START -> missingIf(start == null)
    FormField.END -> missingIf(end == null)
    FormField.FEE -> feeProblem()
    FormField.INVOICE_DATE -> invoiceDateProblem(today)
    FormField.NUMBER -> numberProblem(issued)
}

private fun missingIf(isMissing: Boolean): FormProblem? = FormProblem.MISSING.takeIf { isMissing }

/** Five digits, as the setup asks of the performer's ([REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046)). */
private fun postalCodeProblem(postalCode: String): FormProblem? = when {
    postalCode.isBlank() -> FormProblem.MISSING
    !isValidPostalCode(postalCode) -> FormProblem.NOT_FIVE_DIGITS
    else -> null
}

/**
 * Only a picked invoice date is compared with the gig date. One never picked is today, also on the later day the
 * invoice is generated, so while the gig lies in the future only the gig date is refused.
 */
private fun InvoiceFormState.invoiceDateProblem(today: LocalDate): FormProblem? = when {
    isInvoiceDatePicked && invoiceDate.isBefore(gigDate) -> FormProblem.BEFORE_GIG
    invoiceDate.isAfter(today) -> FormProblem.IN_FUTURE
    else -> null
}

/** The new venue, once its name is typed, so that its city and client fields show. */
private fun InvoiceFormState.newVenue(): VenueChoice.New? = (venue as? VenueChoice.New)?.takeIf { newVenue -> newVenue.name.isNotBlank() }

/** The new client of a new venue, whose name is typed, so that its address fields show. */
private fun InvoiceFormState.newClient(): ClientChoice.New? =
    (newVenue()?.client as? ClientChoice.New)?.takeIf { client -> client.name.isNotBlank() }

/** A fee or rate of zero or less is refused. */
private fun InvoiceFormState.feeProblem(): FormProblem? {
    if (fee.shownText.isBlank()) return FormProblem.MISSING
    val cents = fee.cents ?: return FormProblem.NOT_AN_AMOUNT
    return FormProblem.NOT_ABOVE_ZERO.takeIf { cents <= 0 }
}

/** Only a typed number can have a problem: the proposal is free and of the right form by construction. */
private fun InvoiceFormState.numberProblem(issued: IssuedNumbers): FormProblem? {
    val typed = typedNumber ?: return null
    if (typed.isBlank()) return FormProblem.MISSING
    val number = InvoiceNumber.parse(typed.trim()) ?: return FormProblem.NOT_A_NUMBER
    return when {
        number in issued -> FormProblem.NUMBER_ISSUED
        number.year != invoiceDate.year -> FormProblem.NUMBER_YEAR_DIFFERS
        else -> null
    }
}
