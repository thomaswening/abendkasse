package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.database.FormPart
import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import io.github.thomaswening.abendkasse.invoice.IssuedNumbers
import io.github.thomaswening.abendkasse.profile.isValidPostalCode
import java.time.Duration
import java.time.LocalDate

/**
 * The fields of the invoice form that can be refused or have a note, in the order the performer fills them in, each on
 * its [usualPart] ([REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)).
 */
internal enum class FormField(val usualPart: FormPart) {
    VENUE(FormPart.GIG),
    VENUE_CITY(FormPart.NEW_VENUE),
    CLIENT(FormPart.NEW_VENUE),
    CLIENT_STREET(FormPart.NEW_VENUE),
    CLIENT_POSTAL_CODE(FormPart.NEW_VENUE),
    CLIENT_CITY(FormPart.NEW_VENUE),
    CLIENT_EMAIL(FormPart.NEW_VENUE),
    EVENT_NAME(FormPart.GIG),
    GIG_DATE(FormPart.GIG),
    START(FormPart.GIG),
    END(FormPart.GIG),
    FEE(FormPart.INVOICE),
    ITEM_LINE(FormPart.INVOICE),
    INVOICE_DATE(FormPart.INVOICE),
    NUMBER(FormPart.INVOICE),
}

/**
 * The part of the form that shows [field]: its usual one, but for a stored venue the client is on part 1
 * ([REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)).
 */
internal fun InvoiceFormState.partOf(field: FormField): FormPart =
    if (field == FormField.CLIENT && venue is VenueChoice.Known) FormPart.GIG else field.usualPart

/** Why a field of the invoice form is refused ([REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016)). */
internal enum class FormProblem {
    /** A required field is empty. */
    MISSING,

    /** Several stored venues have this name; the performer has to say which one is meant ([REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)). */
    SEVERAL_HAVE_THE_NAME,

    /** A stored venue has the same name and city ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)). */
    ALREADY_STORED,

    /** The fee or rate is not an amount in euro. */
    NOT_AN_AMOUNT,

    /** The fee or rate is zero. */
    NOT_ABOVE_ZERO,

    /**
     * The rate and the gig's length give no fee above zero: a rate of a few cents for minutes, or a gig that starts in the
     * hour the clocks skip in spring ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)).
     */
    CALCULATED_NOT_ABOVE_ZERO,

    /** A new client's postal code is not five digits. */
    NOT_FIVE_DIGITS,

    /** A new client's email address cannot be one ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)). */
    NOT_AN_EMAIL_ADDRESS,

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

/**
 * A remark below a field that never blocks generating. A note that [isAskedAbout] is part of the one question before
 * generating ([REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016)).
 */
internal enum class FormNote(val isAskedAbout: Boolean) {
    /** A new client's street holds no digit, so it probably lacks the house number. */
    NO_HOUSE_NUMBER(isAskedAbout = true),

    /** The gig lasts longer than [LONG_GIG], which is more often a slip in the time picker than a real gig. */
    LONG_GIG(isAskedAbout = true),

    /** The fee was typed before the venue or the client was chosen, whose last invoice had another one ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)). */
    FEE_DIFFERS_FROM_PROPOSAL(isAskedAbout = true),

    /** The performer's own item line leaves out gig data ([REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006)). */
    ITEM_LINE_OMITS_GIG_DATA(isAskedAbout = true),

    /**
     * The gig lies in the future: the invoice is being prepared and can be generated from the day of the gig on
     * ([REQ-050](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-050)). Generating before is refused with [FormProblem.IN_FUTURE].
     */
    GIG_AHEAD(isAskedAbout = false),

    /** The invoice date lies in the future, as [GIG_AHEAD]: the invoice can be generated from that day on. */
    INVOICE_DATE_AHEAD(isAskedAbout = false),

