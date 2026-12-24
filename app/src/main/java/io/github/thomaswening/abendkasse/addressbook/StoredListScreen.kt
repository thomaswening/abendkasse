package io.github.thomaswening.abendkasse.addressbook

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.components.ScreenBar
import io.github.thomaswening.abendkasse.database.KnownClient
import io.github.thomaswening.abendkasse.database.KnownVenue

private val EMPTY_TEXT_PADDING = 24.dp

/** One row of a stored list: the [name], and the [detail] that tells two of the same name apart. */
private data class StoredRow(val id: Long, val name: String, val detail: String, val onOpen: () -> Unit, val onDelete: () -> Unit)

/**
 * The stored [venues], each with its city, or null while they are being read. A tap on one calls [onOpen], its bin
 * [onDelete] ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042)).
 */
@Composable
internal fun VenuesScreen(
    venues: List<KnownVenue>?,
    onOpen: (KnownVenue) -> Unit,
    onDelete: (KnownVenue) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) = StoredListScreen(
    title = R.string.venues_title,
    emptyText = R.string.venues_empty,
    rows = venues?.map { venue -> StoredRow(venue.id, venue.name, venue.city, { onOpen(venue) }, { onDelete(venue) }) },
    onBack = onBack,
    modifier = modifier,
    snackbarHostState = snackbarHostState,
)

/** The stored [clients], each with its address, as [VenuesScreen] shows the venues. */
@Composable
internal fun ClientsScreen(
    clients: List<KnownClient>?,
    onOpen: (KnownClient) -> Unit,
    onDelete: (KnownClient) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) = StoredListScreen(
    title = R.string.clients_title,
    emptyText = R.string.clients_empty,
    rows = clients?.map { known ->
        val address = with(known.client.address) { stringResource(R.string.form_client_known, street, postalCode, city) }
        StoredRow(known.id, known.client.name, address, { onOpen(known) }, { onDelete(known) })
    },
    onBack = onBack,
    modifier = modifier,
    snackbarHostState = snackbarHostState,
)

@Composable
private fun StoredListScreen(
    @StringRes title: Int,
    @StringRes emptyText: Int,
    rows: List<StoredRow>?,
    onBack: () -> Unit,
    modifier: Modifier,
    snackbarHostState: SnackbarHostState,
) {
    BackHandler(onBack = onBack)
    Scaffold(
        modifier = modifier,
        topBar = { ScreenBar(title, onBack) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { contentPadding ->
        if (rows != null && rows.isEmpty()) {
            Text(
                text = stringResource(emptyText),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(contentPadding)
                    .padding(EMPTY_TEXT_PADDING),
            )
        } else {
            // Not drawn when empty: it would lie over the text and hide it from a screen reader.
            LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize()) {
                items(rows.orEmpty(), key = { row -> row.id }) { row -> StoredItem(row) }
            }
        }
    }
}

@Composable
private fun StoredItem(row: StoredRow) {
    ListItem(
        headlineContent = { Text(row.name) },
        supportingContent = { Text(row.detail) },
        trailingContent = {
            IconButton(onClick = row.onDelete) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.stored_delete, row.name, row.detail),
                )
            }
        },
        modifier = Modifier.clickable(onClick = row.onOpen),
    )
}
