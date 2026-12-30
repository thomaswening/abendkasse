package io.github.thomaswening.abendkasse.start

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.database.ListedDraft
import io.github.thomaswening.abendkasse.database.ListedInvoice
import io.github.thomaswening.abendkasse.database.toNumber
import io.github.thomaswening.abendkasse.invoice.formatEuro
import io.github.thomaswening.abendkasse.invoice.formatGermanDate

/** Space between the screen's edge and its title. */
private val TITLE_PADDING = 24.dp

/** Space around the settings button, so that it lines up with the title. */
private val SETTINGS_BUTTON_PADDING = 16.dp

/** Where the list begins: below the title. */
private val LIST_TOP = 80.dp

/** Room below the list's last row for the floating button "Neue Rechnung". */
private val LIST_BOTTOM = 88.dp

/** Space around a section's heading, in line with the rows below it. */
private val HEADING_SIDE_PADDING = 16.dp
private val HEADING_TOP_PADDING = 16.dp

/**
 * The screen the app opens with: the app's name, "Einstellungen", which calls [onOpenSettings], the button
 * "Neue Rechnung", which calls [onNewInvoice] ([REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046)),
 * and the [invoices] abendkasse issued, the newest first, or a note while there are none
 * ([REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033)). A tap on one calls
 * [onOpenInvoice]. [listState] holds how far the list is scrolled.
 * Above them, while there are any, the [drafts], the one edited last first: a tap on one calls [onOpenDraft], its bin
 * [onDeleteDraft] ([REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052)).
 * While [invoices] or [drafts] is null, they are still being read and the list stays empty.
 */
@Composable
internal fun StartScreen(
    invoices: List<ListedInvoice>?,
    onNewInvoice: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    drafts: List<ListedDraft>? = emptyList(),
    onOpenDraft: (ListedDraft) -> Unit = {},
    onDeleteDraft: (ListedDraft) -> Unit = {},
    onOpenInvoice: (ListedInvoice) -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = onNewInvoice) {
                Text(stringResource(R.string.start_new_invoice))
            }
        },
    ) { contentPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(TITLE_PADDING),
            )
            TextButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(SETTINGS_BUTTON_PADDING),
            ) {
                Text(stringResource(R.string.start_settings))
            }
            when {
                invoices == null || drafts == null -> Unit
                invoices.isEmpty() && drafts.isEmpty() -> Text(
                    text = stringResource(R.string.start_no_invoices),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center),
                )
                // Room below the last row, so that "Neue Rechnung" never covers it.
                else -> LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(bottom = LIST_BOTTOM),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = LIST_TOP),
                ) {
                    if (drafts.isNotEmpty()) {
                        draftSection(drafts, onOpenDraft, onDeleteDraft)
                        item(key = R.string.start_invoices) { SectionHeading(R.string.start_invoices) }
                        if (invoices.isEmpty()) {
                            item(key = R.string.start_no_invoices) { NoInvoicesRow() }
                        }
                    }
                    invoiceRows(invoices, onOpenInvoice)
                }
            }
        }
    }
}

/**
 * The section "Entwürfe". Each row names the venue, the event and the gig date, or says which of the first two is
 * missing ([REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052)). One that corrects an
 * invoice names its number instead of the date ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)).
 */
private fun LazyListScope.draftSection(
    drafts: List<ListedDraft>,
    onOpen: (ListedDraft) -> Unit,
    onDelete: (ListedDraft) -> Unit,
) {
    item(key = R.string.start_drafts) { SectionHeading(R.string.start_drafts) }
    items(drafts, key = { draft -> "draft ${draft.id}" }) { draft ->
        val venueName = draft.venueName.ifBlank { stringResource(R.string.start_draft_without_venue) }
        ListItem(
            headlineContent = { Text(venueName) },
            supportingContent = {
                val eventName = draft.eventName.ifBlank { stringResource(R.string.start_draft_without_event) }
                val corrected = draft.corrected
                val text = if (corrected == null) {
                    stringResource(R.string.start_draft_event_and_date, eventName, formatGermanDate(draft.gigDate))
                } else {
                    stringResource(R.string.start_draft_correction, corrected.toNumber().toString(), eventName)
                }
                Text(text)
            },
            trailingContent = {
                IconButton(onClick = { onDelete(draft) }) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.start_delete_draft, venueName),
                    )
                }
            },
            modifier = Modifier.clickable { onOpen(draft) },
        )
    }
}

@Composable
private fun SectionHeading(@StringRes text: Int) {
    Text(
        text = stringResource(text),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(start = HEADING_SIDE_PADDING, end = HEADING_SIDE_PADDING, top = HEADING_TOP_PADDING)
            .semantics { heading() },
    )
}

/** Says below the drafts that no invoice was issued yet. */
@Composable
private fun NoInvoicesRow() {
    ListItem(
        headlineContent = {
            Text(stringResource(R.string.start_no_invoices), color = MaterialTheme.colorScheme.onSurfaceVariant)
        },
    )
}

/**
 * One row per invoice: venue, number and date, and what the client pays. A replaced one names the number that replaced it
 * ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)). A tap on it calls [onOpen].
 */
private fun LazyListScope.invoiceRows(invoices: List<ListedInvoice>, onOpen: (ListedInvoice) -> Unit) {
    items(invoices, key = { invoice -> invoice.number.toString() }) { invoice ->
        ListItem(
            headlineContent = { Text(invoice.venueName) },
            supportingContent = {
                val date = formatGermanDate(invoice.invoiceDate)
                Column {
                    Text(stringResource(R.string.start_invoice_number_and_date, invoice.number.toString(), date))
                    invoice.replacedBy?.let { number -> Text(stringResource(R.string.start_invoice_replaced_by, number.toString())) }
                }
            },
            trailingContent = { Text(formatEuro(invoice.totalCents), style = MaterialTheme.typography.bodyLarge) },
            modifier = Modifier.clickable { onOpen(invoice) },
        )
    }
}
