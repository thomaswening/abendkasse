package io.github.thomaswening.abendkasse.form

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.invoice.IssuedNumbers
import io.github.thomaswening.abendkasse.invoice.formatGermanDate

/** One requester per field that can be refused, and one for the item line, so that the form can scroll to them. */
internal class FieldRequesters {
    private val byField = FormField.entries.associateWith { BringIntoViewRequester() }

    val itemLine = BringIntoViewRequester()

    fun of(field: FormField): BringIntoViewRequester = byField.getValue(field)
}

/** What each field of the form needs: the [state], its [problems] to show, and where changes go. */
internal class FieldContext(
    val state: InvoiceFormState,
    private val problems: Map<FormField, FormProblem>,
    private val notes: Map<FormField, FormNote>,
    private val issuedNumbers: IssuedNumbers,
    private val requesters: FieldRequesters,
    val onChange: (InvoiceFormState) -> Unit,
) {
    /** The number the field shows. */
    val number: String
        get() = state.number(issuedNumbers)

    /** Scrolls [field] into view, with the message below it. */
    suspend fun bringIntoView(field: FormField) {
        requesters.of(field).bringIntoView()
    }

    /** The place of [field], to scroll to when it is the first refused one. */
    fun placeOf(field: FormField): Modifier = Modifier.bringIntoViewRequester(requesters.of(field))

    /**
     * The message below [field], or null while it has none to show
     * ([REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016),
     * [REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038)).
     */
    @Composable
    fun messageFor(field: FormField): String? {
        val problem = problems[field] ?: return null
        val proposal = issuedNumbers.next(state.invoiceDate).toString()
        return when (problem) {
            FormProblem.MISSING -> missingMessage(field, proposal)
            FormProblem.NOT_AN_AMOUNT -> stringResource(R.string.form_not_an_amount)
            FormProblem.NOT_ABOVE_ZERO -> stringResource(
                if (state.fee.kind == FeeKind.FLAT) R.string.form_flat_fee_not_above_zero else R.string.form_rate_not_above_zero,
            )
            FormProblem.NOT_FIVE_DIGITS -> stringResource(R.string.form_client_postal_code_not_five_digits)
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
        FormNote.GIG_AHEAD -> gigAheadText()
        FormNote.INVOICE_DATE_AHEAD -> stringResource(R.string.form_invoice_date_ahead, formatGermanDate(state.invoiceDate))
        FormNote.INVOICE_DATE_FOLLOWS_TODAY -> stringResource(R.string.form_invoice_date_follows_today)
        null -> null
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
        FormField.NUMBER -> stringResource(R.string.form_missing_number, proposal)
        // A date always holds a value, so it is never missing.
        FormField.GIG_DATE, FormField.INVOICE_DATE -> error("A date field always holds a date.")
    }
}
