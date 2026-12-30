package io.github.thomaswening.abendkasse.sending

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.thomaswening.abendkasse.R

/** Beside the title, in line with the rows below it. */
private val TITLE_SIDE_PADDING = 16.dp
private val TITLE_BOTTOM_PADDING = 8.dp

/** Below the last row, apart from the edge of the screen. */
private val BOTTOM_PADDING = 16.dp

/** What the performer did just before the choice. It gives the sheet its [title], which takes the invoice's number. */
internal enum class SendOccasion(@param:StringRes val title: Int) {
    SAVED(R.string.save_done),
    CORRECTED(R.string.correction_done),
    OPENED(R.string.send_title),
}

/**
 * How the invoice [number] goes out: by email to [recipient], or to an address typed there if it is empty, or with any
 * other app ([REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022)).
 * After a save, "Später senden" says that the invoice waits in the list. [onClose] is that choice, and every other way to
 * close the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SendSheet(
    number: String,
    occasion: SendOccasion,
    recipient: String,
    onEmail: () -> Unit,
    onShare: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ModalBottomSheet(
        onDismissRequest = onClose,
        modifier = modifier,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = BOTTOM_PADDING)) {
            Text(
                text = stringResource(occasion.title, number),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = TITLE_SIDE_PADDING, end = TITLE_SIDE_PADDING, bottom = TITLE_BOTTOM_PADDING),
            )
            ChoiceRow(
                icon = Icons.Filled.Email,
                label = stringResource(R.string.send_email),
                detail = if (recipient.isEmpty()) {
                    stringResource(R.string.send_email_without_address)
                } else {
                    stringResource(R.string.send_email_to, recipient)
                },
                onClick = onEmail,
            )
            ChoiceRow(Icons.Filled.Share, stringResource(R.string.send_share), stringResource(R.string.send_share_detail), onShare)
            if (occasion != SendOccasion.OPENED) {
                ChoiceRow(Icons.Filled.DateRange, stringResource(R.string.send_later), stringResource(R.string.send_later_detail), onClose)
            }
        }
    }
}

@Composable
private fun ChoiceRow(icon: ImageVector, label: String, detail: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(label) },
        supportingContent = { Text(detail) },
        leadingContent = { Icon(icon, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
    )
}
