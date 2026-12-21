package io.github.thomaswening.abendkasse.start

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.ui.unit.dp
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.database.ListedInvoice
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

/**
 * The screen the app opens with: the app's name, "Einstellungen", which calls [onOpenSettings], the button
 * "Neue Rechnung", which calls [onNewInvoice] ([REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046)),
 * and the [invoices] abendkasse issued, the newest first, or a note while there are none
 * ([REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033)).
 * While [invoices] is null, they are still being read and the list stays empty.
 */
@Composable
internal fun StartScreen(
    invoices: List<ListedInvoice>?,
    onNewInvoice: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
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
                invoices == null -> Unit
                invoices.isEmpty() -> Text(
                    text = stringResource(R.string.start_no_invoices),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center),
                )
                else -> InvoiceList(invoices, Modifier.padding(top = LIST_TOP))
            }
        }
    }
}

/** One row per invoice: venue, number and date, and what the client pays. */
@Composable
private fun InvoiceList(invoices: List<ListedInvoice>, modifier: Modifier = Modifier) {
    LazyColumn(
        // Room below the last row, so that "Neue Rechnung" never covers its amount.
        contentPadding = PaddingValues(bottom = LIST_BOTTOM),
        modifier = modifier.fillMaxSize(),
    ) {
        items(invoices, key = { invoice -> invoice.number.toString() }) { invoice ->
            ListItem(
                headlineContent = { Text(invoice.venueName) },
                supportingContent = {
                    val date = formatGermanDate(invoice.invoiceDate)
                    Text(stringResource(R.string.start_invoice_number_and_date, invoice.number.toString(), date))
                },
                trailingContent = { Text(formatEuro(invoice.totalCents), style = MaterialTheme.typography.bodyLarge) },
            )
        }
    }
}
