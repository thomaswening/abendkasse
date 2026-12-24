package io.github.thomaswening.abendkasse.form

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.thomaswening.abendkasse.R

/**
 * Where the email with this invoice will go, or that the client has no address. Only shown: a stored client is changed
 * in its own editor ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)).
 */
@Composable
internal fun RecipientLine(recipient: String) {
    val text = if (recipient.isEmpty()) stringResource(R.string.form_recipient_none) else stringResource(R.string.form_recipient, recipient)
    TextBelow(text, MaterialTheme.colorScheme.onSurfaceVariant)
}
