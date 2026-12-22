package io.github.thomaswening.abendkasse.database

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import io.github.thomaswening.abendkasse.invoice.AccountHolderLabel
import io.github.thomaswening.abendkasse.invoice.TaxCase
import io.github.thomaswening.abendkasse.invoice.TaxIdentifierKind
import java.time.LocalDate
import java.time.LocalTime

/*
 * The tables of abendkasse's database, version 5
 * ([ADR-0002](https://github.com/thomaswening/abendkasse/blob/main/docs/adr/0002-native-android-app-structure-and-build.md), point 3).
 * A change to any of them needs a new database version and a migration in AbendkasseDatabase.
 */

/** A [client](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#client) the performer has invoiced. */
@Entity(tableName = "clients")
internal data class ClientRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @Embedded val address: AddressColumns,
    val email: String,
)

/**
 * A [venue](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#venue), which belongs to one
 * client ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)).
 * A client with venues cannot be deleted: what then happens to its venues is decided with
 * [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042)'s screens.
 */
@Entity(
    tableName = "venues",
    foreignKeys = [ForeignKey(entity = ClientRow::class, parentColumns = ["id"], childColumns = ["clientId"])],
    indices = [Index("clientId")],
)
internal data class VenueRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val city: String,
    val clientId: Long,
    /** The venue's own hourly rate, if the performer kept one for it ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)). */
    val hourlyRateCents: Long?,
)

/**
 * The record of every invoice number issued, one row per number
 * ([REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012)).
 * The pair of year and counter is the key, so the database itself refuses a number issued twice.
 * The next number is the highest of a year plus one
 * ([REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038)).
 */
@Entity(tableName = "issued_numbers", primaryKeys = ["year", "sequence"])
internal data class IssuedNumberRow(
    val year: Int,
    val sequence: Int,
)

/**
 * One issued invoice, with its own copy of everything it shows. A later change to the profile, a venue or a
 * client leaves it as it was
 * ([REQ-010](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-010),
 * [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)).
 * Deleting its venue keeps it and only forgets the link
 * ([REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042)).
 * The gig and the fee are kept apart from the item text, so that the invoice can be corrected
 * ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)) and pre-fill the
 * next one ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)).
 */
