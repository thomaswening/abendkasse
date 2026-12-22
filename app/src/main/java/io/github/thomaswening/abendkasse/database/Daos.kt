package io.github.thomaswening.abendkasse.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalTime

/** Reads and writes the clients ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)). */
@Dao
internal interface ClientDao {
    /** Stores a new client and returns its id. */
    @Insert
    suspend fun insert(client: ClientRow): Long

    @Update
    suspend fun update(client: ClientRow)

    @Query("SELECT * FROM clients WHERE id = :id")
    suspend fun client(id: Long): ClientRow?

    @Query("SELECT * FROM clients ORDER BY id")
    suspend fun all(): List<ClientRow>

    /** Every client, in the order of their names, ignoring case. */
    @Query("SELECT * FROM clients ORDER BY name COLLATE NOCASE, id")
    suspend fun byName(): List<ClientRow>

    /** Stores [clients] under their own ids, as an import brings them. */
    @Insert
    suspend fun insertAll(clients: List<ClientRow>)

    @Query("DELETE FROM clients")
    suspend fun deleteAll()
}

/** Reads and writes the venues ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)). */
@Dao
internal interface VenueDao {
    /** Stores a new venue and returns its id. */
    @Insert
    suspend fun insert(venue: VenueRow): Long

    @Update
    suspend fun update(venue: VenueRow)

    @Delete
    suspend fun delete(venue: VenueRow)

    @Query("SELECT * FROM venues WHERE id = :id")
    suspend fun venue(id: Long): VenueRow?

    @Query("SELECT * FROM venues ORDER BY id")
    suspend fun all(): List<VenueRow>

    /**
     * Every venue, the one of the most recently numbered invoice first
     * ([REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)).
     * Venues without an invoice follow, the newest first.
     */
    @Query(
        "SELECT * FROM venues ORDER BY " +
            "(SELECT COUNT(*) FROM invoices WHERE venueId = venues.id) = 0, " +
            "(SELECT numberYear FROM invoices WHERE venueId = venues.id " +
            "ORDER BY numberYear DESC, numberSequence DESC LIMIT 1) DESC, " +
            "(SELECT numberSequence FROM invoices WHERE venueId = venues.id " +
            "ORDER BY numberYear DESC, numberSequence DESC LIMIT 1) DESC, " +
            "id DESC",
    )
    suspend fun mostRecentFirst(): List<VenueRow>

    /** Stores [venues] under their own ids, as an import brings them. */
    @Insert
    suspend fun insertAll(venues: List<VenueRow>)

    @Query("DELETE FROM venues")
    suspend fun deleteAll()
}

/**
 * Reads and writes the issued numbers and the invoices
 * ([REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012),
 * [REQ-030](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-030)).
 */
@Dao
internal interface InvoiceDao {
    /** The highest counter issued in [year], or null if none was. */
    @Query("SELECT MAX(sequence) FROM issued_numbers WHERE year = :year")
    suspend fun highestSequence(year: Int): Int?

    @Query("SELECT EXISTS(SELECT 1 FROM issued_numbers WHERE year = :year AND sequence = :sequence)")
    suspend fun isIssued(year: Int, sequence: Int): Boolean

    /** Throws [android.database.sqlite.SQLiteConstraintException] if the number was issued before. */
    @Insert
    suspend fun insertNumber(number: IssuedNumberRow)

    @Insert
    suspend fun insertInvoice(invoice: InvoiceRow)

    /**
     * Uses up [number] and stores [invoice] under it, both or neither. Returns false, and stores nothing, if the
     * number was issued before ([REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012)).
     */
    @Transaction
    suspend fun issueIfFree(number: IssuedNumberRow, invoice: InvoiceRow): Boolean {
        if (isIssued(number.year, number.sequence)) return false
        insertNumber(number)
        insertInvoice(invoice)
        return true
    }

    @Insert
    suspend fun insertClient(client: ClientRow): Long

    @Insert
    suspend fun insertVenue(venue: VenueRow): Long

    @Query("DELETE FROM drafts WHERE id = :id")
    suspend fun deleteDraft(id: Long)

    /** Keeps [rateCents] as the hourly rate of the venue with [venueId] ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)). */
    @Query("UPDATE venues SET hourlyRateCents = :rateCents WHERE id = :venueId")
    suspend fun keepRate(venueId: Long, rateCents: Long)

    /** Keeps [email] as the address of the client with [clientId] ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)). */
    @Query("UPDATE clients SET email = :email WHERE id = :clientId")
    suspend fun keepClientEmail(clientId: Long, email: String)

