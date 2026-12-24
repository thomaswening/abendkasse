package io.github.thomaswening.abendkasse.addressbook

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.components.DiscardDialog
import io.github.thomaswening.abendkasse.components.ScreenBar
import io.github.thomaswening.abendkasse.database.KnownClient
import io.github.thomaswening.abendkasse.database.KnownVenue
import io.github.thomaswening.abendkasse.form.FIELD_SPACING
import io.github.thomaswening.abendkasse.form.FormProblem
import io.github.thomaswening.abendkasse.form.FormTextField
import kotlinx.coroutines.launch

private val SCREEN_PADDING = 24.dp

/** How much wider the city's field is than the postal code's next to it. */
private const val CITY_WEIGHT = 2f

/**
 * The editor of one stored venue. "Speichern" calls [onSave] once [edit] has no problem next to the [stored] venues, back
 * calls [onBack], after a question if something was changed
 * ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)).
 */
@Composable
internal fun VenueEditorScreen(
    edit: VenueEdit,
    stored: List<KnownVenue>,
    onChange: (VenueEdit) -> Unit,
    onSave: (KnownVenue) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val problems = edit.problems(stored)
    val places = remember { FieldPlaces<VenueField>() }
    val shown = if (edit.isSaveTapped) problems else emptyMap()
    EditorScaffold(
        title = R.string.venue_title,
        note = R.string.editor_note,
        isChanged = edit.isChanged,
        onSave = {
            onChange(edit.copy(isSaveTapped = true))
            val refused = problems.keys.minOrNull()
            if (refused == null) onSave(edit.edited)
            refused
        },
        onBack = onBack,
        places = places,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
    ) {
        FormTextField(
            label = R.string.venue_name,
            text = edit.name,
            onEdit = { text -> onChange(edit.copy(name = text)) },
            error = shown[VenueField.NAME]?.let { stringResource(R.string.form_missing_venue) },
            modifier = places.placeOf(VenueField.NAME),
        )
        FormTextField(
            label = R.string.venue_city,
            text = edit.city,
            onEdit = { text -> onChange(edit.copy(city = text)) },
            error = when (shown[VenueField.CITY]) {
                null -> null
                FormProblem.ALREADY_STORED -> stringResource(R.string.venue_already_stored, edit.name.trim(), edit.city.trim())
                else -> stringResource(R.string.form_missing_venue_city)
            },
            modifier = places.placeOf(VenueField.CITY),
        )
    }
}

/**
 * The editor of one stored client, as [VenueEditorScreen] is for a venue. [isFromInvoice] says whether it was opened from
 * an invoice, to say what the change reaches.
 */
@Composable
internal fun ClientEditorScreen(
    edit: ClientEdit,
    isFromInvoice: Boolean,
    onChange: (ClientEdit) -> Unit,
    onSave: (KnownClient) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val problems = edit.problems
    val places = remember { FieldPlaces<ClientField>() }
    EditorScaffold(
        title = R.string.client_title,
        note = if (isFromInvoice) R.string.editor_note_from_invoice else R.string.editor_note,
        isChanged = edit.isChanged,
        onSave = {
            onChange(edit.copy(isSaveTapped = true))
            val refused = problems.keys.minOrNull()
            if (refused == null) onSave(edit.edited)
            refused
        },
        onBack = onBack,
        places = places,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
    ) {
        ClientFields(edit, shown = if (edit.isSaveTapped) problems else emptyMap(), places, onChange)
    }
}

