package io.github.thomaswening.abendkasse.form

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.invoice.formatEuro
import java.time.Duration

private const val MINUTES_PER_HOUR = 60L

/**
 * Part 2 of the invoice form: fee, item line, invoice date and number
 * ([REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)). [onGenerate] is "Rechnung erstellen".
 */
@Composable
internal fun InvoicePart(fields: FieldContext, onGenerate: () -> Unit) {
    val state = fields.state
    FeeFields(fields)
    ItemLineField(fields)
    DateField(
        label = R.string.form_invoice_date,
        date = state.invoiceDate,
        onPick = { date -> fields.onChange(state.afterInvoiceDatePicked(date)) },
        error = fields.messageFor(FormField.INVOICE_DATE),
        note = fields.noteFor(FormField.INVOICE_DATE),
        modifier = fields.placeOf(FormField.INVOICE_DATE),
    )
    NumberField(fields)
    Button(onClick = onGenerate, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.form_generate))
    }
}

/**
 * The fee: a flat fee or an hourly rate, the fee calculated from the rate, and the box that keeps a changed rate for
 * the venue ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeeFields(fields: FieldContext) {
    val state = fields.state
    val onChange = fields.onChange
    val kinds = listOf(FeeKind.FLAT to R.string.form_fee_flat_kind, FeeKind.HOURLY to R.string.form_fee_hourly_kind)
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        kinds.forEachIndexed { index, (kind, label) ->
            SegmentedButton(
                selected = state.fee.kind == kind,
                onClick = { onChange(state.afterFeeKindChosen(kind)) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = kinds.size),
            ) { Text(stringResource(label)) }
        }
    }
    val isHourly = state.fee.kind == FeeKind.HOURLY
    FormTextField(
        label = if (isHourly) R.string.form_fee_rate else R.string.form_fee_flat,
        text = state.fee.shownText,
        onEdit = { text -> onChange(state.afterFeeTyped(text)) },
        keyboardType = KeyboardType.Decimal,
        error = fields.messageFor(FormField.FEE),
        hint = when {
            isHourly -> calculatedFeeText(state)
            state.fee.isLastFlatFee -> stringResource(R.string.form_fee_from_last_invoice)
            else -> null
        },
        modifier = fields.placeOf(FormField.FEE),
    )
    FeeNote(fields)
    if (state.offersKeepingRate) {
        KeepRateBox(state, onChange)
    }
}

/** `Honorar: 325,00 EUR für 6 Std. 30 Min.`, or that the fee follows from the times while one is missing. */
@Composable
private fun calculatedFeeText(state: InvoiceFormState): String {
    val cents = state.calculatedFeeCents
    val length = state.gigLength
    if (cents == null || length == null) return stringResource(R.string.form_fee_needs_times)
    return stringResource(R.string.form_fee_calculated, formatEuro(cents), lengthText(length))
}

@Composable
internal fun lengthText(length: Duration): String {
    val hours = length.toHours()
    val minutes = length.toMinutes() % MINUTES_PER_HOUR
    return if (minutes == 0L) {
        stringResource(R.string.form_length_hours, hours)
    } else {
        stringResource(R.string.form_length_hours_minutes, hours, minutes)
    }
}

/**
 * Says that the venue proposes another fee than the one typed before it was picked
 * ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)), or that its rate has
 * changed while the draft is still charged at its own rate, and offers to take over the new one
 * ([REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053)).
 */
@Composable
private fun FeeNote(fields: FieldContext) {
    val state = fields.state
    TextBelow(fields.noteFor(FormField.FEE) ?: return, MaterialTheme.colorScheme.onSurfaceVariant)
    val venueRateCents = state.changedVenueRateCents ?: return
    TextButton(onClick = { fields.onChange(state.afterVenueRateTakenOver()) }) {
        Text(stringResource(R.string.form_rate_take_over, formatEuro(venueRateCents)))
    }
}

/** The box that keeps the typed rate for the venue, unticked at first. */
@Composable
private fun KeepRateBox(state: InvoiceFormState, onChange: (InvoiceFormState) -> Unit) {
    val venueName = state.venue.name.trim()
    val label = if (venueName.isEmpty()) {
        stringResource(R.string.form_keep_rate_unnamed_venue)
    } else {
        stringResource(R.string.form_keep_rate, venueName)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(state.afterKeepingRateChosen(!state.fee.isKeepingRate)) },
    ) {
        Checkbox(checked = state.fee.isKeepingRate, onCheckedChange = { isKeeping -> onChange(state.afterKeepingRateChosen(isKeeping)) })
        Text(label)
    }
}

/**
 * The item line as the invoice will show it, editable by tapping it
 * ([REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014),
 * [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006)).
 * Below it: a hint, that it was changed, that it leaves out the gig date or times, or that it no longer matches the
 * gig data, with a button to rebuild it.
 */
@Composable
private fun ItemLineField(fields: FieldContext) {
    val state = fields.state
    val onChange = fields.onChange
    val isEdited = state.itemLineChoice is ItemLineChoice.Edited
    val note = when {
        state.isItemLineOutdated -> stringResource(R.string.form_item_line_outdated)
        else -> fields.noteFor(FormField.ITEM_LINE)
            ?: stringResource(if (isEdited) R.string.form_item_line_edited else R.string.form_item_line_hint)
    }
    OutlinedTextField(
        value = state.itemLine,
        onValueChange = { text -> onChange(state.afterItemLineEdited(text)) },
        label = { Text(stringResource(R.string.form_item_line)) },
        isError = state.isItemLineOutdated,
        supportingText = { Text(note) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = fields.placeOf(FormField.ITEM_LINE).fillMaxWidth(),
    )
    if (isEdited) {
        TextButton(onClick = { onChange(state.afterItemLineRebuilt()) }) {
            Text(stringResource(R.string.form_item_line_rebuild))
        }
    }
}

/**
 * The invoice number: the next free one proposed, which the performer may overwrite; checked at every keystroke
 * ([REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038)).
 */
@Composable
private fun NumberField(fields: FieldContext) {
    val state = fields.state
    val message = fields.messageFor(FormField.NUMBER)
    var isFocused by remember { mutableStateOf(false) }
    // Changes while the keyboard slides in, so that the field follows it to its final place.
    val keyboardHeight = WindowInsets.ime.getBottom(LocalDensity.current)
    // The last field sits right above the keyboard: its message below it is scrolled into view with it.
    LaunchedEffect(isFocused, keyboardHeight, message) {
        if (isFocused) fields.bringIntoView(FormField.NUMBER)
    }
    OutlinedTextField(
        value = fields.number,
        onValueChange = { text -> fields.onChange(state.afterNumberTyped(text)) },
        label = { Text(stringResource(R.string.form_number)) },
        isError = message != null,
        supportingText = {
            val hint = if (state.typedNumber == null) stringResource(R.string.form_number_proposed) else null
            (message ?: hint)?.let { shown -> Text(shown) }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        singleLine = true,
        modifier = fields.placeOf(FormField.NUMBER)
            .onFocusChanged { focus -> isFocused = focus.isFocused }
            .fillMaxWidth(),
    )
}
