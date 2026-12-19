package io.github.thomaswening.abendkasse.form

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.database.KnownClient
import io.github.thomaswening.abendkasse.database.KnownVenue
import io.github.thomaswening.abendkasse.invoice.formatGermanDate
import io.github.thomaswening.abendkasse.invoice.formatGermanTime
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

private val SCREEN_PADDING = 24.dp
private val FIELD_SPACING = 12.dp

/** Where the clock of the time picker starts while no start time is set: a usual start of a club gig. */
private val START_ON_EMPTY_CLOCK: LocalTime = LocalTime.of(22, 0)

/** Where the clock of the time picker starts while no end time is set. */
private val END_ON_EMPTY_CLOCK: LocalTime = LocalTime.of(3, 0)

/**
 * The invoice form: one screen with the [gig data](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#gig-data),
 * the item line and the invoice date
 * ([REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)).
 * [knownVenues] and [knownClients] are offered to pick from. Every change goes to [onChange]. Back calls [onBack],
 * after asking first when [hasUnsavedChanges]. The fee, the number and the button that generates come in slices
 * 3.2 and 3.3 (docs/roadmap.md).
 */
@Composable
internal fun InvoiceFormScreen(
    state: InvoiceFormState,
    knownVenues: List<KnownVenue>,
    knownClients: List<KnownClient>,
    onChange: (InvoiceFormState) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    hasUnsavedChanges: Boolean = false,
) {
    var isAskingToDiscard by remember { mutableStateOf(false) }
    val leave = { if (hasUnsavedChanges) isAskingToDiscard = true else onBack() }
    BackHandler(onBack = leave)
    if (isAskingToDiscard) {
        DiscardDialog(onDiscard = onBack, onKeep = { isAskingToDiscard = false })
    }
    Scaffold(
        modifier = modifier.imePadding(),
        topBar = { FormBar(onBack = leave) },
    ) { contentPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(FIELD_SPACING),
            modifier = Modifier
                .padding(contentPadding)
                .verticalScroll(rememberScrollState())
                .padding(SCREEN_PADDING),
        ) {
            VenueField(state, knownVenues, onChange)
            val venue = state.venue
            if (venue is VenueChoice.New && venue.name.isNotBlank()) {
                NewVenueFields(state, venue, knownClients, onChange)
            }
            FormTextField(
                label = R.string.form_event_name,
                text = state.eventName,
                onEdit = { text -> onChange(state.afterEventNameTyped(text)) },
            )
            DateField(R.string.form_gig_date, state.gigDate) { date -> onChange(state.afterGigDatePicked(date)) }
            TimeFields(state, onChange)
            ItemLineField(state, onChange)
            DateField(R.string.form_invoice_date, state.invoiceDate) { date -> onChange(state.afterInvoiceDatePicked(date)) }
        }
    }
}

/** Android's usual top bar: the back arrow and the title. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormBar(onBack: () -> Unit) {
    TopAppBar(
        title = { Text(stringResource(R.string.form_title)) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.form_back),
                )
            }
        },
    )
}

/**
 * The venue field. Tapping it lists the known venues, the most recently invoiced first; typing narrows the list
 * ([REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)).
 * A known venue shows its city and client below the field
 * ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)).
 */
@Composable
private fun VenueField(state: InvoiceFormState, knownVenues: List<KnownVenue>, onChange: (InvoiceFormState) -> Unit) {
    val venue = state.venue
    SuggestionField(
        label = R.string.form_venue,
        text = venue.name,
        suggestions = state.venueSuggestions(knownVenues),
        onEdit = { text -> onChange(state.afterVenueTyped(text, knownVenues)) },
        onPick = { picked -> onChange(state.afterVenuePicked(picked)) },
        supportingText = (venue as? VenueChoice.Known)?.let { known ->
            stringResource(R.string.form_venue_known, known.venue.city, known.venue.client.client.name)
        },
        suggestionText = { suggestion -> suggestion.name },
        suggestionDetail = { suggestion -> suggestion.city },
    )
}

/**
 * The fields of a new venue: its city and its client, known or new with name and address
 * ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)).
 */
@Composable
private fun NewVenueFields(
    state: InvoiceFormState,
    venue: VenueChoice.New,
    knownClients: List<KnownClient>,
    onChange: (InvoiceFormState) -> Unit,
) {
    Text(text = stringResource(R.string.form_new_venue_heading), style = MaterialTheme.typography.titleMedium)
    Text(text = stringResource(R.string.form_new_venue_intro), style = MaterialTheme.typography.bodyMedium)
    FormTextField(
        label = R.string.form_venue_city,
        text = venue.city,
        onEdit = { text -> onChange(state.afterVenueCityTyped(text)) },
    )
    val client = venue.client
    SuggestionField(
        label = R.string.form_client,
        text = client.name,
        suggestions = state.clientSuggestions(knownClients),
        onEdit = { text -> onChange(state.afterClientTyped(text, knownClients)) },
        onPick = { picked -> onChange(state.afterClientPicked(picked)) },
        supportingText = (client as? ClientChoice.Known)?.let { known ->
            with(known.client.client.address) { stringResource(R.string.form_client_known, street, postalCode, city) }
        },
        suggestionText = { suggestion -> suggestion.client.name },
        suggestionDetail = { suggestion -> suggestion.client.address.city },
    )
    if (client is ClientChoice.New && client.name.isNotBlank()) {
        NewClientAddressFields(state, client, onChange)
    }
}