@Entity(
    tableName = "invoices",
    primaryKeys = ["numberYear", "numberSequence"],
    foreignKeys = [
        ForeignKey(
            entity = IssuedNumberRow::class,
            parentColumns = ["year", "sequence"],
            childColumns = ["numberYear", "numberSequence"],
        ),
        ForeignKey(
            entity = VenueRow::class,
            parentColumns = ["id"],
            childColumns = ["venueId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("venueId")],
)
internal data class InvoiceRow(
    val numberYear: Int,
    val numberSequence: Int,
    val invoiceDate: LocalDate,
    val serviceDate: LocalDate,
    val venueId: Long?,
    @Embedded(prefix = "performer_") val performer: PerformerColumns,
    @Embedded(prefix = "client_") val client: ClientColumns,
    @Embedded(prefix = "gig_") val gig: GigColumns,
    @Embedded(prefix = "fee_") val fee: FeeColumns,
    val itemDescription: String,
    @Embedded val amounts: AmountColumns,
)

/**
 * One [invoice draft](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#invoice-draft), last
 * edited at [editedAtMillis], in milliseconds since 1970
 * ([REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051),
 * [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052)).
 * Deleting its venue or its client keeps the draft with the last details of both
 * ([REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053)).
 */
@Entity(
    tableName = "drafts",
    foreignKeys = [
        ForeignKey(
            entity = VenueRow::class,
            parentColumns = ["id"],
            childColumns = ["venueId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = ClientRow::class,
            parentColumns = ["id"],
            childColumns = ["clientId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("venueId"), Index("clientId")],
)
internal data class DraftRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val editedAtMillis: Long,
    @Embedded val content: DraftContent,
)

/**
 * What the performer entered so far, as typed, so that nothing unfinished is lost
 * ([REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051)).
 * [venueId] and [clientId] name a known venue and client; the names and addresses are their last details, or what was
 * typed for new ones. [editedItemLine] is null while the item line follows the template, [pickedInvoiceDate] and
 * [typedNumber] while the performer has not changed them
 * ([REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053)).
 * [part] is where the performer left the form ([REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052)), [confirmedNotes] the notes they confirmed before generating
 * ([REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016)).
 * [clientEmail] is the client's email address or, if [isOwnRecipient], the one entered for this invoice alone, which
 * [isKeepingRecipient] keeps for the client ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)). [prefilledEventName],
 * [prefilledStart] and [prefilledEnd] are what the venue's last invoice proposed, or null, so that a value the performer
 * typed is told from one that was only pre-filled ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)).
 */
internal data class DraftContent(
    val venueId: Long?,
    val venueName: String,
    val venueCity: String,
    val clientId: Long?,
    @Embedded(prefix = "client_") val client: ClientColumns,
    val eventName: String,
    val gigDate: LocalDate,
    val isGigDatePicked: Boolean,
    val start: LocalTime?,
    val end: LocalTime?,
    @Embedded(prefix = "fee_") val fee: DraftFeeColumns,
    val editedItemLine: String?,
    val editedItemLineBasis: String?,
    val pickedInvoiceDate: LocalDate?,
    val typedNumber: String?,
    @ColumnInfo(defaultValue = "GIG") val part: FormPart,
    @ColumnInfo(defaultValue = "[]") val confirmedNotes: List<String>,
    @ColumnInfo(defaultValue = "") val clientEmail: String,
    val prefilledEventName: String?,
    val prefilledStart: LocalTime?,
    val prefilledEnd: LocalTime?,
    @ColumnInfo(defaultValue = "0") val isOwnRecipient: Boolean,
    @ColumnInfo(defaultValue = "0") val isKeepingRecipient: Boolean,
)

/**
 * The screens of the invoice form ([REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)): part 1 with the gig,
 * the screen for the city and client of a new venue, and part 2 with the invoice. The database and the export file
 * hold these names.
 */
internal enum class FormPart {
    GIG,
    NEW_VENUE,
    INVOICE,
}

/**
 * The fee of a draft: the flat fee and the hourly rate as typed, and the venue's rate that was pre-filled, or null
 * ([REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053)). [prefilledFlatCents] is the flat fee of the
 * venue's last invoice that was pre-filled, or null. [isTypedBeforeVenue] is true while the fee was typed before the
 * venue was picked, which proposed another one ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)).
 */
internal data class DraftFeeColumns(
    val kind: FeeKind,
    val flatText: String,
    val rateText: String,
    val isKeepingRate: Boolean,
    val prefilledRateCents: Long?,
    val prefilledFlatCents: Long?,
    @ColumnInfo(defaultValue = "0") val isTypedBeforeVenue: Boolean,
)

/** A postal address as columns of the table that holds it. */
internal data class AddressColumns(
    val street: String,
    val postalCode: String,
    val city: String,
)

/** The invoice's copy of the performer ([REQ-010](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-010)). */
internal data class PerformerColumns(
    val name: String,
    val stageName: String,
    @Embedded val address: AddressColumns,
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

/** The invoice's copy of the client ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)). */
internal data class ClientColumns(
    val name: String,
    @Embedded val address: AddressColumns,
)

/** The [gig data](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#gig-data) the item line was filled from. */
internal data class GigColumns(
    val eventName: String,
    val venueName: String,
    val city: String,
    val date: LocalDate,
    val start: LocalTime,
    val end: LocalTime,
)

/**
 * How the fee was charged: a flat fee or an hourly rate
 * ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)).
 * [cents] is the flat fee, or the rate for one hour.
 */
internal data class FeeColumns(
    val kind: FeeKind,
    val cents: Long,
)

/** The two ways [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) charges a gig. */
internal enum class FeeKind {
    FLAT,
    HOURLY,
}

/**
 * The tax case, net amount, VAT rate and VAT amount
 * ([REQ-030](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-030)).
 */
internal data class AmountColumns(
    val taxCase: TaxCase,
    val netCents: Long,
    val vatRatePercent: Int,
    val vatCents: Long,
)
