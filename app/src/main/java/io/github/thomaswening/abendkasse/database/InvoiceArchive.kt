package io.github.thomaswening.abendkasse.database

import io.github.thomaswening.abendkasse.invoice.BankAccount
import io.github.thomaswening.abendkasse.invoice.Client
import io.github.thomaswening.abendkasse.invoice.Fee
import io.github.thomaswening.abendkasse.invoice.Gig
import io.github.thomaswening.abendkasse.invoice.Invoice
import io.github.thomaswening.abendkasse.invoice.InvoiceAmounts
import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import io.github.thomaswening.abendkasse.invoice.IssuedNumbers
import io.github.thomaswening.abendkasse.invoice.Performer
import io.github.thomaswening.abendkasse.invoice.PostalAddress
import io.github.thomaswening.abendkasse.invoice.TaxIdentifier
import java.time.LocalDate

/**
 * An invoice as abendkasse keeps it: what it shows, and the [gig] and [fee] its item line and amount came from
 * ([REQ-030](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-030)).
 * [venueId] links the venue it was written for, or is null once that venue is deleted
 * ([REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042)).
 */
internal data class StoredInvoice(
    val invoice: Invoice,
    val gig: Gig,
    val fee: Fee,
    val venueId: Long?,
)

/**
 * The venue a new invoice is written for: one abendkasse knows, under its [id][Known.id], or a new one, stored
 * together with the invoice ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)).
 * [keptRateCents] is the hourly rate the performer chose to keep for the venue, or null
 * ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)).
 */
internal sealed interface VenueOfInvoice {
    val keptRateCents: Long?

    data class Known(val id: Long, override val keptRateCents: Long? = null) : VenueOfInvoice

    data class New(
        val name: String,
        val city: String,
        val client: ClientOfVenue,
        override val keptRateCents: Long? = null,
    ) : VenueOfInvoice
}

/** The client of a new venue: one abendkasse knows, or a new one, stored with the venue. */
internal sealed interface ClientOfVenue {
    data class Known(val id: Long) : ClientOfVenue

    /** [email] is the address invoices go to, or empty ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)). */
    data class New(val client: Client, val email: String = "") : ClientOfVenue {
        /** The client as a row of the clients table. */
        val row: ClientRow
            get() = ClientRow(name = client.name, address = client.address.toColumns(), email = email)
    }
}

/** The [email] a known client keeps from now on, or empty for none ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)). */
internal data class KeptClientEmail(val clientId: Long, val email: String)

/**
 * A new invoice, ready to be issued: what it shows, the [gig] and [fee] it came from, its [venue], the address its
 * client keeps, [keptClientEmail], or null if the client's stays as it is, and the draft it
 * was written in, [draftId], which goes when the invoice is issued
 * ([REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051)).
 */
internal data class InvoiceToIssue(
    val invoice: Invoice,
    val gig: Gig,
    val fee: Fee,
    val venue: VenueOfInvoice,
    val keptClientEmail: KeptClientEmail? = null,
    val draftId: Long? = null,
)

/** What the invoice list shows of one invoice ([REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033)). */
internal data class ListedInvoice(
    val number: InvoiceNumber,
    val invoiceDate: LocalDate,
    val venueName: String,
    val totalCents: Long,
)

/** What became of an invoice handed to [InvoiceArchive.issue]. */
internal sealed interface IssueResult {
    /** The invoice is stored and its number is used up. */
    data object Issued : IssueResult

    /** The number was issued before; nothing was stored ([REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012)). */
    data object NumberAlreadyIssued : IssueResult

    /** The number does not have the form `YYYY-NNN` ([REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012)); nothing was stored. */
    data object NotANumber : IssueResult

    /** The number's year is not the invoice date's ([REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012)); nothing was stored. */
    data object YearDiffersFromInvoiceDate : IssueResult
}

/**
 * The invoices abendkasse issued and the counter that numbers them
 * ([REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012),
 * [REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038)).
 * An invoice is issued only when it is stored, so an invoice that is abandoned or whose save is cancelled uses no
 * number ([REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019)).
 */
internal class InvoiceArchive(private val database: AbendkasseDatabase) {

    /**
     * The number to propose for an invoice dated [invoiceDate]: the highest issued in that date's year plus one,
     * or `YYYY-001` if none was. A lower number typed by hand leaves it as it is
     * ([REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038)).
     */
    suspend fun nextNumber(invoiceDate: LocalDate): InvoiceNumber {
        val highestSequence = database.invoices().highestSequence(invoiceDate.year)
            ?: return InvoiceNumber.firstOf(invoiceDate)
        return InvoiceNumber(invoiceDate.year, highestSequence).next()
    }

    /**
     * Stores [stored] and uses up its number, both or neither. Refuses a number already issued, one not of the form
     * `YYYY-NNN`, and one whose year is not the invoice date's
     * ([REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012)).
     */
    suspend fun issue(stored: StoredInvoice): IssueResult {
        val number = InvoiceNumber.parse(stored.invoice.number) ?: return IssueResult.NotANumber
        if (number.year != stored.invoice.invoiceDate.year) return IssueResult.YearDiffersFromInvoiceDate
        val isIssued = database.invoices().issueIfFree(IssuedNumberRow(number.year, number.sequence), stored.toRow(number))
        return if (isIssued) IssueResult.Issued else IssueResult.NumberAlreadyIssued
    }

