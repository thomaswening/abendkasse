package io.github.thomaswening.abendkasse.backup

import io.github.thomaswening.abendkasse.database.AddressColumns
import io.github.thomaswening.abendkasse.database.AmountColumns
import io.github.thomaswening.abendkasse.database.ClientColumns
import io.github.thomaswening.abendkasse.database.ClientRow
import io.github.thomaswening.abendkasse.database.CorrectionColumns
import io.github.thomaswening.abendkasse.database.DraftContent
import io.github.thomaswening.abendkasse.database.DraftFeeColumns
import io.github.thomaswening.abendkasse.database.DraftRow
import io.github.thomaswening.abendkasse.database.FeeColumns
import io.github.thomaswening.abendkasse.database.FeeKind
import io.github.thomaswening.abendkasse.database.FormPart
import io.github.thomaswening.abendkasse.database.GigColumns
import io.github.thomaswening.abendkasse.database.InvoiceRow
import io.github.thomaswening.abendkasse.database.IssuedNumberRow
import io.github.thomaswening.abendkasse.database.PerformerColumns
import io.github.thomaswening.abendkasse.database.ReplacedInvoiceColumns
import io.github.thomaswening.abendkasse.database.VenueRow
import io.github.thomaswening.abendkasse.invoice.AccountHolderLabel
import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import io.github.thomaswening.abendkasse.invoice.TaxCase
import io.github.thomaswening.abendkasse.invoice.TaxIdentifierKind
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** Marks a file as abendkasse's export, so that the import refuses any other JSON file. */
internal const val EXPORT_FORMAT = "abendkasse-export"

/**
 * The version of the export file's layout. A later layout raises it; the import then reads every older one and
 * refuses a newer one. Version 2 added the invoice drafts
 * ([REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025)),
 * version 3 the part of the form each draft was left in and its confirmed notes, version 4 the client's email address
 * and the pre-filled values of each draft, version 5 whether that address was entered for this invoice alone.
 * Version 6 no longer has that. Version 7 names the client of each invoice, no longer the client and the rate of each venue.
 * Version 8 adds the corrections ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)).
 */
internal const val EXPORT_VERSION = 8

/** The first version whose invoices name their client. In an older one, each venue does. */
private const val FIRST_VERSION_WITH_LINKED_CLIENTS = 7

/*
 * The export file: one JSON file of everything Android's backup keeps
 * ([REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025),
 * [ADR-0002](https://github.com/thomaswening/abendkasse/blob/main/docs/adr/0002-native-android-app-structure-and-build.md), point 4).
 * Its fields have their own names, apart from the database's columns, so that a person can read it and a change of
 * the tables does not change the file. Dates and times are ISO text, amounts whole cents.
 */

/**
 * What every version of the export file begins with. Read first, so that a file of a later version is recognised
 * whatever else it holds.
 */
@Serializable
internal data class ExportHeader(val format: String, val version: Int)

/**
 * The whole export file. [profile] holds the profile store's entries by their key names. A file of version 1 has no
 * [drafts].
 */
@Serializable
internal data class ExportFile(
    val format: String,
    val version: Int,
    val exportedOn: String,
    val profile: Map<String, JsonPrimitive>,
    val clients: List<ExportedClient>,
    val venues: List<ExportedVenue>,
    val issuedNumbers: List<String>,
    val invoices: List<ExportedInvoice>,
    val drafts: List<ExportedDraft> = emptyList(),
)

@Serializable
internal data class ExportedAddress(val street: String, val postalCode: String, val city: String)

@Serializable
internal data class ExportedClient(val id: Long, val name: String, val address: ExportedAddress, val email: String)

/** Only a file before version 7 has [clientId] and [hourlyRateCents], which are read and never written. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
internal data class ExportedVenue(
    val id: Long,
    val name: String,
    val city: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val clientId: Long? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val hourlyRateCents: Long? = null,
)

/**
 * An issued invoice's data, without its PDF ([REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025)).
 * A file before version 7 has no [clientId], one before version 8 neither [replaces] nor [replacedBy].
 */
@Serializable
internal data class ExportedInvoice(
    val number: String,
    val invoiceDate: String,
    val serviceDate: String,
    val venueId: Long?,
    val performer: ExportedPerformer,
    val client: ExportedInvoiceClient,
    val gig: ExportedGig,
    val fee: ExportedFee,
    val itemDescription: String,
    val amounts: ExportedAmounts,
    val clientId: Long? = null,
    val replaces: ExportedReplacedInvoice? = null,
    val replacedBy: String? = null,
)