    /**
     * Stores the new venue and client of [venue], or keeps the rate of a known one, and [keptClientEmail], then uses up [number] and stores
     * [invoice] for that venue and deletes the draft [draftId] it was written in, if any
     * ([REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051)): all or nothing. Returns false, and stores nothing, if the number was issued before
     * ([REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012)).
     */
    @Transaction
    suspend fun issueForVenue(
        number: IssuedNumberRow,
        invoice: InvoiceRow,
        venue: VenueOfInvoice,
        keptClientEmail: KeptClientEmail?,
        draftId: Long?,
    ): Boolean {
        if (isIssued(number.year, number.sequence)) return false
        val venueId = when (venue) {
            is VenueOfInvoice.Known -> venue.id
            is VenueOfInvoice.New -> {
                val clientId = when (val client = venue.client) {
                    is ClientOfVenue.Known -> client.id
                    is ClientOfVenue.New -> insertClient(client.row)
                }
                insertVenue(VenueRow(name = venue.name, city = venue.city, clientId = clientId, hourlyRateCents = venue.keptRateCents))
            }
        }
        if (venue is VenueOfInvoice.Known && venue.keptRateCents != null) keepRate(venueId, venue.keptRateCents)
        if (keptClientEmail != null) keepClientEmail(keptClientEmail.clientId, keptClientEmail.email)
        insertNumber(number)
        insertInvoice(invoice.copy(venueId = venueId))
        if (draftId != null) deleteDraft(draftId)
        return true
    }

    /** What the list shows of each invoice, the newest number first ([REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033)). */
    @Query(
        "SELECT numberYear, numberSequence, invoiceDate, gig_venueName AS venueName, netCents, vatCents FROM invoices " +
            "ORDER BY numberYear DESC, numberSequence DESC",
    )
    suspend fun listed(): List<ListedInvoiceRow>

    /** What each invoice of a known venue proposes for the venue's next one, in the order of the numbers ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)). */
    @Query(
        "SELECT venueId, gig_eventName AS eventName, gig_start AS gigStart, gig_end AS gigEnd, fee_kind AS feeKind, " +
            "fee_cents AS feeCents FROM invoices WHERE venueId IS NOT NULL ORDER BY numberYear, numberSequence",
    )
    suspend fun proposalsByNumber(): List<InvoiceProposalRow>

    @Query("SELECT * FROM invoices WHERE numberYear = :year AND numberSequence = :sequence")
    suspend fun invoice(year: Int, sequence: Int): InvoiceRow?

    @Query("SELECT * FROM issued_numbers ORDER BY year, sequence")
    suspend fun allNumbers(): List<IssuedNumberRow>

    @Query("SELECT * FROM invoices ORDER BY numberYear, numberSequence")
    suspend fun allInvoices(): List<InvoiceRow>

    @Insert
    suspend fun insertNumbers(numbers: List<IssuedNumberRow>)

    @Insert
    suspend fun insertInvoices(invoices: List<InvoiceRow>)

    @Query("DELETE FROM invoices")
    suspend fun deleteInvoices()

    @Query("DELETE FROM issued_numbers")
    suspend fun deleteNumbers()
}

/**
 * Reads and writes the invoice drafts
 * ([REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051),
 * [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052)).
 */
@Dao
internal interface DraftDao {
    /** Stores a new draft, or one brought back under its former id, and returns its id. */
    @Insert
    suspend fun insert(draft: DraftRow): Long

    @Update
    suspend fun update(draft: DraftRow)

    @Query("SELECT * FROM drafts WHERE id = :id")
    suspend fun draft(id: Long): DraftRow?

    @Query("DELETE FROM drafts WHERE id = :id")
    suspend fun delete(id: Long)

    /** Deletes the draft [id] and returns it as it was, or null if there is none. */
    @Transaction
    suspend fun take(id: Long): DraftRow? {
        val draft = draft(id)
        delete(id)
        return draft
    }

    /** What the start screen shows of each draft, the one edited last first, with a known venue's present name. */
    @Query(
        "SELECT drafts.id AS id, COALESCE(venues.name, drafts.venueName) AS venueName, eventName, gigDate FROM drafts " +
            "LEFT JOIN venues ON venues.id = drafts.venueId ORDER BY editedAtMillis DESC, drafts.id DESC",
    )
    fun listed(): Flow<List<ListedDraft>>

    /** Every draft, the one edited last at the end, so that an import in this order keeps the order of the list. */
    @Query("SELECT * FROM drafts ORDER BY editedAtMillis, id")
    suspend fun all(): List<DraftRow>

    @Insert
    suspend fun insertAll(drafts: List<DraftRow>)

    @Query("DELETE FROM drafts")
    suspend fun deleteAll()
}

/** Whether anything at all is stored ([REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041)). */
@Dao
internal interface StoredDataDao {
    /** True if any client, venue, invoice, draft or issued number is stored. */
    @Query(
        "SELECT EXISTS(SELECT 1 FROM clients) OR EXISTS(SELECT 1 FROM venues) " +
            "OR EXISTS(SELECT 1 FROM issued_numbers) OR EXISTS(SELECT 1 FROM invoices) OR EXISTS(SELECT 1 FROM drafts)",
    )
    suspend fun holdsAny(): Boolean
}

/** What one invoice proposes for the next one of its venue, as [InvoiceDao.proposalsByNumber] reads it. */
internal data class InvoiceProposalRow(
    val venueId: Long,
    val eventName: String,
    val gigStart: LocalTime,
    val gigEnd: LocalTime,
    val feeKind: FeeKind,
    val feeCents: Long,
)

/** One line of the invoice list, as [InvoiceDao.listed] reads it. */
internal data class ListedInvoiceRow(
    val numberYear: Int,
    val numberSequence: Int,
    val invoiceDate: LocalDate,
    val venueName: String,
    val netCents: Long,
    val vatCents: Long,
)
