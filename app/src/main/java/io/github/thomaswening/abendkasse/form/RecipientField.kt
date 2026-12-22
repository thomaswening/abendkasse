package io.github.thomaswening.abendkasse.form

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.database.KnownClient

/** The gap between the dialog and the edges of a narrow screen. */
private val DIALOG_MARGIN = 24.dp

/**
 * Where the email with this invoice goes, with a button to change it: the address of the known [client], or the one
 * entered for this invoice alone. The latter comes with the client's own address and the box that keeps it for the client
 * ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)).
 */
@Composable
internal fun RecipientField(state: InvoiceFormState, client: KnownClient, onChange: (InvoiceFormState) -> Unit) {
    var isEntering by rememberSaveable { mutableStateOf(false) }
    val recipient = state.recipient
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (recipient.isEmpty()) stringResource(R.string.form_recipient_none) else stringResource(R.string.form_recipient, recipient),
                modifier = Modifier
                    .weight(1f)
                    .padding(start = ERROR_TEXT_INDENT),
            )
            ChangeButton(hasRecipient = recipient.isNotEmpty(), onClick = { isEntering = true })
        }
        state.ownRecipient?.let { own ->
            if (client.email.isNotBlank()) {
                TextBelow(stringResource(R.string.form_recipient_stored, client.email), MaterialTheme.colorScheme.onSurfaceVariant)
            }
            KeepBox(
                label = stringResource(if (own.email.isEmpty()) R.string.form_recipient_delete else R.string.form_recipient_keep, client.client.name),
                isKeeping = own.isKeptForClient,
                onChoose = { isKeeping -> onChange(state.afterKeepingRecipientChosen(isKeeping)) },
            )
        }
    }
    if (isEntering) {
        RecipientDialog(
            current = recipient,
            onEnter = { entered ->
                isEntering = false
                onChange(state.afterRecipientEntered(entered))
            },
            onCancel = { isEntering = false },
        )
    }
}

/** "Ändern" or "Hinzufügen", which a screen reader names in full because it reads the button without the text beside it. */
@Composable
private fun ChangeButton(hasRecipient: Boolean, onClick: () -> Unit) {
    val description = stringResource(if (hasRecipient) R.string.form_recipient_change_description else R.string.form_recipient_add_description)
    TextButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = description }) {
        Text(stringResource(if (hasRecipient) R.string.form_recipient_change else R.string.form_recipient_add))
    }
}

/**
 * Asks for the recipient of this invoice's email, starting from [current]. An address that cannot be one is refused below
 * the field; an empty one is not ([REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016)).
 * A tap beside the dialog does not close it, so that a slip loses nothing typed.
 */
@Composable
private fun RecipientDialog(current: String, onEnter: (String) -> Unit, onCancel: () -> Unit) {
    var typed by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(current, TextRange(current.length))) }
    var isEnterTapped by rememberSaveable { mutableStateOf(false) }
    val isRefused = isEnterTapped && !isEmptyOrEmailAddress(typed.text)
    val focusRequester = remember { FocusRequester() }
    val enter = {
        isEnterTapped = true
        if (isEmptyOrEmailAddress(typed.text)) onEnter(typed.text)
    }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    AlertDialog(
        onDismissRequest = onCancel,
        // With the platform's width, a text field in a dialog never settles in Robolectric, so no test could open it.
        properties = DialogProperties(dismissOnClickOutside = false, usePlatformDefaultWidth = false),
        modifier = Modifier.padding(horizontal = DIALOG_MARGIN),
        title = { Text(stringResource(R.string.form_recipient_title)) },
        text = {
            OutlinedTextField(
                value = typed,
                onValueChange = { changed -> typed = changed },
                label = { Text(stringResource(R.string.form_recipient_label)) },
                isError = isRefused,
                supportingText = {
                    Text(stringResource(if (isRefused) R.string.form_client_email_not_an_address else R.string.form_recipient_hint))
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { enter() }),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
            )
        },
        confirmButton = { TextButton(onClick = enter) { Text(stringResource(R.string.form_recipient_done)) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.form_recipient_cancel)) } },
    )
}
