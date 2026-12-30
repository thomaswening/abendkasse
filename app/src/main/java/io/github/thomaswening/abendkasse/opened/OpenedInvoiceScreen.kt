package io.github.thomaswening.abendkasse.opened

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.components.InvoicePage
import io.github.thomaswening.abendkasse.components.ScreenBar
import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import io.github.thomaswening.abendkasse.invoice.formatGermanDate
import io.github.thomaswening.abendkasse.saving.OpenedInvoice

/** Space around the content and between the page and what stands above and below it. */
private val SCREEN_PADDING = 16.dp

/** Space between two buttons. */
private val BUTTON_SPACING = 8.dp

/** The line around the page, which would otherwise melt into a white screen. */
private val PAGE_BORDER = 1.dp

/**
 * An issued invoice, [opened] from the list: its page and below it "Erneut senden", which calls [onSend], "Korrigieren",
 * which calls [onCorrect] ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)), and
 * "Erneut speichern", which calls [onSaveAgain]. An invoice that was replaced cannot be corrected: a button to the newest one,
 * which calls [onOpenNewest], takes the place of "Korrigieren" ([REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033)).
 * Lines above the page say which invoice replaced this one and if the PDF had to be drawn again. Everything scrolls together, so that the buttons stay
 * reachable on a small screen and with large text.
 */
@Composable
internal fun OpenedInvoiceScreen(
    opened: OpenedInvoice,
    onSend: () -> Unit,
    onCorrect: () -> Unit,
    onOpenNewest: (InvoiceNumber) -> Unit,
    onSaveAgain: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    BackHandler(onBack = onBack)
    Scaffold(
        modifier = modifier,
        topBar = { ScreenBar(stringResource(R.string.opened_title, opened.number), onBack) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { contentPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(SCREEN_PADDING),
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .verticalScroll(rememberScrollState())
                .padding(SCREEN_PADDING),
        ) {
            opened.replacedBy?.let { replacement ->
                val date = formatGermanDate(replacement.invoiceDate)
                Text(
                    text = stringResource(R.string.opened_replaced_by, replacement.number.toString(), date),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (opened.isRedrawn) {
                Text(stringResource(R.string.opened_redrawn), style = MaterialTheme.typography.bodyMedium)
            }
            InvoicePage(
                page = opened.page,
                number = opened.number,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(opened.page.width.toFloat() / opened.page.height)
                    .border(PAGE_BORDER, MaterialTheme.colorScheme.outlineVariant)
                    .clipToBounds(),
            )
            Actions(onSend, onSaveAgain) {
                val newest = opened.newest
                if (opened.replacedBy == null || newest == null) {
                    SecondaryButton(stringResource(R.string.opened_correct), onCorrect)
                } else {
                    SecondaryButton(stringResource(R.string.opened_open_newest, newest.toString())) { onOpenNewest(newest) }
                }
            }
        }
    }
}

/** What the performer can do with the invoice, one button below the other, with [correction] in the middle. */
@Composable
private fun Actions(onSend: () -> Unit, onSaveAgain: () -> Unit, correction: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(BUTTON_SPACING)) {
        Button(onClick = onSend, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.opened_send))
        }
        correction()
        SecondaryButton(stringResource(R.string.opened_save), onSaveAgain)
    }
}

@Composable
private fun SecondaryButton(label: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) { Text(label) }
}
