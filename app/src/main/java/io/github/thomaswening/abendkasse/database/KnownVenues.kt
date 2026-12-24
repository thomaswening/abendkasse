package io.github.thomaswening.abendkasse.database

import io.github.thomaswening.abendkasse.invoice.Client
import io.github.thomaswening.abendkasse.invoice.Fee
import io.github.thomaswening.abendkasse.invoice.PostalAddress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.LocalTime

/**
 * A [client](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#client) abendkasse remembers, under its [id].
 * [email] is the address invoices go to, or empty ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)).
 */
internal data class KnownClient(val id: Long, val client: Client, val email: String = "")

/**
 * A [venue](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#venue) abendkasse remembers,
 * under its [id] ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)).
 */
internal data class KnownVenue(val id: Long, val name: String, val city: String) {
    /**
     * Whether [name] and [city], as typed, are this venue's. The two together identify a venue
     * ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)).
     */
    fun isAt(name: String, city: String): Boolean = this.name.isSameNameAs(name) && this.city.isSameNameAs(city)
}

/** Whether [text], as typed, is this name: case and the spaces around it do not count. */
internal fun String.isSameNameAs(text: String): Boolean = trim().equals(text.trim(), ignoreCase = true)

/** A deleted [venue] with the numbers of its [invoices] and its drafts, so that "Rückgängig" can link them again. */
internal data class DeletedVenue(val venue: VenueRow, val invoices: List<IssuedNumberRow>, val draftIds: List<Long>)

/** A deleted [client] with the numbers of its [invoices] and its drafts, as [DeletedVenue]. */
internal data class DeletedClient(val client: ClientRow, val invoices: List<IssuedNumberRow>, val draftIds: List<Long>)

/**
 * What the invoice form can suggest from one issued invoice
 * ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)). [venueId] and [clientId] are null once the
 * venue or the client is deleted. [venueName] is the name the invoice shows.
 */
internal data class PastInvoice(
    val venueId: Long?,
    val clientId: Long?,
    val venueName: String,
    val eventName: String,
    val gigDate: LocalDate,
    val start: LocalTime,
    val end: LocalTime,
    val fee: Fee,
)

/**
 * The stored venues and clients: what the invoice form offers to pick from, with the past invoices it suggests values
 * from, and what their editors list, change and delete
 * ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011),
 * [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014),
 * [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015),
 * [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042)).
 */
internal class KnownVenues(private val database: AbendkasseDatabase) {

    /** Every venue, the most recently invoiced first. */
    suspend fun mostRecentFirst(): List<KnownVenue> =
        database.venues().mostRecentFirst().map { row -> row.toKnownVenue() }

    /** Every client, in the order of their names. */
    suspend fun clients(): List<KnownClient> = database.clients().byName().map { row -> row.toKnownClient() }

    /** Every invoice issued, the highest number first, which is the last one. Decided by Thomas, 22 December 2026. */
    suspend fun pastInvoices(): List<PastInvoice> = database.invoices().pastInvoices().map { row -> row.toPastInvoice() }

    /** Every venue in the order of their names, again after every change. */
    val listedVenues: Flow<List<KnownVenue>> = database.venues().listed().map { rows -> rows.map { row -> row.toKnownVenue() } }

    /** Every client in the order of their names, again after every change. */
    val listedClients: Flow<List<KnownClient>> = database.clients().listed().map { rows -> rows.map { row -> row.toKnownClient() } }

    /** Stores the changed [venue]. Invoices already issued keep their own copy ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)). */
    suspend fun update(venue: KnownVenue) = database.venues().update(VenueRow(venue.id, venue.name, venue.city))

    /** Stores the changed [known] client, as [update] does for a venue. */
    suspend fun update(known: KnownClient) = database.clients().update(known.toRow())

    /** Deletes [venue] and returns it for [restore], or null if it is gone already. */
    suspend fun delete(venue: KnownVenue): DeletedVenue? = database.venues().take(venue.id)

    /** Deletes the [known] client and returns it for [restore], or null if it is gone already. */
    suspend fun delete(known: KnownClient): DeletedClient? = database.clients().take(known.id)

    /** Brings [deleted] back with its links to invoices and drafts. */
    suspend fun restore(deleted: DeletedVenue) = database.venues().restore(deleted)

    /** Brings [deleted] back with its links to invoices and drafts. */
    suspend fun restore(deleted: DeletedClient) = database.clients().restore(deleted)
}

private fun VenueRow.toKnownVenue(): KnownVenue = KnownVenue(id, name, city)

private fun KnownClient.toRow(): ClientRow =
    ClientRow(id, client.name, with(client.address) { AddressColumns(street, postalCode, city) }, email)

private fun ClientRow.toKnownClient(): KnownClient =
    KnownClient(id, Client(name, PostalAddress(address.street, address.postalCode, address.city)), email)

private fun PastInvoiceRow.toPastInvoice(): PastInvoice =
    PastInvoice(venueId, clientId, venueName, eventName, gigDate, gigStart, gigEnd, feeKind.feeOf(feeCents))