    /**
     * Stores [toIssue] with its venue, its venue's client, the rate kept for the venue and the address kept for the
     * client, uses up its number and deletes its draft: all or nothing. Refuses the same numbers as the [issue] of a [StoredInvoice].
     */
    suspend fun issue(toIssue: InvoiceToIssue): IssueResult {
        val invoice = toIssue.invoice
        val number = InvoiceNumber.parse(invoice.number) ?: return IssueResult.NotANumber
        if (number.year != invoice.invoiceDate.year) return IssueResult.YearDiffersFromInvoiceDate
        val row = StoredInvoice(invoice, toIssue.gig, toIssue.fee, venueId = null).toRow(number)
        val isIssued = database.invoices().issueForVenue(
            number = IssuedNumberRow(number.year, number.sequence),
            invoice = row,
            venue = toIssue.venue,
            keptClientEmail = toIssue.keptClientEmail,
            draftId = toIssue.draftId,
        )
        return if (isIssued) IssueResult.Issued else IssueResult.NumberAlreadyIssued
    }

    /** Every invoice issued, the newest number first ([REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033)). */
    suspend fun listed(): List<ListedInvoice> = database.invoices().listed().map { row ->
        ListedInvoice(InvoiceNumber(row.numberYear, row.numberSequence), row.invoiceDate, row.venueName, row.netCents + row.vatCents)
    }

    /** Every number issued so far, for the form to propose and check one ([REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038)). */
    suspend fun issuedNumbers(): IssuedNumbers =
        IssuedNumbers(database.invoices().allNumbers().map { row -> InvoiceNumber(row.year, row.sequence) }.toSet())

    /** The invoice issued under [number], or null if there is none. */
    suspend fun invoice(number: InvoiceNumber): StoredInvoice? =
        database.invoices().invoice(number.year, number.sequence)?.toStoredInvoice()
}

private fun StoredInvoice.toRow(number: InvoiceNumber): InvoiceRow = InvoiceRow(
    numberYear = number.year,
    numberSequence = number.sequence,
    invoiceDate = invoice.invoiceDate,
    serviceDate = invoice.serviceDate,
    venueId = venueId,
    performer = invoice.performer.toColumns(),
    client = ClientColumns(invoice.client.name, invoice.client.address.toColumns()),
    gig = GigColumns(gig.eventName, gig.venueName, gig.city, gig.date, gig.start, gig.end),
    fee = fee.toColumns(),
    itemDescription = invoice.itemDescription,
    amounts = with(invoice.amounts) { AmountColumns(taxCase, netCents, vatRatePercent, vatCents) },
)

private fun InvoiceRow.toStoredInvoice(): StoredInvoice = StoredInvoice(
    invoice = Invoice(
        number = InvoiceNumber(numberYear, numberSequence).toString(),
        invoiceDate = invoiceDate,
        serviceDate = serviceDate,
        performer = performer.toPerformer(),
        client = Client(client.name, client.address.toAddress()),
        itemDescription = itemDescription,
        amounts = with(amounts) { InvoiceAmounts(taxCase, netCents, vatRatePercent, vatCents) },
    ),
    gig = with(gig) { Gig(eventName, venueName, city, date, start, end) },
    fee = fee.toFee(),
    venueId = venueId,
)

private fun Performer.toColumns(): PerformerColumns = PerformerColumns(
    name = name,
    stageName = stageName,
    address = address.toColumns(),
    email = email,
    phone = phone,
    taxIdentifierKind = taxIdentifier.kind,
    taxIdentifier = taxIdentifier.value,
    accountHolder = bankAccount.holder,
    iban = bankAccount.iban,
    bic = bankAccount.bic,
    bankName = bankAccount.bankName,
    accountHolderLabel = bankAccount.holderLabel,
)

private fun PerformerColumns.toPerformer(): Performer = Performer(
    name = name,
    stageName = stageName,
    address = address.toAddress(),
    email = email,
    phone = phone,
    taxIdentifier = TaxIdentifier(taxIdentifierKind, taxIdentifier),
    bankAccount = BankAccount(accountHolder, iban, bic, bankName, accountHolderLabel),
)

private fun PostalAddress.toColumns(): AddressColumns = AddressColumns(street, postalCode, city)

private fun AddressColumns.toAddress(): PostalAddress = PostalAddress(street, postalCode, city)

private fun Fee.toColumns(): FeeColumns = when (this) {
    is Fee.Flat -> FeeColumns(FeeKind.FLAT, cents)
    is Fee.Hourly -> FeeColumns(FeeKind.HOURLY, rateCents)
}

private fun FeeColumns.toFee(): Fee = when (kind) {
    FeeKind.FLAT -> Fee.Flat(cents)
    FeeKind.HOURLY -> Fee.Hourly(cents)
}