@Serializable
internal data class ExportedReplacedInvoice(val number: String, val invoiceDate: String)

@Serializable
internal data class ExportedPerformer(
    val name: String,
    val stageName: String,
    val address: ExportedAddress,
    val email: String,
    val phone: String,
    val taxIdentifierKind: TaxIdentifierKind,
    val taxIdentifier: String,
    val accountHolder: String,
    val iban: String,
    val bic: String,
    val bankName: String,
    val accountHolderLabel: AccountHolderLabel,
)

@Serializable
internal data class ExportedInvoiceClient(val name: String, val address: ExportedAddress)

@Serializable
internal data class ExportedGig(
    val eventName: String,
    val venueName: String,
    val city: String,
    val date: String,
    val start: String,
    val end: String,
)

/** [cents] is the flat fee, or the rate for one hour ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)). */
@Serializable
internal data class ExportedFee(val kind: FeeKind, val cents: Long)

@Serializable
internal data class ExportedAmounts(val taxCase: TaxCase, val netCents: Long, val vatRatePercent: Int, val vatCents: Long)

/**
 * An invoice draft, the one edited last at the end of the list
 * ([REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025)).
 * What the performer has not entered or not changed yet is empty or null, as in [DraftContent]. A file of version 2
 * has no [part] and no [confirmedNotes], one of version 3 no [clientEmail] and nothing pre-filled but a venue's rate.
 * One before version 7 has no [prefilledClientId], one before version 8 no [correction]. Only one of version 5 has [isOwnRecipient] and [isKeepingRecipient], which are read and never written.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
internal data class ExportedDraft(
    val editedAt: String,
    val venueId: Long?,
    val venueName: String,
    val venueCity: String,
    val clientId: Long?,
    val client: ExportedInvoiceClient,
    val eventName: String,
    val gigDate: String,
    val isGigDatePicked: Boolean,
    val start: String?,
    val end: String?,
    val fee: ExportedDraftFee,
    val editedItemLine: String?,
    val editedItemLineBasis: String?,
    val pickedInvoiceDate: String?,
    val typedNumber: String?,
    val part: FormPart = FormPart.GIG,
    val confirmedNotes: List<String> = emptyList(),
    val clientEmail: String = "",
    val prefilledEventName: String? = null,
    val prefilledStart: String? = null,
    val prefilledEnd: String? = null,
    val prefilledClientId: Long? = null,
    val correction: ExportedCorrection? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val isOwnRecipient: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val isKeepingRecipient: Boolean = false,
)

/** The invoice [number] a draft corrects, and what the performer chose for it ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)). */
@Serializable
internal data class ExportedCorrection(val number: String, val keepsNumber: Boolean, val isAlreadySent: Boolean)

/**
 * The fee of a draft, its amounts as typed. Only a file before version 7 has [isKeepingRate], which is read and never
 * written ([REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053)).
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
internal data class ExportedDraftFee(
    val kind: FeeKind,
    val flatText: String,
    val rateText: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val isKeepingRate: Boolean = false,
    val prefilledRateCents: Long?,
    val prefilledFlatCents: Long? = null,
    val prefilledGigDate: String? = null,
    val prefilledEventName: String? = null,
    val prefilledVenueName: String? = null,
    val isTypedBeforeVenue: Boolean = false,
)

/** The profile entries as JSON values: texts as strings, switches as true or false. */
internal fun exportedProfile(entries: Map<String, Any>): Map<String, JsonPrimitive> = entries.mapValues { (name, value) ->
    when (value) {
        is String -> JsonPrimitive(value)
        is Boolean -> JsonPrimitive(value)
        else -> error("The profile entry $name holds neither a text nor a switch.")
    }
}

/** The JSON values back as profile entries. */
internal fun importedProfile(values: Map<String, JsonPrimitive>): Map<String, Any> = values.mapValues { (_, value) ->
    if (value.isString) value.content else value.booleanOrNull ?: value.content
}

internal fun ClientRow.exported() = ExportedClient(id, name, address.exported(), email)

internal fun ExportedClient.toRow() = ClientRow(id, name, address.toColumns(), email)

internal fun VenueRow.exported() = ExportedVenue(id, name, city)

internal fun ExportedVenue.toRow() = VenueRow(id, name, city)

internal fun IssuedNumberRow.exported(): String = InvoiceNumber(year, sequence).toString()

