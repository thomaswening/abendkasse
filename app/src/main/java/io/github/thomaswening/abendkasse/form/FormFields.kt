package io.github.thomaswening.abendkasse.form

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.invoice.formatGermanDate
import io.github.thomaswening.abendkasse.invoice.formatGermanTime
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

private val PICKER_TITLE_PADDING = 24.dp

/** The gap between two fields, side by side or one below the other. */
internal val FIELD_SPACING = 12.dp

/** Material's indent and gap for a text field's supporting text, for the messages below the tappable fields. */
internal val ERROR_TEXT_INDENT = 16.dp
private val ERROR_TEXT_GAP = 4.dp

/**
 * A text field that offers [suggestions] in a list below it, opened by a tap and narrowed by typing. The keyboard's
 * "next" key calls [onNext], or moves on to the next field.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <Suggestion> SuggestionField(
    @StringRes label: Int,
    text: String,
    suggestions: List<Suggestion>,
    onEdit: (String) -> Unit,
    onPick: (Suggestion) -> Unit,
    supportingText: String?,
    suggestionText: (Suggestion) -> String,
    suggestionDetail: (Suggestion) -> String,
    error: String?,
    modifier: Modifier,
    onNext: (() -> Unit)? = null,
) {
    var isExpanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = isExpanded && suggestions.isNotEmpty(),
        onExpandedChange = { isExpanded = it },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { typed ->
                isExpanded = true
                onEdit(typed)
            },
            label = { Text(stringResource(label)) },
            isError = error != null,
            supportingText = (error ?: supportingText)?.let { shown -> { Text(shown) } },
            keyboardOptions = wordsKeyboard(KeyboardType.Text),
            keyboardActions = KeyboardActions(
                onNext = {
                    isExpanded = false
                    if (onNext == null) defaultKeyboardAction(ImeAction.Next) else onNext()
                },
            ),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryEditable),
        )
        ExposedDropdownMenu(expanded = isExpanded && suggestions.isNotEmpty(), onDismissRequest = { isExpanded = false }) {
            suggestions.forEach { suggestion ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(suggestionText(suggestion))
                            Text(
                                text = suggestionDetail(suggestion),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    onClick = {
                        isExpanded = false
                        onPick(suggestion)
                    },
                )
            }
        }
    }
}

@Composable
internal fun FormTextField(
    @StringRes label: Int,
    text: String,
    onEdit: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    error: String? = null,
    hint: String? = null,
) {
    OutlinedTextField(
        value = text,
        onValueChange = onEdit,
        label = { Text(stringResource(label)) },
        isError = error != null,
        supportingText = (error ?: hint)?.let { shown -> { Text(shown) } },
        keyboardOptions = wordsKeyboard(keyboardType),
        singleLine = true,
        modifier = modifier.fillMaxWidth(),
    )
}

private fun wordsKeyboard(keyboardType: KeyboardType): KeyboardOptions = KeyboardOptions(
    keyboardType = keyboardType,
    capitalization = if (keyboardType == KeyboardType.Text) KeyboardCapitalization.Words else KeyboardCapitalization.None,
    imeAction = ImeAction.Next,
)

/** A field that shows [date] and opens Android's date picker when tapped. */
@Composable
internal fun DateField(
    @StringRes label: Int,
    date: LocalDate,
    onPick: (LocalDate) -> Unit,
    error: String? = null,
    modifier: Modifier = Modifier,
    note: String? = null,
) {
    var isPicking by remember { mutableStateOf(false) }
    TappableField(label, formatGermanDate(date), onTap = { isPicking = true }, error = error, note = note, modifier = modifier)
    if (isPicking) {
        DatePickerFor(date, onPick = { picked -> onPick(picked).also { isPicking = false } }, onCancel = { isPicking = false })
    }
}

/** A field that shows [time], or `--:--` while it is not set, and opens Android's clock when tapped. */
@Composable
internal fun TimeField(
    @StringRes label: Int,
    time: LocalTime?,
    timeOnEmptyClock: LocalTime,
    onPick: (LocalTime) -> Unit,
    error: String?,
    modifier: Modifier = Modifier,
    note: String? = null,
) {
    var isPicking by remember { mutableStateOf(false) }
    val shown = time?.let(::formatGermanTime) ?: stringResource(R.string.form_time_unset)
    TappableField(label, shown, onTap = { isPicking = true }, error = error, note = note, modifier = modifier)
    if (isPicking) {
        TimePickerFor(time ?: timeOnEmptyClock, onPick = { picked -> onPick(picked).also { isPicking = false } }, onCancel = { isPicking = false })
    }
}

/** A field that cannot be typed into: a tap on it calls [onTap], which opens a picker. */
@Composable
private fun TappableField(
    @StringRes label: Int,
    shown: String,
    onTap: () -> Unit,
    error: String?,
    modifier: Modifier = Modifier,
    note: String? = null,
) {
    val labelText = stringResource(label)
    Column(modifier = modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = shown,
                onValueChange = {},
                readOnly = true,
                label = { Text(labelText) },
                isError = error != null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(onClickLabel = labelText, onClick = onTap),
            )
        }
        // Below the box that catches the tap, so the message is not part of the tappable area.
        when {
            error != null -> TextBelow(error, MaterialTheme.colorScheme.error)
            note != null -> TextBelow(note, MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A message or note below a field that shows no supporting text of its own, styled as a text field's own. */
@Composable
internal fun TextBelow(message: String, color: Color) {
    Text(
        text = message,
        color = color,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(start = ERROR_TEXT_INDENT, top = ERROR_TEXT_GAP),
    )
}

/** A box that keeps a value entered for this invoice also for later ones; its [label] can be tapped too. */
@Composable
internal fun KeepBox(label: String, isKeeping: Boolean, onChoose: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChoose(!isKeeping) },
    ) {
        Checkbox(checked = isKeeping, onCheckedChange = onChoose)
        Text(label)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerFor(date: LocalDate, onPick: (LocalDate) -> Unit, onCancel: () -> Unit) {
    // Android's date picker counts in milliseconds since 1970 in UTC.
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        onDismissRequest = onCancel,
        confirmButton = {
            TextButton(onClick = {
                val millis = pickerState.selectedDateMillis
                if (millis == null) onCancel() else onPick(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
            }) { Text(stringResource(R.string.form_picker_confirm)) }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.form_picker_cancel)) } },
    ) {
        DatePicker(state = pickerState, title = { Text(stringResource(R.string.form_pick_date), Modifier.padding(PICKER_TITLE_PADDING)) })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerFor(time: LocalTime, onPick: (LocalTime) -> Unit, onCancel: () -> Unit) {
    val pickerState = rememberTimePickerState(initialHour = time.hour, initialMinute = time.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onCancel,
        confirmButton = {
            TextButton(onClick = { onPick(LocalTime.of(pickerState.hour, pickerState.minute)) }) {
                Text(stringResource(R.string.form_picker_confirm))
            }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.form_picker_cancel)) } },
        text = { TimePicker(state = pickerState) },
    )
}
