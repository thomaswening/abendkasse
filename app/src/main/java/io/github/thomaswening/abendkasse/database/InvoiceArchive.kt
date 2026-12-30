package io.github.thomaswening.abendkasse.database

import io.github.thomaswening.abendkasse.invoice.BankAccount
import io.github.thomaswening.abendkasse.invoice.Client
import io.github.thomaswening.abendkasse.invoice.Fee
import io.github.thomaswening.abendkasse.invoice.Gig
import io.github.thomaswening.abendkasse.invoice.Invoice
import io.github.thomaswening.abendkasse.invoice.InvoiceAmounts
import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import io.github.thomaswening.abendkasse.invoice.InvoiceReference
import io.github.thomaswening.abendkasse.invoice.IssuedNumbers
import io.github.thomaswening.abendkasse.invoice.Performer
import io.github.thomaswening.abendkasse.invoice.PostalAddress
import io.github.thomaswening.abendkasse.invoice.TaxIdentifier
import java.time.LocalDate

/**
 * An invoice as abendkasse keeps it: what it shows, and the [gig] and [fee] its item line and amount came from
 * ([REQ-030](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-030)).
 * [venueId] and [clientId] link the venue it was written for and the client it went to, each null once that one is deleted
 * ([REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042)).
 */
internal data class StoredInvoice(
    val invoice: Invoice,
    val gig: Gig,
    val fee: Fee,
    val venueId: Long?,
    val clientId: Long?,
)

/**
 * The venue a new invoice is written for: one abendkasse knows, under its [id][Known.id], or a new one, stored
 * together with the invoice ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)).
 */
internal sealed interface VenueOfInvoice {
    data class Known(val id: Long) : VenueOfInvoice

    data class New(val name: String, val city: String) : VenueOfInvoice
}

/** The client a new invoice goes to: one abendkasse knows, or a new one, stored together with the invoice. */
internal sealed interface ClientOfInvoice {
    data class Known(val id: Long) : ClientOfInvoice

    /** [email] is the address invoices go to, or empty ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)). */
    data class New(val client: Client, val email: String = "") : ClientOfInvoice {
        /** The client as a row of the clients table. */
        val row: ClientRow
            get() = ClientRow(name = client.name, address = client.address.toColumns(), email = email)
    }
}

/**
 * A new invoice, ready to be issued: what it shows, the [gig] and [fee] it came from, its [venue], its [client] and the draft it
 * was written in, [draftId], which goes when the invoice is issued
 * ([REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051)).
 * [corrected] is the number of the invoice this one corrects, its own if it keeps the number, or null for a new invoice
 * ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)).
 */
internal data class InvoiceToIssue(
    val invoice: Invoice,
    val gig: Gig,
    val fee: Fee,
    val venue: VenueOfInvoice,
    val client: ClientOfInvoice,
    val draftId: Long? = null,
    val corrected: InvoiceNumber? = null,
) {
    /** Whether this invoice takes the place of the stored one with its number, instead of using up a new number. */
    val keepsNumber: Boolean
        get() = corrected != null && corrected.toString() == invoice.number
}

/**
 * What the invoice list shows of one invoice ([REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033)).
 * [replacedBy] is the number that replaced it, or null ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)).
 */
