package io.github.thomaswening.abendkasse.invoice

import io.github.thomaswening.abendkasse.profile.Profile
import java.time.LocalDate
import java.time.LocalTime

/*
 * Invoices of invented data, for the unit tests and the emulator test alike
 * (REQ-024: https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-024).
 * Names, addresses, the IBAN and the tax number are made up or published test values. The IBAN is the
 * standard example of the German banks' association, the BIC belongs to no account.
 */

/** The performer of every invented invoice. */
internal val INVENTED_PERFORMER = Performer(
    name = "Max Mustermann",
    stageName = "DJ Example",
    address = PostalAddress(street = "Musterstraße 12", postalCode = "20095", city = "Hamburg"),
    email = "max@example.com",
    phone = "+49 40 1234567",
    taxIdentifier = TaxIdentifier(TaxIdentifierKind.TAX_NUMBER, "12/345/67890"),
    bankAccount = BankAccount(
        holder = "Max Mustermann",
        iban = "DE89 3704 0044 0532 0130 00",
        bic = "COBADEFFXXX",
        bankName = "Beispielbank",
    ),
)

/**
 * The profile of every invented invoice: the invented performer with every default, as the setup on first start
 * stores it. It sits in this file so that it is set up after [INVENTED_PERFORMER] and before the invoices.
 */
internal val INVENTED_PROFILE = Profile.withDefaults(INVENTED_PERFORMER)

/** The client of every invented invoice. */
internal val INVENTED_CLIENT = Client(
    name = "Example Events GmbH",
    address = PostalAddress(street = "Beispielweg 5", postalCode = "50667", city = "Köln"),
)

/** A gig that starts and ends on the same evening, for a flat fee. */
internal val EVENING_GIG = Gig(
    eventName = "Example Lounge",
    venueName = "Bar Example",
    city = "Köln",
    date = LocalDate.of(2026, 8, 14),
    start = LocalTime.of(20, 0),
    end = LocalTime.of(23, 0),
)

/**
 * The gig of the example in
 * [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006): it ends after
 * midnight, on the next day.
 */
internal val PAST_MIDNIGHT_GIG = Gig(
    eventName = "Example Night",
    venueName = "Club Example",
    city = "Hamburg",
    date = LocalDate.of(2026, 9, 19),
    start = LocalTime.of(23, 0),
    end = LocalTime.of(1, 0),
)

/**
 * The gig of the example in
 * [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048): paid by the
 * hour, from 23:00 to 05:30.
 */
internal val HOURLY_GIG = Gig(
    eventName = "Example Warehouse Rave",
    venueName = "Halle Example",
    city = "Berlin",
    date = LocalDate.of(2026, 10, 10),
    start = LocalTime.of(23, 0),
    end = LocalTime.of(5, 30),
)

/**
 * The hourly gig's clock times on the night the clocks go forward in Germany, 29 March 2026 at 02:00, so that
 * 5,5 hours pass.
 */
internal val CLOCKS_FORWARD_GIG = HOURLY_GIG.copy(date = LocalDate.of(2026, 3, 28))

/**
 * The hourly gig's clock times on the night the clocks go back in Germany, 25 October 2026 at 03:00, so that
 * 7,5 hours pass.
 */
internal val CLOCKS_BACK_GIG = HOURLY_GIG.copy(date = LocalDate.of(2026, 10, 24))

/** 50,00 EUR an hour, the rate of the example in REQ-048. */
internal val HOURLY_RATE = Fee.Hourly(rateCents = 5_000)

internal val EVENING_GIG_INVOICE = inventedInvoice(
    number = "2026-001",
    invoiceDate = LocalDate.of(2026, 8, 17),
    gig = EVENING_GIG,
    fee = Fee.Flat(cents = 20_000),
)

internal val PAST_MIDNIGHT_GIG_INVOICE = inventedInvoice(
    number = "2026-002",
    invoiceDate = LocalDate.of(2026, 9, 21),
    gig = PAST_MIDNIGHT_GIG,
    fee = Fee.Flat(cents = 25_000),
)

internal val HOURLY_GIG_INVOICE = inventedInvoice(
    number = "2026-003",
    invoiceDate = LocalDate.of(2026, 10, 12),
    gig = HOURLY_GIG,
    fee = HOURLY_RATE,
)

internal val CLOCKS_FORWARD_GIG_INVOICE = inventedInvoice(
    number = "2026-004",
    invoiceDate = LocalDate.of(2026, 3, 30),
    gig = CLOCKS_FORWARD_GIG,
    fee = HOURLY_RATE,
)

/**
 * The invoice of the gig past midnight, corrected on 5 October 2026 under its own number: the client moved and the fee is
 * 230,00 EUR ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)).
 */
internal val CORRECTED_GIG_INVOICE = PAST_MIDNIGHT_GIG_INVOICE.copy(
    invoiceDate = LocalDate.of(2026, 10, 5),
    client = INVENTED_CLIENT.copy(address = PostalAddress(street = "Musterallee 8", postalCode = "50667", city = "Köln")),
    amounts = InvoiceAmounts.smallBusiness(netCents = 23_000),
    replaces = InvoiceReference(InvoiceNumber(2026, 2), LocalDate.of(2026, 9, 21)),
)

/**
 * The invoice of the gig past midnight for a performer who filled in only what the setup requires: no stage name,
 * no contact, no BIC and no bank name.
 */
internal val REQUIRED_DETAILS_ONLY_INVOICE = PAST_MIDNIGHT_GIG_INVOICE.copy(
    performer = INVENTED_PERFORMER.copy(
        stageName = "",
        email = "",
        phone = "",
        bankAccount = INVENTED_PERFORMER.bankAccount.copy(bic = "", bankName = ""),
    ),
)

/**
 * The invoice for [gig] from the invented profile, with its default item line and the [fee] the gig earns, as
 * the form will build it.
 */
private fun inventedInvoice(number: String, invoiceDate: LocalDate, gig: Gig, fee: Fee): Invoice =
    INVENTED_PROFILE.invoiceFor(number = number, invoiceDate = invoiceDate, gig = gig, client = INVENTED_CLIENT, fee = fee)
