package io.github.thomaswening.abendkasse.form

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.database.KnownClient
import io.github.thomaswening.abendkasse.database.KnownVenue
import io.github.thomaswening.abendkasse.invoice.IssuedNumbers
import io.github.thomaswening.abendkasse.invoice.formatEuro
import io.github.thomaswening.abendkasse.invoice.formatGermanDate
import io.github.thomaswening.abendkasse.invoice.formatGermanTime
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

private val SCREEN_PADDING = 24.dp
private val FIELD_SPACING = 12.dp

/** Material's indent and gap for a text field's supporting text, for the messages below the tappable fields. */
private val ERROR_TEXT_INDENT = 16.dp
private val ERROR_TEXT_GAP = 4.dp

private const val MINUTES_PER_HOUR = 60L

/** Where the clock of the time picker starts while no start time is set: a usual start of a club gig. */
private val START_ON_EMPTY_CLOCK: LocalTime = LocalTime.of(22, 0)

/** Where the clock of the time picker starts while no end time is set. */
private val END_ON_EMPTY_CLOCK: LocalTime = LocalTime.of(3, 0)

/**
 * The invoice form: one screen with the [gig data](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#gig-data),
 * the item line and the invoice date
 * ([REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)).
 * [knownVenues] and [knownClients] are offered to pick from; [issuedNumbers] propose and check the number. Every
 * change goes to [onChange]. Back calls [onBack] without a question, because every entry is kept as a draft
 * ([REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051)).
 * [title] names the screen; [onDelete] deletes the draft, or is null while there is none
 * ([REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052)). The button calls
 * [onGenerate] once the form passes its checks
 * ([REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016)) and, for an item
 * line that leaves out the gig data, the performer has confirmed
 * ([REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006)). [today] decides
 * which gig date lies in the future.
 */
@Composable
internal fun InvoiceFormScreen(
    state: InvoiceFormState,
    knownVenues: List<KnownVenue>,
    knownClients: List<KnownClient>,
    issuedNumbers: IssuedNumbers,
    today: LocalDate,
    onChange: (InvoiceFormState) -> Unit,
    onGenerate: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    @StringRes title: Int = R.string.form_title,
    onDelete: (() -> Unit)? = null,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    var isAskingAboutItemLine by remember { mutableStateOf(false) }
    val requesters = remember { FieldRequesters() }
    val scope = rememberCoroutineScope()
    BackHandler(onBack = onBack)
    if (isAskingAboutItemLine) {
        ItemLineQuestion(
            onGenerate = {
                isAskingAboutItemLine = false
                onGenerate()
            },
            onCheckLine = {
                isAskingAboutItemLine = false
                scope.launch { requesters.itemLine.bringIntoView() }
            },
        )
    }
    val generate: () -> Unit = {
        val checked = state.afterGenerateTapped()
        onChange(checked)
        val firstProblem = checked.problems(issuedNumbers, today).keys.firstOrNull()
        when {
            firstProblem != null -> {
                scope.launch { requesters.of(firstProblem).bringIntoView() }
            }
            checked.doesItemLineOmitGigData -> isAskingAboutItemLine = true
            else -> onGenerate()
        }
    }
    val fields = FieldContext(state, state.shownProblems(issuedNumbers, today), state.notes(today), issuedNumbers, requesters, onChange)
    Scaffold(
        modifier = modifier.imePadding(),
        topBar = { FormBar(title, onBack, onDelete) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { contentPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(FIELD_SPACING),
            modifier = Modifier
                .padding(contentPadding)
                .verticalScroll(rememberScrollState())
                .padding(SCREEN_PADDING),
        ) {
            VenueField(fields, knownVenues)
            val venue = state.venue
            if (venue is VenueChoice.New && venue.name.isNotBlank()) {
                NewVenueFields(fields, venue, knownClients)
            }
            FormTextField(
                label = R.string.form_event_name,
                text = state.eventName,
                onEdit = { text -> onChange(state.afterEventNameTyped(text)) },
                error = fields.messageFor(FormField.EVENT_NAME),
                modifier = fields.placeOf(FormField.EVENT_NAME),
            )
            DateField(
                label = R.string.form_gig_date,
                date = state.gigDate,
                onPick = { date -> onChange(state.afterGigDatePicked(date)) },
                error = fields.messageFor(FormField.GIG_DATE),
                note = fields.noteFor(FormField.GIG_DATE),
                modifier = fields.placeOf(FormField.GIG_DATE),
            )
            TimeFields(fields)
            FeeFields(fields)
            ItemLineField(state, onChange, Modifier.bringIntoViewRequester(requesters.itemLine))
            DateField(
                label = R.string.form_invoice_date,
                date = state.invoiceDate,
                onPick = { date -> onChange(state.afterInvoiceDatePicked(date)) },
                error = fields.messageFor(FormField.INVOICE_DATE),
                note = fields.noteFor(FormField.INVOICE_DATE),
                modifier = fields.placeOf(FormField.INVOICE_DATE),
            )
            NumberField(fields)
            Button(onClick = generate, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.form_generate))
            }
        }
    }
}

/** Android's usual top bar: the back arrow, the [title] and, while there is a draft, the bin that deletes it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormBar(@StringRes title: Int, onBack: () -> Unit, onDelete: (() -> Unit)?) {
    TopAppBar(
        title = { Text(stringResource(title)) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.form_back),
                )
            }
        },
        actions = {
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(imageVector = Icons.Filled.Delete, contentDescription = stringResource(R.string.form_delete_draft))
                }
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
private fun VenueField(fields: FieldContext, knownVenues: List<KnownVenue>) {
    val state = fields.state
    val onChange = fields.onChange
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
        error = fields.messageFor(FormField.VENUE),
        modifier = fields.placeOf(FormField.VENUE),
    )
}

/**
 * The fields of a new venue: its city and its client, known or new with name and address
 * ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)).
 */