/** Throws [IllegalArgumentException] if [number] is not of the form `YYYY-NNN`. */
internal fun issuedNumberRowOf(number: String): IssuedNumberRow {
    val parsed = requireNotNull(InvoiceNumber.parse(number)) { "$number is not an invoice number." }
    return IssuedNumberRow(parsed.year, parsed.sequence)
}

internal fun InvoiceRow.exported() = ExportedInvoice(
    number = InvoiceNumber(numberYear, numberSequence).toString(),
    invoiceDate = invoiceDate.toString(),
    serviceDate = serviceDate.toString(),
    venueId = venueId,
    performer = with(performer) {
        ExportedPerformer(
            name, stageName, address.exported(), email, phone, taxIdentifierKind, taxIdentifier, accountHolder, iban,
            bic, bankName, accountHolderLabel,
        )
    },
    client = ExportedInvoiceClient(client.name, client.address.exported()),
    gig = with(gig) { ExportedGig(eventName, venueName, city, date.toString(), start.toString(), end.toString()) },
    fee = ExportedFee(fee.kind, fee.cents),
    itemDescription = itemDescription,
    amounts = with(amounts) { ExportedAmounts(taxCase, netCents, vatRatePercent, vatCents) },
    clientId = clientId,
    replaces = replaces?.let { replaced ->
        ExportedReplacedInvoice(InvoiceNumber(replaced.year, replaced.sequence).toString(), replaced.invoiceDate.toString())
    },
    replacedBy = replacedBy?.exported(),
)

/**
 * The invoice as a row, linked to its client in [file].
 * Throws [IllegalArgumentException] if the number is not of the form `YYYY-NNN`, or a date or time is not ISO text.
 */
internal fun ExportedInvoice.toRow(file: ExportFile): InvoiceRow {
    val numberRow = issuedNumberRowOf(number)
    return InvoiceRow(
        numberYear = numberRow.year,
        numberSequence = numberRow.sequence,
        invoiceDate = dateOf(invoiceDate),
        serviceDate = dateOf(serviceDate),
        venueId = venueId,
        clientId = if (file.version < FIRST_VERSION_WITH_LINKED_CLIENTS) clientIn(file) else clientId,
        performer = with(performer) {
            PerformerColumns(
                name, stageName, address.toColumns(), email, phone, taxIdentifierKind, taxIdentifier, accountHolder,
                iban, bic, bankName, accountHolderLabel,
            )
        },
        client = ClientColumns(client.name, client.address.toColumns()),
        gig = with(gig) { GigColumns(eventName, venueName, city, dateOf(date), timeOf(start), timeOf(end)) },
        fee = FeeColumns(fee.kind, fee.cents),
        itemDescription = itemDescription,
        amounts = with(amounts) { AmountColumns(taxCase, netCents, vatRatePercent, vatCents) },
        replaces = replaces?.let { replaced ->
            val replacedNumber = issuedNumberRowOf(replaced.number)
            ReplacedInvoiceColumns(replacedNumber.year, replacedNumber.sequence, dateOf(replaced.invoiceDate))
        },
        replacedBy = replacedBy?.let(::issuedNumberRowOf),
    )
}

/**
 * The client of this invoice in a [file] before version 7: the one with the invoice's name and address, the venue's own
 * if several have them, or else the venue's. The database's migration to version 7 links the invoices the same way.
 */
private fun ExportedInvoice.clientIn(file: ExportFile): Long? {
    val clientOfVenue = file.venues.firstOrNull { venue -> venue.id == venueId }?.clientId
    val matching = file.clients
        .filter { stored -> stored.name == client.name && stored.address == client.address }
        .map { stored -> stored.id }
    return if (clientOfVenue in matching) clientOfVenue else matching.minOrNull() ?: clientOfVenue
}

