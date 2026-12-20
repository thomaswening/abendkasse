package io.github.thomaswening.abendkasse.database

import io.github.thomaswening.abendkasse.invoice.Client
import io.github.thomaswening.abendkasse.invoice.PostalAddress

/** A [client](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#client) abendkasse remembers, under its [id]. */
internal data class KnownClient(val id: Long, val client: Client)

/**
 * A [venue](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#venue) abendkasse remembers,
 * under its [id], with the [client] it belongs to
 * ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)) and the hourly rate
 * it keeps, if any ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)).
 */
internal data class KnownVenue(
    val id: Long,
    val name: String,
    val city: String,
    val client: KnownClient,
    val hourlyRateCents: Long? = null,
)

/**
 * The venues and clients the invoice form offers to pick from
 * ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011),
 * [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)).
 */
internal class KnownVenues(private val database: AbendkasseDatabase) {

    /** Every venue with its client, the most recently invoiced first. */
    suspend fun mostRecentFirst(): List<KnownVenue> {
        val clients = clients().associateBy { client -> client.id }
        return database.venues().mostRecentFirst().map { venue ->
            KnownVenue(venue.id, venue.name, venue.city, clients.getValue(venue.clientId), venue.hourlyRateCents)
        }
    }

    /** Every client, in the order of their names. */
    suspend fun clients(): List<KnownClient> = database.clients().byName().map { row -> row.toKnownClient() }
}

private fun ClientRow.toKnownClient(): KnownClient =
    KnownClient(id, Client(name, PostalAddress(address.street, address.postalCode, address.city)))
