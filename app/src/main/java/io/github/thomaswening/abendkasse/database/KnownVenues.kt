package io.github.thomaswening.abendkasse.database

import io.github.thomaswening.abendkasse.invoice.Client
import io.github.thomaswening.abendkasse.invoice.PostalAddress
import java.time.LocalTime

/**
 * A [client](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#client) abendkasse remembers, under its [id].
 * [email] is the address invoices go to, or empty ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)).
 */
internal data class KnownClient(val id: Long, val client: Client, val email: String = "")

/**
 * What a venue's last invoice proposes for the next one: its event name, its times and its flat fee
 * ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)). A value that is not to be
 * proposed is null, such as the fee of an invoice charged by the hour: the performer chose not to keep that rate.
 * Decided by Thomas, 22 December 2026.
 */
internal data class LastInvoice(
    val eventName: String? = null,
    val start: LocalTime? = null,
    val end: LocalTime? = null,
    val flatFeeCents: Long? = null,
)

/**
 * A [venue](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#venue) abendkasse remembers,
 * under its [id], with the [client] it belongs to
 * ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)) and the hourly rate
 * it keeps, if any ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)).
 * [lastInvoice] is null for a venue without an invoice.
 */
internal data class KnownVenue(
    val id: Long,
    val name: String,
    val city: String,
    val client: KnownClient,
    val hourlyRateCents: Long? = null,
    val lastInvoice: LastInvoice? = null,
)

/**
 * The venues and clients the invoice form offers to pick from
 * ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011),
 * [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)).
 */
internal class KnownVenues(private val database: AbendkasseDatabase) {

    /**
     * Every venue with its client and its last invoice, the most recently invoiced first. The last invoice is the one
     * with the highest number. Decided by Thomas, 22 December 2026.
     */
    suspend fun mostRecentFirst(): List<KnownVenue> {
        val clients = clients().associateBy { client -> client.id }
        // In the order of their numbers, so that a venue's last invoice replaces its earlier ones.
        val lastInvoices = database.invoices().proposalsByNumber().associateBy { invoice -> invoice.venueId }
        return database.venues().mostRecentFirst().map { venue ->
            KnownVenue(
                id = venue.id,
                name = venue.name,
                city = venue.city,
                client = clients.getValue(venue.clientId),
                hourlyRateCents = venue.hourlyRateCents,
                lastInvoice = lastInvoices[venue.id]?.toLastInvoice(),
            )
        }
    }

    /** Every client, in the order of their names. */
    suspend fun clients(): List<KnownClient> = database.clients().byName().map { row -> row.toKnownClient() }
}

private fun ClientRow.toKnownClient(): KnownClient =
    KnownClient(id, Client(name, PostalAddress(address.street, address.postalCode, address.city)), email)

private fun InvoiceProposalRow.toLastInvoice(): LastInvoice =
    LastInvoice(eventName, gigStart, gigEnd, flatFeeCents = feeCents.takeIf { feeKind == FeeKind.FLAT })
