package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.database.KnownClient
import io.github.thomaswening.abendkasse.database.KnownVenue
import io.github.thomaswening.abendkasse.database.PastInvoice
import io.github.thomaswening.abendkasse.invoice.Client
import io.github.thomaswening.abendkasse.invoice.Fee
import io.github.thomaswening.abendkasse.invoice.INVENTED_CLIENT
import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import io.github.thomaswening.abendkasse.invoice.IssuedNumbers
import io.github.thomaswening.abendkasse.invoice.ItemLineTemplate
import io.github.thomaswening.abendkasse.invoice.PostalAddress
import io.github.thomaswening.abendkasse.profile.ProfileSwitches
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

/** The client [EXAMPLE_EVENTS] with an email address. */
internal val EXAMPLE_EVENTS_WITH_EMAIL = EXAMPLE_EVENTS.copy(email = "buchhaltung@example.com")

internal val CLUB_EXAMPLE = KnownVenue(id = 1, name = "Club Example", city = "Hamburg")
internal val BAR_EXAMPLE = KnownVenue(id = 2, name = "Bar Example", city = "Köln")
internal val HALLE_NORD = KnownVenue(id = 3, name = "Halle Nord", city = "Hamburg")

/** Two venues of the same name, which only the city tells apart. */
internal val STADTHALLE_KIEL = KnownVenue(id = 4, name = "Stadthalle", city = "Kiel")
internal val STADTHALLE_LUEBECK = KnownVenue(id = 5, name = "Stadthalle", city = "Lübeck")

/** An invoice for a night at [CLUB_EXAMPLE] from 23:00 to 04:00, over a flat fee of 250,00 EUR. */
internal val CLUB_NIGHT = PastInvoice(
    venueId = CLUB_EXAMPLE.id,
    clientId = EXAMPLE_EVENTS.id,
    venueName = CLUB_EXAMPLE.name,
    eventName = "Example Night",
    gigDate = LocalDate.of(2026, 9, 5),
    start = LocalTime.of(23, 0),
    end = LocalTime.of(4, 0),
    fee = Fee.Flat(cents = 25_000),
)

/** An invoice for a night at [HALLE_NORD], charged at 50,00 EUR an hour. */
internal val HALLE_NIGHT = CLUB_NIGHT.copy(
    venueId = HALLE_NORD.id,
    clientId = NORD_BOOKING.id,
    venueName = HALLE_NORD.name,
    eventName = "Hafenrave",
    gigDate = LocalDate.of(2026, 8, 29),
    fee = Fee.Hourly(rateCents = 5_000),
)

/**
 * What abendkasse remembers after [CLUB_NIGHT], the last invoice, and [HALLE_NIGHT]. [BAR_EXAMPLE] has no invoice left.
 * The switches are the ones after installation: only the fee is filled in.
 */
internal val REMEMBERED = Remembered(
    venues = listOf(BAR_EXAMPLE, CLUB_EXAMPLE, HALLE_NORD),
    clients = listOf(EXAMPLE_EVENTS, NORD_BOOKING),
    pastInvoices = listOf(CLUB_NIGHT, HALLE_NIGHT),
)

/** [REMEMBERED] with every switch for pre-filling on. */
internal val REMEMBERED_WITH_EVERY_SWITCH =
    REMEMBERED.copy(switches = ProfileSwitches(prefillsFee = true, prefillsEventName = true, prefillsTimes = true))

/** [REMEMBERED], where the client of [CLUB_NIGHT] has an email address. */
internal val REMEMBERED_WITH_EMAIL = REMEMBERED.copy(clients = listOf(EXAMPLE_EVENTS_WITH_EMAIL, NORD_BOOKING))

/** [REMEMBERED] with [STADTHALLE_KIEL] stored. */
internal val REMEMBERED_WITH_ONE_STADTHALLE = REMEMBERED.copy(venues = REMEMBERED.venues + STADTHALLE_KIEL)

/** [REMEMBERED] with both venues called "Stadthalle" stored. */
internal val REMEMBERED_WITH_TWO_STADTHALLEN = REMEMBERED.copy(venues = REMEMBERED.venues + STADTHALLE_KIEL + STADTHALLE_LUEBECK)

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
    .afterVenuePicked(CLUB_EXAMPLE, REMEMBERED)
    .afterEventNameTyped("Example Night")
    .afterGigDatePicked(TODAY.minusDays(1))
    .afterStartPicked(LocalTime.of(23, 0))
    .afterEndPicked(LocalTime.of(1, 0))
    .afterFeeTyped("300")

/** [COMPLETE_FORM] for the venue of [HALLE_NIGHT], at its rate of 50,00 EUR. */
internal val COMPLETE_HOURLY_FORM = COMPLETE_FORM.afterFeeTyped("").afterVenuePicked(HALLE_NORD, REMEMBERED)

/** [COMPLETE_FORM] for a new event, with 300 EUR typed before the venue of [CLUB_NIGHT] was picked. */
internal val FORM_WITH_FEE_TYPED_BEFORE_VENUE = COMPLETE_FORM.afterVenueTyped("", REMEMBERED).afterVenuePicked(CLUB_EXAMPLE, REMEMBERED)

/** [COMPLETE_FORM] for the stored venue, going to a new client with a full address. */
internal val COMPLETE_FORM_WITH_OTHER_CLIENT = COMPLETE_FORM
    .afterClientTyped("Keller Kultur e. V.", REMEMBERED)
    .afterClientAddressTyped(ClientAddressField.STREET, "Kellerweg 1")
    .afterClientAddressTyped(ClientAddressField.POSTAL_CODE, "28195")
    .afterClientAddressTyped(ClientAddressField.CITY, "Bremen")

/** [COMPLETE_FORM] with a new venue whose new client has a full address. */
internal val COMPLETE_FORM_WITH_NEW_CLIENT = COMPLETE_FORM
    .afterVenueTyped("Keller Example", REMEMBERED)
    .afterVenueCityTyped("Bremen", REMEMBERED)
    .afterClientTyped("Keller Kultur e. V.", REMEMBERED)
    .afterClientAddressTyped(ClientAddressField.STREET, "Kellerweg 1")
    .afterClientAddressTyped(ClientAddressField.POSTAL_CODE, "28195")
    .afterClientAddressTyped(ClientAddressField.CITY, "Bremen")

/**
 * A form with every note a new venue can have at once: a street without a number, a gig of 23 hours, and an item line
 * that names neither the date nor the times.
 */
internal val FORM_WITH_EVERY_NOTE = COMPLETE_FORM_WITH_NEW_CLIENT
    .afterClientAddressTyped(ClientAddressField.STREET, "Am Markt")
    .afterStartPicked(LocalTime.of(22, 0))
    .afterEndPicked(LocalTime.of(21, 0))
    .afterItemLineEdited("DJ-Set in zwei Teilen")