    /**
     * The gig lies in the future and the performer never picked an invoice date: it shows today, but moves to the day
     * the invoice is generated ([REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053)).
     */
    INVOICE_DATE_FOLLOWS_TODAY(isAskedAbout = false),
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
    (FormField.FEE to FormNote.FEE_DIFFERS_FROM_PROPOSAL).takeIf { fee.differingSuggestion != null },
    (FormField.ITEM_LINE to FormNote.ITEM_LINE_OMITS_GIG_DATA).takeIf { gigDataMissingInItemLine.isNotEmpty() },
).toMap()

/**
 * The notes to ask about before generating, in the order of [FormField], each with what it says. Two notes that say the
 * same are equal, so that a confirmed one is not asked about again
 * ([REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016)).
 */
internal fun InvoiceFormState.askedNotes(today: LocalDate): Map<FormField, String> = notes(today)
    .filterValues { note -> note.isAskedAbout }
    .toSortedMap()
    .mapValues { (_, note) -> "$note: ${subjectOf(note)}" }

/** What the performer still has to confirm: the [askedNotes] that are new or say something else than before. */
internal fun InvoiceFormState.unconfirmedNotes(today: LocalDate): Set<FormField> =
    askedNotes(today).filterValues { said -> said !in confirmedNotes }.keys

/**
 * The performer confirmed every note the form has on [today]. A note confirmed earlier that is gone is forgotten: should
 * it come back, it is a new one.
 */
internal fun InvoiceFormState.afterNotesConfirmed(today: LocalDate): InvoiceFormState =
    copy(confirmedNotes = askedNotes(today).values.toSet())

/** What [note] is about: the values it names. */
private fun InvoiceFormState.subjectOf(note: FormNote): String = when (note) {
    FormNote.NO_HOUSE_NUMBER -> streetOfNewClient
    FormNote.LONG_GIG -> gigLength.toString()
    FormNote.FEE_DIFFERS_FROM_PROPOSAL -> "${fee.differingSuggestion}, ${fee.kind}, ${fee.cents}"
    FormNote.ITEM_LINE_OMITS_GIG_DATA -> gigDataMissingInItemLine.joinToString()
    FormNote.GIG_AHEAD, FormNote.INVOICE_DATE_AHEAD, FormNote.INVOICE_DATE_FOLLOWS_TODAY -> error("$note is not asked about.")
}

internal fun lacksHouseNumber(street: String): Boolean = street.isNotBlank() && street.none(Char::isDigit)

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
 * only after the first tap of the button of its part, so that a fresh form is not all red. The same holds for an email
 * address, a venue's name and its city, which may not be typed to their end yet. A gig or an invoice
 * date in the future is refused only after the first tap of the button that generates: until then its [FormNote] says from when on the invoice can be generated
 * ([REQ-050](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-050)).
 */
internal fun InvoiceFormState.shownProblems(issued: IssuedNumbers, today: LocalDate): Map<FormField, FormProblem> {
    return problems(issued, today).filter { (field, problem) ->
        when (problem) {
            FormProblem.MISSING, FormProblem.NOT_AN_EMAIL_ADDRESS, FormProblem.SEVERAL_HAVE_THE_NAME, FormProblem.ALREADY_STORED ->
                partOf(field) in checkedParts
            FormProblem.IN_FUTURE -> isGenerateTapped
            else -> true
        }
    }
}

/**
 * The problems for which the button of the part shown refuses to lead on: those of its own fields. "Weiter" lets a gig
 * date in the future pass, so that an invoice can be prepared
 * ([REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016),
 * [REQ-050](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-050)).
 */
internal fun InvoiceFormState.problemsBeforeNext(issued: IssuedNumbers, today: LocalDate): Map<FormField, FormProblem> =
    problems(issued, today).filter { (field, problem) -> partOf(field) == part && problem != FormProblem.IN_FUTURE }

/**
 * The performer tapped "Weiter" on part 1: the form at part 2 or, for a new venue or client with details missing, at the screen
 * that asks for them. Stays on part 1 while [problemsBeforeNext] names one of its fields
 * ([REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016)).
 */
internal fun InvoiceFormState.afterNextTapped(issued: IssuedNumbers, today: LocalDate): InvoiceFormState = when {
    problemsBeforeNext(issued, today).isNotEmpty() -> afterPartChecked()
    needsDetails(issued, today) -> afterDetailsOpened()
    else -> at(FormPart.INVOICE)
}

/** Whether the city or the client of a new venue, or the address of a new client, is still missing or refused. */
internal fun InvoiceFormState.needsDetails(issued: IssuedNumbers, today: LocalDate): Boolean =
    problems(issued, today).keys.any { field -> partOf(field) == FormPart.NEW_VENUE }

/** The performer finished the screen for the details: the form at part 1, or still there while a field is refused. */
internal fun InvoiceFormState.afterDetailsDone(issued: IssuedNumbers, today: LocalDate): InvoiceFormState =
    if (needsDetails(issued, today)) afterPartChecked() else at(FormPart.GIG)

private fun InvoiceFormState.problemWith(field: FormField, issued: IssuedNumbers, today: LocalDate): FormProblem? = when (field) {
    FormField.VENUE -> missingIf(venue.name.isBlank())
        ?: FormProblem.SEVERAL_HAVE_THE_NAME.takeIf { hasClash(VenueClash.SEVERAL_HAVE_THE_NAME) }
    FormField.VENUE_CITY -> venueCityProblem()
    FormField.CLIENT -> missingIf(venue.name.isNotBlank() && client.name.isBlank())
    FormField.CLIENT_STREET -> missingIf(newClient()?.street?.isBlank() == true)
    FormField.CLIENT_POSTAL_CODE -> newClient()?.postalCode?.let(::postalCodeProblem)
    FormField.CLIENT_CITY -> missingIf(newClient()?.city?.isBlank() == true)
    FormField.CLIENT_EMAIL -> newClient()?.email?.let(::emailProblem)
    FormField.EVENT_NAME -> missingIf(eventName.isBlank())
    FormField.GIG_DATE -> FormProblem.IN_FUTURE.takeIf { gigDate.isAfter(today) }
    FormField.START -> missingIf(start == null)
    FormField.END -> missingIf(end == null)
    FormField.FEE -> feeProblem()
    FormField.ITEM_LINE -> missingIf(itemLine.isBlank())
    FormField.INVOICE_DATE -> invoiceDateProblem(today)
    FormField.NUMBER -> numberProblem(issued)
}

private fun InvoiceFormState.hasClash(clash: VenueClash): Boolean = (venue as? VenueChoice.New)?.clash == clash

private fun InvoiceFormState.venueCityProblem(): FormProblem? = when {
    venue is VenueChoice.Known || venue.name.isBlank() -> null
    venue.city.isBlank() -> FormProblem.MISSING
    hasClash(VenueClash.NAME_AND_CITY_STORED) -> FormProblem.ALREADY_STORED
    else -> null
}

private fun missingIf(isMissing: Boolean): FormProblem? = FormProblem.MISSING.takeIf { isMissing }

/** Five digits, as the setup asks of the performer's ([REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046)). */
internal fun postalCodeProblem(postalCode: String): FormProblem? = when {
    postalCode.isBlank() -> FormProblem.MISSING
    !isValidPostalCode(postalCode) -> FormProblem.NOT_FIVE_DIGITS
    else -> null
}

/**
 * The rough form of an email address, `name@beispiel.de`: one `@`, a domain with a dot, and nothing that separates two
 * addresses. Anything stricter would refuse addresses that exist.
 */
private val EMAIL_ADDRESS_FORM = Regex("""[^\s@,;<>]+@[^\s@,;<>.]+(\.[^\s@,;<>.]+)+""")

/** An empty address is no problem: not every client gives one ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)). */
internal fun emailProblem(email: String): FormProblem? =
    FormProblem.NOT_AN_EMAIL_ADDRESS.takeIf { email.isNotBlank() && !EMAIL_ADDRESS_FORM.matches(email.trim()) }

/**
 * Only a picked invoice date is compared with the gig date. One never picked is today, also on the later day the
 * invoice is generated, so while the gig lies in the future only the gig date is refused.
 */
private fun InvoiceFormState.invoiceDateProblem(today: LocalDate): FormProblem? = when {
    isInvoiceDatePicked && invoiceDate.isBefore(gigDate) -> FormProblem.BEFORE_GIG
    invoiceDate.isAfter(today) -> FormProblem.IN_FUTURE
    else -> null
}

/** The new client, once the venue and the client's name are entered, so that its address fields show. */
private fun InvoiceFormState.newClient(): ClientChoice.New? =
    (client as? ClientChoice.New)?.takeIf { newClient -> venue.name.isNotBlank() && newClient.name.isNotBlank() }

/** The street of the new client, or nothing if there is none. */
internal val InvoiceFormState.streetOfNewClient: String
    get() = newClient()?.street.orEmpty().trim()

/** A fee or rate of zero or less is refused, and a rate that gives such a fee. */
private fun InvoiceFormState.feeProblem(): FormProblem? {
    if (fee.shownText.isBlank()) return FormProblem.MISSING
    val cents = fee.cents ?: return FormProblem.NOT_AN_AMOUNT
    val calculated = calculatedFeeCents
    return when {
        cents <= 0 -> FormProblem.NOT_ABOVE_ZERO
        calculated != null && calculated <= 0 -> FormProblem.CALCULATED_NOT_ABOVE_ZERO
        else -> null
    }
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
