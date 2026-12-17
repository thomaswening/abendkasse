package io.github.thomaswening.abendkasse.invoice

import java.time.LocalDate

/**
 * An invoice of invented data, for the unit tests and the emulator test alike
 * ([REQ-024](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-024)).
 * Names, addresses, the IBAN and the tax number are made up or published test values. The IBAN is the
 * standard example of the German banks' association, the BIC belongs to no account.
 */
internal val INVENTED_INVOICE = Invoice(
    number = "2026-001",
    invoiceDate = LocalDate.of(2026, 9, 21),
    serviceDate = LocalDate.of(2026, 9, 19),
    performer = Performer(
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
    ),
    client = Client(
        name = "Example Events GmbH",
        address = PostalAddress(street = "Beispielweg 5", postalCode = "50667", city = "Köln"),
    ),
    itemDescription = "DJ-Tätigkeit am 19.09.2026, von 23:00 Uhr bis 20.09.2026 um 01:00 Uhr, " +
        "„Example Night“, Club Example, Hamburg",
    amounts = InvoiceAmounts.smallBusiness(netCents = 25_000),
)
