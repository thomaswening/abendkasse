package io.github.thomaswening.abendkasse.form

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.invoice.Fee
import io.github.thomaswening.abendkasse.invoice.IssuedNumbers
import io.github.thomaswening.abendkasse.invoice.formatEuro
import io.github.thomaswening.abendkasse.invoice.formatGermanDate

/** One requester per field, so that the form can scroll to a refused one or one with a note. */
internal class FieldRequesters {
    private val byField = FormField.entries.associateWith { BringIntoViewRequester() }

    fun of(field: FormField): BringIntoViewRequester = byField.getValue(field)
}

/**
 * What each field of the form needs: the [state], its [problems] and [notes] to show, and where changes go.
 * [needsDetails] says whether the city or the client of a new venue, or the address of a new client, is still missing or refused
 * ([REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)).
 */
internal class FieldContext(
    val state: InvoiceFormState,
    private val problems: Map<FormField, FormProblem>,
    private val notes: Map<FormField, FormNote>,
    val needsDetails: Boolean,
    private val issuedNumbers: IssuedNumbers,
    private val requesters: FieldRequesters,
    val onChange: (InvoiceFormState) -> Unit,
) {
    /** The number the field shows. */
    val number: String
        get() = state.number(issuedNumbers)

    /** The next free number for the invoice date's year. */
    val nextNumber: String
        get() = issuedNumbers.next(state.invoiceDate).toString()

    /** Scrolls [field] into view, with the message below it. */
    suspend fun bringIntoView(field: FormField) {
        requesters.of(field).bringIntoView()
    }

    /** The place of [field], to scroll to when it is the first refused one or the first with a note. */
    fun placeOf(field: FormField): Modifier = Modifier.bringIntoViewRequester(requesters.of(field))

    /**
     * The message below [field], or null while it has none to show
     * ([REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016),
     * [REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038)).
     */
    @Composable
    fun messageFor(field: FormField): String? {
        val problem = problems[field] ?: return null
        val proposal = nextNumber
        return when (problem) {
            FormProblem.MISSING -> missingMessage(field, proposal)
            FormProblem.SEVERAL_HAVE_THE_NAME -> stringResource(R.string.form_several_venues_have_the_name)
            FormProblem.ALREADY_STORED -> stringResource(R.string.venue_already_stored, state.venue.name.trim(), state.venue.city.trim())
            FormProblem.NOT_AN_AMOUNT -> stringResource(R.string.form_not_an_amount)
            FormProblem.NOT_ABOVE_ZERO -> stringResource(
                if (state.fee.kind == FeeKind.FLAT) R.string.form_flat_fee_not_above_zero else R.string.form_rate_not_above_zero,
            )
            FormProblem.CALCULATED_NOT_ABOVE_ZERO -> stringResource(R.string.form_calculated_fee_not_above_zero)
            FormProblem.NOT_FIVE_DIGITS -> stringResource(R.string.form_client_postal_code_not_five_digits)
            FormProblem.NOT_AN_EMAIL_ADDRESS -> stringResource(R.string.form_client_email_not_an_address)
            FormProblem.BEFORE_GIG -> stringResource(R.string.form_invoice_date_before_gig)
            FormProblem.IN_FUTURE ->
                if (field == FormField.INVOICE_DATE) stringResource(R.string.form_invoice_date_in_future) else gigAheadText()
            FormProblem.NOT_A_NUMBER -> stringResource(R.string.form_not_a_number, proposal)
            FormProblem.NUMBER_ISSUED -> stringResource(R.string.form_number_issued, number.trim(), proposal)
            FormProblem.NUMBER_YEAR_DIFFERS -> stringResource(R.string.form_number_year_differs, state.invoiceDate.year.toString())
        }
    }

    /** The grey note below [field], or null while it has none; it never blocks generating. */
    @Composable
    fun noteFor(field: FormField): String? = when (notes[field]) {
        FormNote.NO_HOUSE_NUMBER -> stringResource(R.string.form_note_no_house_number)
        FormNote.LONG_GIG -> state.gigLength?.let { length -> stringResource(R.string.form_note_long_gig, lengthText(length)) }
        FormNote.FEE_DIFFERS_FROM_PROPOSAL -> differingFeeText()
        FormNote.ITEM_LINE_OMITS_GIG_DATA -> stringResource(R.string.form_item_line_omits_gig_data)
        FormNote.GIG_AHEAD -> gigAheadText()
        FormNote.INVOICE_DATE_AHEAD -> stringResource(R.string.form_invoice_date_ahead, formatGermanDate(state.invoiceDate))
        FormNote.INVOICE_DATE_FOLLOWS_TODAY -> stringResource(R.string.form_invoice_date_follows_today)
        null -> null
    }

    /**
     * The note of [field] as the question before generating lists it. It names the values it is about, because the
     * field may be on another part ([REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016)).
     */
    @Composable
    fun questionFor(field: FormField): String? = when (notes[field]) {
        FormNote.NO_HOUSE_NUMBER -> stringResource(R.string.form_question_no_house_number, state.streetOfNewClient)
        FormNote.ITEM_LINE_OMITS_GIG_DATA ->
            stringResource(R.string.form_question_item_line, state.gigDataMissingInItemLine.joinToString())
        else -> noteFor(field)
    }

    /** `Zuletzt 250,00 EUR (31.12.2026, Silvesterparty). Stimmt das Honorar?`, without the brackets if the gig is not known. */
    @Composable
    private fun differingFeeText(): String? {
        val suggestion = state.fee.differingSuggestion ?: return null
        val amount = when (val fee = suggestion.fee) {
            is Fee.Flat -> formatEuro(fee.cents)
            is Fee.Hourly -> stringResource(R.string.form_rate_per_hour, formatEuro(fee.rateCents))
        }
        val source = suggestion.source ?: return stringResource(R.string.form_note_last_fee, amount)
        return stringResource(R.string.form_note_last_fee_with_gig, amount, source.text())
    }

    @Composable
    private fun gigAheadText(): String = stringResource(R.string.form_gig_ahead, formatGermanDate(state.gigDate))

    @Composable
    private fun missingMessage(field: FormField, proposal: String): String = when (field) {
        FormField.VENUE -> stringResource(R.string.form_missing_venue)
        FormField.VENUE_CITY -> stringResource(R.string.form_missing_venue_city)
        FormField.CLIENT -> stringResource(R.string.form_missing_client)
        FormField.CLIENT_STREET -> stringResource(R.string.form_missing_client_street)
        FormField.CLIENT_POSTAL_CODE -> stringResource(R.string.form_missing_client_postal_code)
        FormField.CLIENT_CITY -> stringResource(R.string.form_missing_client_city)
        FormField.EVENT_NAME -> stringResource(R.string.form_missing_event_name)
        FormField.START -> stringResource(R.string.form_missing_start)
        FormField.END -> stringResource(R.string.form_missing_end)
        FormField.FEE -> stringResource(if (state.fee.kind == FeeKind.FLAT) R.string.form_missing_flat_fee else R.string.form_missing_rate)
        FormField.ITEM_LINE -> stringResource(R.string.form_missing_item_line)
        FormField.NUMBER -> stringResource(R.string.form_missing_number, proposal)
        // A date always holds a value, and the email address may be left empty.
        FormField.GIG_DATE, FormField.INVOICE_DATE, FormField.CLIENT_EMAIL -> error("$field is never missing.")
    }
}

/** `31.12.2026, Silvesterparty`, followed by the venue if it was another one. */
internal fun FeeSource.text(): String = listOfNotNull(formatGermanDate(gigDate), eventName, otherVenueName).joinToString()
