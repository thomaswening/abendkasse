package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.database.KnownClient
import io.github.thomaswening.abendkasse.database.KnownVenue
import io.github.thomaswening.abendkasse.database.PastInvoice
import io.github.thomaswening.abendkasse.profile.ProfileSwitches
import java.time.LocalTime

/**
 * What the last invoice for the venue filled in, each null if it did not, so that the form tells it from what the
 * performer entered ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)).
 */
internal data class PrefilledFromVenue(
    val eventName: String? = null,
    val start: LocalTime? = null,
    val end: LocalTime? = null,
    val clientId: Long? = null,
)

/**
 * What abendkasse remembers for the invoice form: the [venues] and [clients] to pick from and the [pastInvoices], the
 * highest number first. Nobody owns a client or a fee: the form looks up what the last invoice had
 * ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)). [switches] say what it may fill in.
 * Decided by Thomas, 22 December 2026.
 */
internal data class Remembered(
    val venues: List<KnownVenue> = emptyList(),
    val clients: List<KnownClient> = emptyList(),
    val pastInvoices: List<PastInvoice> = emptyList(),
    val switches: ProfileSwitches = ProfileSwitches(),
) {
    /** What the last invoice for the venue with [venueId] fills in; the client always, the rest as [switches] say. */
    fun prefilledFor(venueId: Long?): PrefilledFromVenue {
        val last = invoicesFor(venueId).firstOrNull() ?: return PrefilledFromVenue()
        return PrefilledFromVenue(
            eventName = last.eventName.takeIf { switches.prefillsEventName },
            start = last.start.takeIf { switches.prefillsTimes },
            end = last.end.takeIf { switches.prefillsTimes },
            clientId = last.clientId,
        )
    }

    /** The stored client with [clientId], or null if there is none. */
    fun client(clientId: Long?): KnownClient? = clients.firstOrNull { client -> client.id == clientId }

    /** Every client: those already invoiced for the venue with [venueId] first, the last one on top, then the others by name. */
    fun clientsFor(venueId: Long?): List<KnownClient> {
        val invoiced = invoicesFor(venueId).mapNotNull { invoice -> client(invoice.clientId) }
        return (invoiced + clients).distinct()
    }

    /**
     * The fee of the last invoice for this client at this venue, else of the client's last invoice anywhere, else none.
     * None either while its switch is off.
     */
    fun suggestedFee(clientId: Long?, venueId: Long?): FeeSuggestion? {
        if (clientId == null || !switches.prefillsFee) return null
        val ofClient = pastInvoices.filter { invoice -> invoice.clientId == clientId }
        val last = ofClient.firstOrNull { invoice -> invoice.isFor(venueId) } ?: ofClient.firstOrNull() ?: return null
        val source = FeeSource(last.gigDate, last.eventName, otherVenueName = last.venueName.takeUnless { last.isFor(venueId) })
        return FeeSuggestion(last.fee, source)
    }

    private fun invoicesFor(venueId: Long?): List<PastInvoice> = pastInvoices.filter { invoice -> invoice.isFor(venueId) }
}

/** Whether this invoice was written for the stored venue with [venueId]; a new venue, without an id, has none. */
private fun PastInvoice.isFor(venueId: Long?): Boolean = venueId != null && this.venueId == venueId
