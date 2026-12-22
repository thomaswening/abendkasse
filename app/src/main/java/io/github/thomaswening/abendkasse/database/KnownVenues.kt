package io.github.thomaswening.abendkasse.database

import io.github.thomaswening.abendkasse.invoice.Client
import io.github.thomaswening.abendkasse.invoice.Fee
import io.github.thomaswening.abendkasse.invoice.PostalAddress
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
internal data class KnownVenue(val id: Long, val name: String, val city: String)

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
 * The venues and clients the invoice form offers to pick from, and the past invoices it suggests values from
 * ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011),
 * [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014),
 * [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)).
 */
internal class KnownVenues(private val database: AbendkasseDatabase) {

    /** Every venue, the most recently invoiced first. */
    suspend fun mostRecentFirst(): List<KnownVenue> =
        database.venues().mostRecentFirst().map { row -> KnownVenue(row.id, row.name, row.city) }

    /** Every client, in the order of their names. */
    suspend fun clients(): List<KnownClient> = database.clients().byName().map { row -> row.toKnownClient() }

    /** Every invoice issued, the highest number first, which is the last one. Decided by Thomas, 22 December 2026. */
    suspend fun pastInvoices(): List<PastInvoice> = database.invoices().pastInvoices().map { row -> row.toPastInvoice() }
}

private fun ClientRow.toKnownClient(): KnownClient =
    KnownClient(id, Client(name, PostalAddress(address.street, address.postalCode, address.city)), email)

private fun PastInvoiceRow.toPastInvoice(): PastInvoice =
    PastInvoice(venueId, clientId, venueName, eventName, gigDate, gigStart, gigEnd, feeKind.feeOf(feeCents))