@Composable
private fun NewVenueFields(fields: FieldContext, venue: VenueChoice.New, knownClients: List<KnownClient>) {
    val state = fields.state
    val onChange = fields.onChange
    Text(text = stringResource(R.string.form_new_venue_heading), style = MaterialTheme.typography.titleMedium)
    Text(text = stringResource(R.string.form_new_venue_intro), style = MaterialTheme.typography.bodyMedium)
    FormTextField(
        label = R.string.form_venue_city,
        text = venue.city,
        onEdit = { text -> onChange(state.afterVenueCityTyped(text)) },
        error = fields.messageFor(FormField.VENUE_CITY),
        modifier = fields.placeOf(FormField.VENUE_CITY),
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
        error = fields.messageFor(FormField.CLIENT),
        modifier = fields.placeOf(FormField.CLIENT),
    )
    if (client is ClientChoice.New && client.name.isNotBlank()) {
        NewClientAddressFields(fields, client)
    }
}

@Composable
private fun NewClientAddressFields(fields: FieldContext, client: ClientChoice.New) {
    val state = fields.state
    val onChange = fields.onChange
    FormTextField(
        label = R.string.form_client_street,
        text = client.street,
        onEdit = { text -> onChange(state.afterClientAddressTyped(ClientAddressField.STREET, text)) },
        error = fields.messageFor(FormField.CLIENT_STREET),
        hint = fields.noteFor(FormField.CLIENT_STREET),
        modifier = fields.placeOf(FormField.CLIENT_STREET),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(FIELD_SPACING)) {
        FormTextField(
            label = R.string.form_client_postal_code,
            text = client.postalCode,
            onEdit = { text -> onChange(state.afterClientAddressTyped(ClientAddressField.POSTAL_CODE, text)) },
            keyboardType = KeyboardType.Number,
            error = fields.messageFor(FormField.CLIENT_POSTAL_CODE),
            modifier = fields.placeOf(FormField.CLIENT_POSTAL_CODE).weight(1f),
        )
        FormTextField(
            label = R.string.form_client_city,
            text = client.city,
            onEdit = { text -> onChange(state.afterClientAddressTyped(ClientAddressField.CITY, text)) },
            error = fields.messageFor(FormField.CLIENT_CITY),
            modifier = fields.placeOf(FormField.CLIENT_CITY).weight(2f),
        )
    }
}

/** Start and end time side by side, each picked on Android's clock. */
@Composable
private fun TimeFields(fields: FieldContext) {
    val state = fields.state
    val onChange = fields.onChange
    Row(horizontalArrangement = Arrangement.spacedBy(FIELD_SPACING)) {
        TimeField(
            label = R.string.form_start,
            time = state.start,
            timeOnEmptyClock = START_ON_EMPTY_CLOCK,
            onPick = { time -> onChange(state.afterStartPicked(time)) },
            error = fields.messageFor(FormField.START),
            modifier = fields.placeOf(FormField.START).weight(1f),
        )
        TimeField(
            label = R.string.form_end,
            time = state.end,
            timeOnEmptyClock = END_ON_EMPTY_CLOCK,
            onPick = { time -> onChange(state.afterEndPicked(time)) },
            error = fields.messageFor(FormField.END),
            note = fields.noteFor(FormField.END),
            modifier = fields.placeOf(FormField.END).weight(1f),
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
private fun ItemLineField(state: InvoiceFormState, onChange: (InvoiceFormState) -> Unit, modifier: Modifier) {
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
        modifier = modifier.fillMaxWidth(),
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
    error: String?,
    modifier: Modifier,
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
private fun DateField(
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
private fun TimeField(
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
private fun TextBelow(message: String, color: Color) {
    Text(
        text = message,
        color = color,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(start = ERROR_TEXT_INDENT, top = ERROR_TEXT_GAP),
    )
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
        hint = if (isHourly) calculatedFeeText(state) else null,
        modifier = fields.placeOf(FormField.FEE),
    )
    state.changedVenueRateCents?.let { rateCents ->
        ChangedRateNote(state, rateCents, onTakeOver = { onChange(state.afterVenueRateTakenOver()) })
    }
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
 * Says that the venue's rate is now [venueRateCents] while the draft is still charged at its own rate, and offers to
 * take over the new one ([REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053)).
 */
@Composable
private fun ChangedRateNote(state: InvoiceFormState, venueRateCents: Long, onTakeOver: () -> Unit) {
    val venueRate = formatEuro(venueRateCents)
    val draftRate = formatEuro(state.fee.cents ?: return)
    TextBelow(
        stringResource(R.string.form_rate_changed, state.venue.name, venueRate, draftRate),
        MaterialTheme.colorScheme.onSurfaceVariant,
    )
    TextButton(onClick = onTakeOver) { Text(stringResource(R.string.form_rate_take_over, venueRate)) }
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

/**
 * Asks once before generating an invoice whose item line leaves out the gig date or a set time
 * ([REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006)).
 */
@Composable
private fun ItemLineQuestion(onGenerate: () -> Unit, onCheckLine: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCheckLine,
        title = { Text(stringResource(R.string.form_omits_gig_data_title)) },
        text = { Text(stringResource(R.string.form_omits_gig_data_text)) },
        confirmButton = { TextButton(onClick = onGenerate) { Text(stringResource(R.string.form_omits_gig_data_confirm)) } },
        dismissButton = { TextButton(onClick = onCheckLine) { Text(stringResource(R.string.form_omits_gig_data_cancel)) } },
    )
}
