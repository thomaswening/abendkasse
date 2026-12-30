package io.github.thomaswening.abendkasse.invoice

import java.time.LocalDate

/**
 * Everything one invoice shows: the mandatory details of
 * [REQ-005](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-005).
 * The service is one item line ([itemDescription]), whose amount is [InvoiceAmounts.netCents].
 * Several items per invoice are out of scope for the first release
 * ([REQ-004](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-004)).
 * The item text is data, never built into the code
 * ([REQ-003](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-003)).
 * [replaces] is the invoice a corrected one says it replaces, or null for any other
 * ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)).
 */
internal data class Invoice(
    val number: String,
    val invoiceDate: LocalDate,
    val serviceDate: LocalDate,
    val performer: Performer,
    val client: Client,
    val itemDescription: String,
    val amounts: InvoiceAmounts,
    val replaces: InvoiceReference? = null,
)

/** Another invoice, named by its [number] and its [invoiceDate], which tell it apart ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)). */
internal data class InvoiceReference(val number: InvoiceNumber, val invoiceDate: LocalDate)

/** A German postal address, as printed in an address block. */
internal data class PostalAddress(
    val street: String,
    val postalCode: String,
    val city: String,
)

/** Who played the gig and issues the invoice, as the profile will hold it. */
internal data class Performer(
    val name: String,
    val stageName: String,
    val address: PostalAddress,
    val email: String,
    val phone: String,
    val taxIdentifier: TaxIdentifier,
    val bankAccount: BankAccount,
)

/** Who receives and pays the invoice. */
internal data class Client(
    val name: String,
    val address: PostalAddress,
)

/** The account the client pays into, printed in the footer. */
internal data class BankAccount(
    val holder: String,
    val iban: String,
    val bic: String,
    val bankName: String,
    val holderLabel: AccountHolderLabel = AccountHolderLabel.NEUTRAL,
)

/**
 * The form of the word the invoice puts before the account holder, chosen by the performer
 * ([REQ-018](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-018)).
 */
internal enum class AccountHolderLabel {
    /** Kontoinhaber*in. */
    NEUTRAL,

    /** Kontoinhaberin. */
    FEMININE,

    /** Kontoinhaber. */
    MASCULINE,
}

/**
 * The number that identifies the performer to the tax office, mandatory detail (i) of
 * [REQ-005](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-005).
 */
internal data class TaxIdentifier(
    val kind: TaxIdentifierKind,
    val value: String,
)

/**
 * The three kinds of number that
 * [REQ-005](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-005) (i) accepts.
 * The personal tax ID (Steuer-ID) is deliberately not one of them.
 */
internal enum class TaxIdentifierKind {
    /** Steuernummer. */
    TAX_NUMBER,

    /** USt-IdNr. */
    VAT_ID,

    /** Kleinunternehmer-Identifikationsnummer. */
    SMALL_BUSINESS_ID,
}