internal fun DraftRow.exported() = with(content) {
    ExportedDraft(
        editedAt = Instant.ofEpochMilli(editedAtMillis).toString(),
        venueId = venueId,
        venueName = venueName,
        venueCity = venueCity,
        clientId = clientId,
        client = ExportedInvoiceClient(client.name, client.address.exported()),
        eventName = eventName,
        gigDate = gigDate.toString(),
        isGigDatePicked = isGigDatePicked,
        start = start?.toString(),
        end = end?.toString(),
        fee = with(fee) {
            ExportedDraftFee(
                kind = kind,
                flatText = flatText,
                rateText = rateText,
                prefilledRateCents = prefilledRateCents,
                prefilledFlatCents = prefilledFlatCents,
                prefilledGigDate = prefilledGigDate?.toString(),
                prefilledEventName = prefilledEventName,
                prefilledVenueName = prefilledVenueName,
                isTypedBeforeVenue = isTypedBeforeVenue,
            )
        },
        editedItemLine = editedItemLine,
        editedItemLineBasis = editedItemLineBasis,
        pickedInvoiceDate = pickedInvoiceDate?.toString(),
        typedNumber = typedNumber,
        part = part,
        confirmedNotes = confirmedNotes,
        clientEmail = clientEmail,
        prefilledEventName = prefilledEventName,
        prefilledStart = prefilledStart?.toString(),
        prefilledEnd = prefilledEnd?.toString(),
        prefilledClientId = prefilledClientId,
        correction = correction?.let { corrected ->
            ExportedCorrection(
                number = InvoiceNumber(corrected.year, corrected.sequence).toString(),
                keepsNumber = corrected.keepsNumber,
                isAlreadySent = corrected.isAlreadySent,
            )
        },
    )
}

/**
 * The draft as a row of the version now. One with a recipient of its own goes to the address its client has in [file].
 * In one before version 7, the form filled in the client of a known venue
 * ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)).
 * Throws [IllegalArgumentException] if a date, a time or the moment of the last edit is not ISO text, or if [file] lacks the
 * invoice the draft corrects.
 */
internal fun ExportedDraft.toRow(file: ExportFile) = DraftRow(
    editedAtMillis = momentOf(editedAt).toEpochMilli(),
    content = DraftContent(
        venueId = venueId,
        venueName = venueName,
        venueCity = venueCity,
        clientId = clientId,
        client = ClientColumns(client.name, client.address.toColumns()),
        eventName = eventName,
        gigDate = dateOf(gigDate),
        isGigDatePicked = isGigDatePicked,
        start = start?.let(::timeOf),
        end = end?.let(::timeOf),
        fee = with(fee) {
            DraftFeeColumns(
                kind = kind,
                flatText = flatText,
                rateText = rateText,
                prefilledRateCents = prefilledRateCents,
                prefilledFlatCents = prefilledFlatCents,
                prefilledGigDate = prefilledGigDate?.let(::dateOf),
                prefilledEventName = prefilledEventName,
                prefilledVenueName = prefilledVenueName,
                isTypedBeforeVenue = isTypedBeforeVenue,
            )
        },
        editedItemLine = editedItemLine,
        editedItemLineBasis = editedItemLineBasis,
        pickedInvoiceDate = pickedInvoiceDate?.let(::dateOf),
        typedNumber = typedNumber,
        part = part,
        confirmedNotes = confirmedNotes,
        clientEmail = storedClientEmail(file.clients) ?: clientEmail,
        prefilledEventName = prefilledEventName,
        prefilledStart = prefilledStart?.let(::timeOf),
        prefilledEnd = prefilledEnd?.let(::timeOf),
        prefilledClientId =
            if (file.version < FIRST_VERSION_WITH_LINKED_CLIENTS) clientId.takeIf { venueId != null } else prefilledClientId,
        correction = correction?.let { corrected ->
            require(file.invoices.any { invoice -> invoice.number == corrected.number }) { "The file has no invoice ${corrected.number}." }
            val number = issuedNumberRowOf(corrected.number)
            CorrectionColumns(number.year, number.sequence, corrected.keepsNumber, corrected.isAlreadySent)
        },
    ),
)

/** The stored address of the client whose place the draft's own recipient took, or null if it had none. */
private fun ExportedDraft.storedClientEmail(clients: List<ExportedClient>): String? =
    if (isOwnRecipient) clients.firstOrNull { client -> client.id == clientId }?.email else null

private fun momentOf(text: String): Instant = try {
    Instant.parse(text)
} catch (problem: java.time.format.DateTimeParseException) {
    throw IllegalArgumentException("$text is not a moment in time.", problem)
}

private fun AddressColumns.exported() = ExportedAddress(street, postalCode, city)

private fun ExportedAddress.toColumns() = AddressColumns(street, postalCode, city)

private fun dateOf(text: String): LocalDate = try {
    LocalDate.parse(text)
} catch (problem: java.time.format.DateTimeParseException) {
    throw IllegalArgumentException("$text is not a date.", problem)
}

private fun timeOf(text: String): LocalTime = try {
    LocalTime.parse(text)
} catch (problem: java.time.format.DateTimeParseException) {
    throw IllegalArgumentException("$text is not a clock time.", problem)
}
