package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.database.AddressColumns
import io.github.thomaswening.abendkasse.database.ClientColumns
import io.github.thomaswening.abendkasse.database.DraftContent
import io.github.thomaswening.abendkasse.database.DraftFeeColumns
import io.github.thomaswening.abendkasse.database.FormPart
import io.github.thomaswening.abendkasse.database.KnownClient
import io.github.thomaswening.abendkasse.database.KnownVenue
import io.github.thomaswening.abendkasse.invoice.ItemLineTemplate
import java.time.LocalDate
import io.github.thomaswening.abendkasse.database.FeeKind as StoredFeeKind

/**
 * Every entry of this form as the draft keeps it
 * ([REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051)).
 * A known venue goes by its id, with a copy of its last details for when it is deleted. The invoice date and the
 * number are kept only if the performer changed them
 * ([REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053)).
 */
internal fun InvoiceFormState.toDraftContent(): DraftContent {
    val editedLine = itemLineChoice as? ItemLineChoice.Edited
    return DraftContent(
        venueId = (venue as? VenueChoice.Known)?.venue?.id,
        venueName = venue.name,
        venueCity = venue.city,
        clientId = venue.knownClient?.id,
        client = venue.clientColumns(),
        eventName = eventName,
        gigDate = gigDate,
        isGigDatePicked = isGigDatePicked,
        start = start,
        end = end,
        fee = DraftFeeColumns(
            kind = when (fee.kind) {
                FeeKind.FLAT -> StoredFeeKind.FLAT
                FeeKind.HOURLY -> StoredFeeKind.HOURLY
            },
            flatText = fee.flatText,
            rateText = fee.rateText,
            isKeepingRate = fee.isKeepingRate,
            prefilledRateCents = fee.prefilledRateCents,
            prefilledFlatCents = fee.prefilledFlatCents,
            isTypedBeforeVenue = fee.isTypedBeforeVenue,
        ),
        editedItemLine = editedLine?.text,
        editedItemLineBasis = editedLine?.basis,
        pickedInvoiceDate = invoiceDate.takeIf { isInvoiceDatePicked },
        typedNumber = typedNumber,
        part = part,
        confirmedNotes = confirmedNotes.sorted(),
        clientEmail = ownRecipient?.email ?: venue.clientEmail,
        prefilledEventName = prefilledGig.eventName,
        prefilledStart = prefilledGig.start,
        prefilledEnd = prefilledGig.end,
        isOwnRecipient = ownRecipient != null,
        isKeepingRecipient = ownRecipient?.isKeptForClient == true,
    )
}

/**
 * The form this draft was left in, opened on [today] with the profile's [template]
 * ([REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053)).
 * A venue or client in [knownVenues] and [knownClients] shows its present details; one deleted meanwhile, the last
 * details the draft kept. An invoice date the performer never changed is [today]. The form opens at the part where it
 * was left ([REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052)).
 */
internal fun DraftContent.toForm(
    template: ItemLineTemplate,
    knownVenues: List<KnownVenue>,
    knownClients: List<KnownClient>,
    today: LocalDate,
): InvoiceFormState {
    val venue = venueChoice(knownVenues, knownClients)
    return InvoiceFormState(
        template = template,
        gigDate = gigDate,
        invoiceDate = pickedInvoiceDate ?: today,
        venue = venue,
        eventName = eventName,
        start = start,
        end = end,
        itemLineChoice = itemLineChoice(),
        fee = FeeInput(
            kind = when (fee.kind) {
                StoredFeeKind.FLAT -> FeeKind.FLAT
                StoredFeeKind.HOURLY -> FeeKind.HOURLY
            },
            flatText = fee.flatText,
            rateText = fee.rateText,
            isKeepingRate = fee.isKeepingRate,
            prefilledRateCents = fee.prefilledRateCents,
            prefilledFlatCents = fee.prefilledFlatCents,
            isTypedBeforeVenue = fee.isTypedBeforeVenue,
        ),
        typedNumber = typedNumber,
        isGigDatePicked = isGigDatePicked,
        isInvoiceDatePicked = pickedInvoiceDate != null,
        // A new venue stored meanwhile has nothing left to ask for on its own screen.
        part = if (part == FormPart.NEW_VENUE && venue is VenueChoice.Known) FormPart.GIG else part,
        confirmedNotes = confirmedNotes.toSet(),
        prefilledGig = PrefilledGig(prefilledEventName, prefilledStart, prefilledEnd),
        ownRecipient = ownRecipientFor(venue),
    )
}

/**
 * The recipient entered for this invoice, unless the client of [venue] has the same address by now. An address typed
 * for a new client that another invoice stored meanwhile with a different one stays too, so that nothing typed is lost
 * ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023), [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053)).
 */
private fun DraftContent.ownRecipientFor(venue: VenueChoice): OwnRecipient? {
    val client = venue.knownClient ?: return null
    val isTypedForNewClient = clientId == null && clientEmail.isNotBlank() && isEmptyOrEmailAddress(clientEmail)
    if (!isOwnRecipient && !isTypedForNewClient) return null
    return OwnRecipient(clientEmail.trim(), isKeepingRecipient).takeIf { own -> own.email != client.email }
}

/** The client's name and address as typed, or the last details of a known client. */
private fun VenueChoice.clientColumns(): ClientColumns {
    knownClient?.client?.let { known ->
        return ClientColumns(known.name, with(known.address) { AddressColumns(street, postalCode, city) })
    }
    val typed = (this as? VenueChoice.New)?.client as? ClientChoice.New ?: ClientChoice.New()
    return ClientColumns(typed.name, AddressColumns(typed.street, typed.postalCode, typed.city))
}

private fun DraftContent.itemLineChoice(): ItemLineChoice {
    val text = editedItemLine ?: return ItemLineChoice.FromTemplate
    return ItemLineChoice.Edited(text, basis = editedItemLineBasis.orEmpty())
}

private fun DraftContent.venueChoice(knownVenues: List<KnownVenue>, knownClients: List<KnownClient>): VenueChoice {
    knownVenues.firstOrNull { known -> known.id == venueId }?.let { known -> return VenueChoice.Known(known) }
    val newVenue = VenueChoice.New(venueName, venueCity, clientChoice(knownClients))
    return newVenue.storedMeanwhile(knownVenues)?.let(VenueChoice::Known) ?: newVenue
}

private fun DraftContent.clientChoice(knownClients: List<KnownClient>): ClientChoice {
    knownClients.firstOrNull { known -> known.id == clientId }?.let { known -> return ClientChoice.Known(known) }
    val typed = with(client) { ClientChoice.New(name, address.street, address.postalCode, address.city, clientEmail) }
    val stored = knownClients.firstOrNull { known -> known.client == typed.trimmed() }
    return stored?.let(ClientChoice::Known) ?: typed
}

/**
 * The venue of [knownVenues] that is this new one, stored by another invoice while the draft waited: the same name,
 * city and client. Without it, two drafts for the first weekend at a new venue would store the venue twice.
 */
private fun VenueChoice.New.storedMeanwhile(knownVenues: List<KnownVenue>): KnownVenue? {
    val ownClient = when (val chosen = client) {
        is ClientChoice.Known -> chosen.client.client
        is ClientChoice.New -> chosen.trimmed()
    }
    return knownVenues.firstOrNull { known ->
        known.name == name.trim() && known.city == city.trim() && known.client.client == ownClient
    }
}