@Composable
private fun ClientFields(
    edit: ClientEdit,
    shown: Map<ClientField, FormProblem>,
    places: FieldPlaces<ClientField>,
    onChange: (ClientEdit) -> Unit,
) {
    FormTextField(
        label = R.string.client_name,
        text = edit.name,
        onEdit = { text -> onChange(edit.copy(name = text)) },
        error = shown[ClientField.NAME]?.let { stringResource(R.string.form_missing_client) },
        modifier = places.placeOf(ClientField.NAME),
    )
    FormTextField(
        label = R.string.form_client_street,
        text = edit.street,
        onEdit = { text -> onChange(edit.copy(street = text)) },
        error = shown[ClientField.STREET]?.let { stringResource(R.string.form_missing_client_street) },
        hint = if (edit.lacksHouseNumber) stringResource(R.string.form_note_no_house_number) else null,
        modifier = places.placeOf(ClientField.STREET),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(FIELD_SPACING)) {
        FormTextField(
            label = R.string.form_client_postal_code,
            text = edit.postalCode,
            onEdit = { text -> onChange(edit.copy(postalCode = text)) },
            keyboardType = KeyboardType.Number,
            error = when (shown[ClientField.POSTAL_CODE]) {
                null -> null
                FormProblem.NOT_FIVE_DIGITS -> stringResource(R.string.form_client_postal_code_not_five_digits)
                else -> stringResource(R.string.form_missing_client_postal_code)
            },
            modifier = places.placeOf(ClientField.POSTAL_CODE).weight(1f),
        )
        FormTextField(
            label = R.string.form_client_city,
            text = edit.city,
            onEdit = { text -> onChange(edit.copy(city = text)) },
            error = shown[ClientField.CITY]?.let { stringResource(R.string.form_missing_client_city) },
            modifier = places.placeOf(ClientField.CITY).weight(CITY_WEIGHT),
        )
    }
    FormTextField(
        label = R.string.form_client_email,
        text = edit.email,
        onEdit = { text -> onChange(edit.copy(email = text)) },
        keyboardType = KeyboardType.Email,
        error = shown[ClientField.EMAIL]?.let { stringResource(R.string.form_client_email_not_an_address) },
        hint = stringResource(R.string.form_client_email_hint),
        modifier = places.placeOf(ClientField.EMAIL),
    )
}

/** Where each field of an editor is, so that it can scroll to a refused one. */
private class FieldPlaces<Field : Enum<Field>> {
    private val byField = mutableMapOf<Field, BringIntoViewRequester>()

    fun placeOf(field: Field): Modifier = Modifier.bringIntoViewRequester(requesterOf(field))

    suspend fun bringIntoView(field: Field) = requesterOf(field).bringIntoView()

    private fun requesterOf(field: Field): BringIntoViewRequester = byField.getOrPut(field) { BringIntoViewRequester() }
}

/**
 * What both editors share: the bar with "Speichern", the question before changes are lost and, below the [fields], the
 * [note] on what a change reaches. [onSave] returns the first refused field, or null once it has saved.
 */
@Composable
private fun <Field : Enum<Field>> EditorScaffold(
    @StringRes title: Int,
    @StringRes note: Int,
    isChanged: Boolean,
    onSave: () -> Field?,
    onBack: () -> Unit,
    places: FieldPlaces<Field>,
    modifier: Modifier,
    snackbarHostState: SnackbarHostState,
    fields: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    var isAskingToDiscard by remember { mutableStateOf(false) }
    val leave = { if (isChanged) isAskingToDiscard = true else onBack() }
    val save = {
        val refused = onSave()
        if (refused != null) {
            scope.launch {
                // The message below the field only takes its room in the next frame.
                withFrameNanos {}
                places.bringIntoView(refused)
            }
        }
    }
    BackHandler(onBack = leave)
    if (isAskingToDiscard) {
        DiscardDialog(R.string.editor_discard_text, onDiscard = onBack, onKeep = { isAskingToDiscard = false })
    }
    Scaffold(
        modifier = modifier.imePadding(),
        topBar = {
            ScreenBar(title, leave) { TextButton(onClick = { save() }) { Text(stringResource(R.string.editor_save)) } }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { contentPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(FIELD_SPACING),
            modifier = Modifier
                .padding(contentPadding)
                .verticalScroll(rememberScrollState())
                .padding(SCREEN_PADDING),
        ) {
            fields()
            Text(
                text = stringResource(note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
