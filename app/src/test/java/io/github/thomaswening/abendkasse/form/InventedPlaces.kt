package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.database.KnownClient
import io.github.thomaswening.abendkasse.database.KnownVenue
import io.github.thomaswening.abendkasse.database.LastInvoice
import io.github.thomaswening.abendkasse.invoice.Client
import io.github.thomaswening.abendkasse.invoice.INVENTED_CLIENT
import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import io.github.thomaswening.abendkasse.invoice.IssuedNumbers
import io.github.thomaswening.abendkasse.invoice.ItemLineTemplate
import io.github.thomaswening.abendkasse.invoice.PostalAddress
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/*
 * Invented venues and clients for the invoice form's tests
 * (REQ-024: https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-024).
 */

internal val EXAMPLE_EVENTS = KnownClient(id = 1, client = INVENTED_CLIENT)

internal val NORD_BOOKING = KnownClient(
    id = 2,
    client = Client("Nord Booking UG", PostalAddress(street = "Hafenstraße 3", postalCode = "20457", city = "Hamburg")),
)

internal val CLUB_EXAMPLE = KnownVenue(id = 1, name = "Club Example", city = "Hamburg", client = EXAMPLE_EVENTS)
internal val BAR_EXAMPLE = KnownVenue(id = 2, name = "Bar Example", city = "Köln", client = EXAMPLE_EVENTS)
/** A venue that pays by the hour, 50,00 EUR. */
internal val HALLE_NORD = KnownVenue(id = 3, name = "Halle Nord", city = "Hamburg", client = NORD_BOOKING, hourlyRateCents = 5_000)

/** [CLUB_EXAMPLE] after an invoice over a flat fee of 250,00 EUR, with every switch for pre-filling on. */
internal val CLUB_WITH_LAST_INVOICE = CLUB_EXAMPLE.copy(
    lastInvoice = LastInvoice("Example Night", start = LocalTime.of(23, 0), end = LocalTime.of(4, 0), flatFeeCents = 25_000),
)

/** The client [EXAMPLE_EVENTS] with an email address. */
internal val EXAMPLE_EVENTS_WITH_EMAIL = EXAMPLE_EVENTS.copy(email = "buchhaltung@example.com")

/** [CLUB_EXAMPLE] and [BAR_EXAMPLE], whose client has an email address. */
internal val CLUB_WITH_EMAIL = CLUB_EXAMPLE.copy(client = EXAMPLE_EVENTS_WITH_EMAIL)
internal val BAR_WITH_EMAIL = BAR_EXAMPLE.copy(client = EXAMPLE_EVENTS_WITH_EMAIL)

/** The known venues, the most recently invoiced first, as the database gives them. */
internal val KNOWN_VENUES = listOf(BAR_EXAMPLE, CLUB_EXAMPLE, HALLE_NORD)

/** The known clients, by name. */
internal val KNOWN_CLIENTS = listOf(EXAMPLE_EVENTS, NORD_BOOKING)

/** The day of the invented invoices. */
internal val TODAY: LocalDate = LocalDate.of(2026, 9, 20)

/** The empty form, opened on the evening of [TODAY]. */
internal val EMPTY_FORM = InvoiceFormState.startingAt(TODAY.atTime(21, 0), ItemLineTemplate.DEFAULT)

/** The empty form opened at [now]. */
internal fun formOpenedAt(now: LocalDateTime): InvoiceFormState = InvoiceFormState.startingAt(now, ItemLineTemplate.DEFAULT)

/** The numbers issued so far in the invented year: 2026-001 to 2026-005, so the next proposal is 2026-006. */
internal val ISSUED_NUMBERS = IssuedNumbers((1..5).map { sequence -> InvoiceNumber(2026, sequence) }.toSet())

/** A form that passes every check: a known venue, the gig of last night from 23:00 to 01:00, a flat fee of 300 EUR. */
internal val COMPLETE_FORM = EMPTY_FORM
    .afterVenuePicked(CLUB_EXAMPLE)
    .afterEventNameTyped("Example Night")
    .afterGigDatePicked(TODAY.minusDays(1))
    .afterStartPicked(LocalTime.of(23, 0))
    .afterEndPicked(LocalTime.of(1, 0))
    .afterFeeTyped("300")

/** [COMPLETE_FORM] for a venue that pays by the hour, at its rate of 50,00 EUR. */
internal val COMPLETE_HOURLY_FORM = COMPLETE_FORM.afterFeeTyped("").afterVenuePicked(HALLE_NORD)

/** [COMPLETE_FORM] for a new event, with 300 EUR typed before the venue was picked, which got an invoice over 250,00 EUR last. */
internal val FORM_WITH_FEE_TYPED_BEFORE_VENUE = COMPLETE_FORM.afterVenueTyped("", KNOWN_VENUES).afterVenuePicked(CLUB_WITH_LAST_INVOICE)

/** [COMPLETE_FORM] with a new venue whose new client has a full address. */
internal val COMPLETE_FORM_WITH_NEW_CLIENT = COMPLETE_FORM
    .afterVenueTyped("Keller Example", KNOWN_VENUES)
    .afterVenueCityTyped("Bremen")
    .afterClientTyped("Keller Kultur e. V.", KNOWN_CLIENTS)
    .afterClientAddressTyped(ClientAddressField.STREET, "Kellerweg 1")
    .afterClientAddressTyped(ClientAddressField.POSTAL_CODE, "28195")
    .afterClientAddressTyped(ClientAddressField.CITY, "Bremen")

/** [COMPLETE_FORM] for [CLUB_WITH_EMAIL], whose invoice goes to an address of its own. */
internal val FORM_WITH_OWN_RECIPIENT = COMPLETE_FORM.afterVenuePicked(CLUB_WITH_EMAIL).afterRecipientEntered("kasse@example.org")

/** A draft at 50,00 EUR an hour for a venue whose rate is 60,00 EUR by now. */
internal val FORM_WITH_CHANGED_RATE =
    COMPLETE_HOURLY_FORM.copy(venue = VenueChoice.Known(HALLE_NORD.copy(hourlyRateCents = 6_000)))

/**
 * A form with every note a new venue can have at once: a street without a number, a gig of 23 hours, and an item line
 * that names neither the date nor the times. A changed rate needs a known venue, see [FORM_WITH_CHANGED_RATE].
 */
internal val FORM_WITH_EVERY_NOTE = COMPLETE_FORM_WITH_NEW_CLIENT
    .afterClientAddressTyped(ClientAddressField.STREET, "Am Markt")
    .afterStartPicked(LocalTime.of(22, 0))
    .afterEndPicked(LocalTime.of(21, 0))
    .afterItemLineEdited("DJ-Set in zwei Teilen")