@Composable
private fun NewClientAddressFields(state: InvoiceFormState, client: ClientChoice.New, onChange: (InvoiceFormState) -> Unit) {
    FormTextField(
        label = R.string.form_client_street,
        text = client.street,
        onEdit = { text -> onChange(state.afterClientAddressTyped(ClientAddressField.STREET, text)) },
    )
    Row(horizontalArrangement = Arrangement.spacedBy(FIELD_SPACING)) {
        FormTextField(
            label = R.string.form_client_postal_code,
            text = client.postalCode,
            onEdit = { text -> onChange(state.afterClientAddressTyped(ClientAddressField.POSTAL_CODE, text)) },
            keyboardType = KeyboardType.Number,
            modifier = Modifier.weight(1f),
        )
        FormTextField(
            label = R.string.form_client_city,
            text = client.city,
            onEdit = { text -> onChange(state.afterClientAddressTyped(ClientAddressField.CITY, text)) },
            modifier = Modifier.weight(2f),
        )
    }
}

/** Start and end time side by side, each picked on Android's clock. */
@Composable
private fun TimeFields(state: InvoiceFormState, onChange: (InvoiceFormState) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(FIELD_SPACING)) {
        TimeField(
            label = R.string.form_start,
            time = state.start,
            timeOnEmptyClock = START_ON_EMPTY_CLOCK,
            onPick = { time -> onChange(state.afterStartPicked(time)) },
            modifier = Modifier.weight(1f),
        )
        TimeField(
            label = R.string.form_end,
            time = state.end,
            timeOnEmptyClock = END_ON_EMPTY_CLOCK,
            onPick = { time -> onChange(state.afterEndPicked(time)) },
            modifier = Modifier.weight(1f),
        )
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
private fun ItemLineField(state: InvoiceFormState, onChange: (InvoiceFormState) -> Unit) {
    val isEdited = state.itemLineChoice is ItemLineChoice.Edited
    val note = when {
        state.isItemLineOutdated -> R.string.form_item_line_outdated
        state.doesItemLineOmitGigData -> R.string.form_item_line_omits_gig_data
        isEdited -> R.string.form_item_line_edited
        else -> R.string.form_item_line_hint
    }
    OutlinedTextField(
        value = state.itemLine,
        onValueChange = { text -> onChange(state.afterItemLineEdited(text)) },
        label = { Text(stringResource(R.string.form_item_line)) },
        isError = state.isItemLineOutdated,
        supportingText = { Text(stringResource(note)) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
    )
    if (isEdited) {
        TextButton(onClick = { onChange(state.afterItemLineRebuilt()) }) {
            Text(stringResource(R.string.form_item_line_rebuild))
        }
    }
}

/** A text field that offers [suggestions] in a list below it, opened by a tap and narrowed by typing. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <Suggestion> SuggestionField(
    @StringRes label: Int,
    text: String,
    suggestions: List<Suggestion>,
    onEdit: (String) -> Unit,
    onPick: (Suggestion) -> Unit,
    supportingText: String?,
    suggestionText: (Suggestion) -> String,
    suggestionDetail: (Suggestion) -> String,
) {
    var isExpanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = isExpanded && suggestions.isNotEmpty(), onExpandedChange = { isExpanded = it }) {
        OutlinedTextField(
            value = text,
            onValueChange = { typed ->
                isExpanded = true
                onEdit(typed)
            },
            label = { Text(stringResource(label)) },
            supportingText = supportingText?.let { shown -> { Text(shown) } },
            keyboardOptions = wordsKeyboard(KeyboardType.Text),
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
private fun FormTextField(
    @StringRes label: Int,
    text: String,
    onEdit: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = text,
        onValueChange = onEdit,
        label = { Text(stringResource(label)) },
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
private fun DateField(@StringRes label: Int, date: LocalDate, onPick: (LocalDate) -> Unit) {
    var isPicking by remember { mutableStateOf(false) }
    TappableField(label, formatGermanDate(date), onTap = { isPicking = true })
    if (isPicking) {
        DatePickerFor(date, onPick = { picked -> onPick(picked).also { isPicking = false } }, onCancel = { isPicking = false })
    }
}

/** A field that shows [time], or `--:--` while it is not set, and opens Android's clock when tapped. */
@Composable
private fun TimeField(
    @StringRes label: Int,
    time: LocalTime?,
    timeOnEmptyClock: LocalTime,
    onPick: (LocalTime) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isPicking by remember { mutableStateOf(false) }
    val shown = time?.let(::formatGermanTime) ?: stringResource(R.string.form_time_unset)
    TappableField(label, shown, onTap = { isPicking = true }, modifier = modifier)
    if (isPicking) {
        TimePickerFor(time ?: timeOnEmptyClock, onPick = { picked -> onPick(picked).also { isPicking = false } }, onCancel = { isPicking = false })
    }
}

/** A field that cannot be typed into: a tap on it calls [onTap], which opens a picker. */
@Composable
private fun TappableField(@StringRes label: Int, shown: String, onTap: () -> Unit, modifier: Modifier = Modifier) {
    val labelText = stringResource(label)
    Box(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = shown,
            onValueChange = {},
            readOnly = true,
            label = { Text(labelText) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable(onClickLabel = labelText, onClick = onTap),
        )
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
        DatePicker(state = pickerState, title = { Text(stringResource(R.string.form_pick_date), Modifier.padding(SCREEN_PADDING)) })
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

/** Asks before leaving the form with data that would be lost. */
@Composable
private fun DiscardDialog(onDiscard: () -> Unit, onKeep: () -> Unit) {
    AlertDialog(
        onDismissRequest = onKeep,
        title = { Text(stringResource(R.string.form_discard_title)) },
        text = { Text(stringResource(R.string.form_discard_text)) },
        confirmButton = { TextButton(onClick = onDiscard) { Text(stringResource(R.string.form_discard_confirm)) } },
        dismissButton = { TextButton(onClick = onKeep) { Text(stringResource(R.string.form_discard_cancel)) } },
    )
}