internal data class ListedInvoice(
    val number: InvoiceNumber,
    val invoiceDate: LocalDate,
    val venueName: String,
    val totalCents: Long,
    val replacedBy: InvoiceNumber? = null,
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

    /** The invoice to correct is not stored any more; nothing was stored. */
    data object NothingToCorrect : IssueResult

    /** The invoice to correct was replaced by a newer one, which is the one to correct ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)); nothing was stored. */
    data object AlreadyReplaced : IssueResult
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
     * Stores [toIssue] with its venue and its client, uses up its number and deletes its draft: all or nothing. Refuses the same numbers as the [issue] of a [StoredInvoice].
     * A correction that keeps its number takes the place of the stored invoice, whatever the year of its date is; one under a
     * new number leaves the stored invoice as it is, marked as replaced. An invoice already replaced is not corrected again
     * ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)). Decided by Thomas, 26 December 2026.
     */
    suspend fun issue(toIssue: InvoiceToIssue): IssueResult {
        val invoice = toIssue.invoice
        val number = InvoiceNumber.parse(invoice.number) ?: return IssueResult.NotANumber
        if (toIssue.corrected != null && replacementOf(toIssue.corrected) != null) return IssueResult.AlreadyReplaced
        val row = StoredInvoice(invoice, toIssue.gig, toIssue.fee, venueId = null, clientId = null).toRow(number)
        if (toIssue.keepsNumber) {
            val isReplaced = database.invoices().replaceForVenue(row, toIssue.venue, toIssue.client, toIssue.draftId)
            return if (isReplaced) IssueResult.Issued else IssueResult.NothingToCorrect
        }
        if (number.year != invoice.invoiceDate.year) return IssueResult.YearDiffersFromInvoiceDate
        val isIssued = database.invoices().issueForVenue(
            number = IssuedNumberRow(number.year, number.sequence),
            invoice = row,
            venue = toIssue.venue,
            client = toIssue.client,
            draftId = toIssue.draftId,
            corrected = toIssue.corrected?.toRow(),
        )
        return if (isIssued) IssueResult.Issued else IssueResult.NumberAlreadyIssued
    }

    /** Every invoice issued, the newest number first ([REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033)). */
    suspend fun listed(): List<ListedInvoice> = database.invoices().listed().map { row ->
        ListedInvoice(
            number = InvoiceNumber(row.numberYear, row.numberSequence),
            invoiceDate = row.invoiceDate,
            venueName = row.venueName,
            totalCents = row.netCents + row.vatCents,
            replacedBy = row.replacedBy?.toNumber(),
        )
    }

    /** Every number issued so far, for the form to propose and check one ([REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038)). */
    suspend fun issuedNumbers(): IssuedNumbers =
        IssuedNumbers(database.invoices().allNumbers().map { row -> InvoiceNumber(row.year, row.sequence) }.toSet())

    /** The invoice issued under [number], or null if there is none. */
    suspend fun invoice(number: InvoiceNumber): StoredInvoice? =
        database.invoices().invoice(number.year, number.sequence)?.toStoredInvoice()

    /** The invoice that replaced the one issued under [number], or null if none did ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)). */
    suspend fun replacementOf(number: InvoiceNumber): InvoiceReference? {
        val replacedBy = database.invoices().invoice(number.year, number.sequence)?.replacedBy ?: return null
        val replacement = database.invoices().invoice(replacedBy.year, replacedBy.sequence) ?: return null
        return InvoiceReference(replacedBy.toNumber(), replacement.invoiceDate)
    }

    /**
     * The number of the invoice that counts in the end if the one issued under [number] was replaced, however many
     * corrections later, or [number] itself ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)).
     */
    suspend fun newestOf(number: InvoiceNumber): InvoiceNumber {
        val passed = mutableSetOf(number)
        var newest = number
        // A file changed by hand could name two invoices as each other's replacement.
        while (true) newest = replacementOf(newest)?.number?.takeIf(passed::add) ?: return newest
    }
}

internal fun InvoiceNumber.toRow(): IssuedNumberRow = IssuedNumberRow(year, sequence)

internal fun IssuedNumberRow.toNumber(): InvoiceNumber = InvoiceNumber(year, sequence)

private fun StoredInvoice.toRow(number: InvoiceNumber): InvoiceRow = InvoiceRow(
    numberYear = number.year,
    numberSequence = number.sequence,
    invoiceDate = invoice.invoiceDate,
    serviceDate = invoice.serviceDate,
    venueId = venueId,
    clientId = clientId,
    performer = invoice.performer.toColumns(),
    client = ClientColumns(invoice.client.name, invoice.client.address.toColumns()),
    gig = GigColumns(gig.eventName, gig.venueName, gig.city, gig.date, gig.start, gig.end),
    fee = fee.toColumns(),
    itemDescription = invoice.itemDescription,
    amounts = with(invoice.amounts) { AmountColumns(taxCase, netCents, vatRatePercent, vatCents) },
    replaces = invoice.replaces?.let { replaced -> ReplacedInvoiceColumns(replaced.number.year, replaced.number.sequence, replaced.invoiceDate) },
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
        replaces = replaces?.let { replaced -> InvoiceReference(InvoiceNumber(replaced.year, replaced.sequence), replaced.invoiceDate) },
    ),
    gig = with(gig) { Gig(eventName, venueName, city, date, start, end) },
    fee = fee.toFee(),
    venueId = venueId,
    clientId = clientId,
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

private fun FeeColumns.toFee(): Fee = kind.feeOf(cents)

/** The fee of this kind over [cents]: the flat fee, or the rate for one hour. */
internal fun FeeKind.feeOf(cents: Long): Fee = when (this) {
    FeeKind.FLAT -> Fee.Flat(cents)
    FeeKind.HOURLY -> Fee.Hourly(cents)
}
