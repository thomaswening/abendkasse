package io.github.thomaswening.abendkasse.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.database.KnownClient

/**
 * The screen that asks for the details of a new venue, its city and its client, or for those of a new client of a stored
 * venue ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011),
 * [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)). [onEditClient] opens the
 * editor of a stored client, [onDone] is the screen's button.
 */
@Composable
internal fun DetailsPart(fields: FieldContext, remembered: Remembered, onEditClient: (KnownClient) -> Unit, onDone: () -> Unit) {
    val state = fields.state
    if (state.venue is VenueChoice.New) {
        NewVenueFields(fields, remembered, onEditClient)
    } else {
        Text(stringResource(R.string.form_new_client_intro, state.client.name.trim()), style = MaterialTheme.typography.bodyMedium)
    }
    val client = state.client
    if (client is ClientChoice.New && client.name.isNotBlank()) {
        NewClientAddressFields(fields, client)
    }
    Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.form_new_venue_done))
    }
}

/** The city of a new venue and its client, known or new; a known one is changed in its own editor. */
@Composable
private fun NewVenueFields(fields: FieldContext, remembered: Remembered, onEditClient: (KnownClient) -> Unit) {
    val state = fields.state
    Text(text = stringResource(R.string.form_new_venue_intro, state.venue.name.trim()), style = MaterialTheme.typography.bodyMedium)
    FormTextField(
        label = R.string.form_venue_city,
        text = state.venue.city,
        onEdit = { text -> fields.onChange(state.afterVenueCityTyped(text, remembered)) },
        error = fields.messageFor(FormField.VENUE_CITY),
        modifier = fields.placeOf(FormField.VENUE_CITY),
    )
    val isKnownClient = state.client is ClientChoice.Known
    ClientSuggestionField(fields, remembered, supportingText = if (isKnownClient) addressText(state.client) else null)
    if (isKnownClient) RecipientLine(state.recipient)
    EditClientButton(state.client, onEditClient)
}

/**
 * Opens the editor of a stored [client], which changes it for good. A new client has none
 * ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)).
 */
@Composable
internal fun EditClientButton(client: ClientChoice, onEditClient: (KnownClient) -> Unit) {
    if (client !is ClientChoice.Known) return
    TextButton(onClick = { onEditClient(client.known) }) { Text(stringResource(R.string.form_edit_client)) }
}

/**
 * The client field. Tapping it lists the known clients, those already invoiced for the venue first; typing narrows the
 * list ([REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)).
 */
@Composable
internal fun ClientSuggestionField(
    fields: FieldContext,
    remembered: Remembered,
    supportingText: String?,
    onNext: (() -> Unit)? = null,
) {
    val state = fields.state
    SuggestionField(
        label = R.string.form_client,
        text = state.client.name,
        suggestions = state.clientSuggestions(remembered),
        onEdit = { text -> fields.onChange(state.afterClientTyped(text, remembered)) },
        onPick = { picked -> fields.onChange(state.afterClientPicked(picked, remembered)) },
        supportingText = supportingText,
        suggestionText = { suggestion -> suggestion.client.name },
        suggestionDetail = { suggestion -> suggestion.client.address.city },
        error = fields.messageFor(FormField.CLIENT),
        modifier = fields.placeOf(FormField.CLIENT),
        onNext = onNext,
    )
}

/** `Beispielweg 5, 50667 Köln`. */
@Composable
internal fun addressText(choice: ClientChoice): String =
    with(choice.client.address) { stringResource(R.string.form_client_known, street, postalCode, city) }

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
    FormTextField(
        label = R.string.form_client_email,
        text = client.email,
        onEdit = { text -> onChange(state.afterClientEmailTyped(text)) },
        keyboardType = KeyboardType.Email,
        error = fields.messageFor(FormField.CLIENT_EMAIL),
        hint = stringResource(R.string.form_client_email_hint),
        modifier = fields.placeOf(FormField.CLIENT_EMAIL),
    )
}
