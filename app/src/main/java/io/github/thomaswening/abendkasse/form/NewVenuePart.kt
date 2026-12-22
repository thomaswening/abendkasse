package io.github.thomaswening.abendkasse.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.database.KnownClient

/**
 * The screen that asks for the city of a new [venue] and its client, known or new with name and address
 * ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011),
 * [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)), for a new client also its email address
 * ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)); for a known one, that address can be changed. [onDone] is its button.
 */
@Composable
internal fun NewVenuePart(fields: FieldContext, venue: VenueChoice.New, knownClients: List<KnownClient>, onDone: () -> Unit) {
    val state = fields.state
    val onChange = fields.onChange
    Text(text = stringResource(R.string.form_new_venue_intro, venue.name.trim()), style = MaterialTheme.typography.bodyMedium)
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
    if (client is ClientChoice.Known) {
        RecipientField(state, client.client, onChange)
    }
    Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.form_new_venue_done))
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
