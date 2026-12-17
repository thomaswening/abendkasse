package io.github.thomaswening.abendkasse.start

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.thomaswening.abendkasse.R

/** Space between the screen's edge and its title. */
private val TITLE_PADDING = 24.dp

/**
 * The screen the app opens with. It shows the app's name, a note that there are no invoices yet, and
 * the button "Neue Rechnung", which calls [onNewInvoice]. The list of invoices replaces the note in
 * Phase 3 ([REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046)).
 */
@Composable
internal fun StartScreen(onNewInvoice: () -> Unit, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier,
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
            Text(
                text = stringResource(R.string.start_no_invoices),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}
