package io.github.thomaswening.abendkasse.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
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

    /** What [byName] returns, again after every change. */
    @Query("SELECT * FROM clients ORDER BY name COLLATE NOCASE, id")
    fun listed(): Flow<List<ClientRow>>

    @Delete
    suspend fun delete(client: ClientRow)

    @Query("SELECT numberYear AS year, numberSequence AS sequence FROM invoices WHERE clientId = :id")
    suspend fun invoicesOf(id: Long): List<IssuedNumberRow>

    @Query("SELECT id FROM drafts WHERE clientId = :id")
    suspend fun draftsOf(id: Long): List<Long>

    /** Gives every draft of the client [id] its present details, which are the last ones once it is deleted. */
    @Query(
        "UPDATE drafts SET client_name = :name, client_street = :street, client_postalCode = :postalCode, " +
            "client_city = :city, clientEmail = :email WHERE clientId = :id",
    )
    suspend fun copyIntoDrafts(id: Long, name: String, street: String, postalCode: String, city: String, email: String)

    /** Links the invoice to the client [id] again, unless it has another one by now. */
    @Query("UPDATE invoices SET clientId = :id WHERE numberYear = :year AND numberSequence = :sequence AND clientId IS NULL")
    suspend fun linkInvoice(id: Long, year: Int, sequence: Int)

    /** Links the draft to the client [id] again, unless the performer has named another one since. */
    @Query("UPDATE drafts SET clientId = :id WHERE drafts.id = :draftId AND clientId IS NULL AND client_name = :name")
    suspend fun linkDraft(id: Long, draftId: Long, name: String)

    /**
     * Deletes the client [id] and returns what [restore] needs to bring it back, or null if there is none. Its invoices
     * stay ([REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042)), its drafts keep its last details ([REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053)).
     */
    @Transaction
    suspend fun take(id: Long): DeletedClient? {
        val client = client(id) ?: return null
        val deleted = DeletedClient(client, invoicesOf(id), draftsOf(id))
        with(client) { copyIntoDrafts(id, name, address.street, address.postalCode, address.city, email) }
        delete(client)
        return deleted
    }

    /** Brings [deleted] back under its former id, linked to its invoices and drafts. */
    @Transaction
    suspend fun restore(deleted: DeletedClient) {
        val client = deleted.client
        insert(client)
        deleted.invoices.forEach { number -> linkInvoice(client.id, number.year, number.sequence) }
        deleted.draftIds.forEach { draftId -> linkDraft(client.id, draftId, client.name) }
    }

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

    /** Every venue in the order of their names, ignoring case, again after every change. */
    @Query("SELECT * FROM venues ORDER BY name COLLATE NOCASE, city COLLATE NOCASE, id")
    fun listed(): Flow<List<VenueRow>>

    @Query("SELECT numberYear AS year, numberSequence AS sequence FROM invoices WHERE venueId = :id")
    suspend fun invoicesOf(id: Long): List<IssuedNumberRow>

    @Query("SELECT id FROM drafts WHERE venueId = :id")
    suspend fun draftsOf(id: Long): List<Long>

    /** Gives every draft of the venue [id] its present details, which are the last ones once it is deleted. */
    @Query("UPDATE drafts SET venueName = :name, venueCity = :city WHERE venueId = :id")
    suspend fun copyIntoDrafts(id: Long, name: String, city: String)

    /** Links the invoice to the venue [id] again, unless it has another one by now. */
    @Query("UPDATE invoices SET venueId = :id WHERE numberYear = :year AND numberSequence = :sequence AND venueId IS NULL")
    suspend fun linkInvoice(id: Long, year: Int, sequence: Int)

    /** Links the draft to the venue [id] again, unless the performer has named another one since. */
    @Query(
        "UPDATE drafts SET venueId = :id " +
            "WHERE drafts.id = :draftId AND venueId IS NULL AND venueName = :name AND venueCity = :city",
    )
    suspend fun linkDraft(id: Long, draftId: Long, name: String, city: String)

    /**
     * Deletes the venue [id] and returns what [restore] needs to bring it back, or null if there is none. Its invoices
     * stay ([REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042)), its drafts keep its last details ([REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053)).
     */
    @Transaction
    suspend fun take(id: Long): DeletedVenue? {
        val venue = venue(id) ?: return null
        val deleted = DeletedVenue(venue, invoicesOf(id), draftsOf(id))
        copyIntoDrafts(id, venue.name, venue.city)
        delete(venue)
        return deleted
    }

    /** Brings [deleted] back under its former id, linked to its invoices and drafts. */
    @Transaction
    suspend fun restore(deleted: DeletedVenue) {
        val venue = deleted.venue
        insert(venue)
        deleted.invoices.forEach { number -> linkInvoice(venue.id, number.year, number.sequence) }
        deleted.draftIds.forEach { draftId -> linkDraft(venue.id, draftId, venue.name, venue.city) }
    }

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

    @Update
    suspend fun updateInvoice(invoice: InvoiceRow)

    /** Notes on the invoice [year]-[sequence] that the invoice [byYear]-[bySequence] replaced it. */
    @Query(
        "UPDATE invoices SET replacedBy_year = :byYear, replacedBy_sequence = :bySequence " +
            "WHERE numberYear = :year AND numberSequence = :sequence",
    )
    suspend fun markReplaced(year: Int, sequence: Int, byYear: Int, bySequence: Int)

    /**
     * Uses up [number] and stores [invoice] for [venue] and [client], each stored first if it is new, and deletes the
     * draft [draftId] it was written in, if any
     * ([REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051)): all or nothing. Returns false, and stores nothing, if the number was issued before
     * ([REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012)).
     * [corrected] is the older invoice this one replaces, if any: it stays and is marked as replaced
     * ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)).
     */
    @Transaction
    suspend fun issueForVenue(
        number: IssuedNumberRow,
        invoice: InvoiceRow,
        venue: VenueOfInvoice,
        client: ClientOfInvoice,
        draftId: Long?,
        corrected: IssuedNumberRow? = null,
    ): Boolean {
        if (isIssued(number.year, number.sequence)) return false
        insertNumber(number)
        insertInvoice(invoice.copy(venueId = storedId(venue), clientId = storedId(client)))
        if (corrected != null) markReplaced(corrected.year, corrected.sequence, number.year, number.sequence)
        if (draftId != null) deleteDraft(draftId)
        return true
    }

    /**
     * Puts [invoice] in the place of the one stored under its number, for [venue] and [client], each stored first if it is
     * new, and deletes the draft [draftId] it was corrected in: all or nothing. Returns false, and changes nothing, if no
     * invoice has the number ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)).
     */
    @Transaction
    suspend fun replaceForVenue(invoice: InvoiceRow, venue: VenueOfInvoice, client: ClientOfInvoice, draftId: Long?): Boolean {
        val stored = invoice(invoice.numberYear, invoice.numberSequence) ?: return false
        updateInvoice(invoice.copy(venueId = storedId(venue), clientId = storedId(client), replacedBy = stored.replacedBy))
        if (draftId != null) deleteDraft(draftId)
        return true
    }

    /** The id of [venue], which is stored first if it is new. */
    suspend fun storedId(venue: VenueOfInvoice): Long = when (venue) {
        is VenueOfInvoice.Known -> venue.id
        is VenueOfInvoice.New -> insertVenue(VenueRow(name = venue.name, city = venue.city))
    }

    /** The id of [client], which is stored first if it is new. */
    suspend fun storedId(client: ClientOfInvoice): Long = when (client) {
        is ClientOfInvoice.Known -> client.id
        is ClientOfInvoice.New -> insertClient(client.row)
    }

    /** What the list shows of each invoice, the newest number first ([REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033)). */
    @Query(
        "SELECT numberYear, numberSequence, invoiceDate, gig_venueName AS venueName, netCents, vatCents, " +
            "replacedBy_year, replacedBy_sequence FROM invoices " +
            "ORDER BY numberYear DESC, numberSequence DESC",
    )
    suspend fun listed(): List<ListedInvoiceRow>

    /** What the invoice form can suggest from each invoice, the highest number first ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)). */
    @Query(
        "SELECT venueId, clientId, gig_venueName AS venueName, gig_eventName AS eventName, gig_date AS gigDate, " +
            "gig_start AS gigStart, gig_end AS gigEnd, fee_kind AS feeKind, fee_cents AS feeCents FROM invoices " +
            "ORDER BY numberYear DESC, numberSequence DESC",
    )
    suspend fun pastInvoices(): List<PastInvoiceRow>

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

    /** The draft that corrects the invoice [year]-[sequence], or null if there is none ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)). */
    @Query(
        "SELECT * FROM drafts WHERE correction_year = :year AND correction_sequence = :sequence " +
            "ORDER BY editedAtMillis DESC, id DESC LIMIT 1",
    )
    suspend fun correctionOf(year: Int, sequence: Int): DraftRow?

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
        "SELECT drafts.id AS id, COALESCE(venues.name, drafts.venueName) AS venueName, eventName, gigDate, " +
            "correction_year AS corrected_year, correction_sequence AS corrected_sequence FROM drafts " +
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

/** What the form can suggest from one invoice, as [InvoiceDao.pastInvoices] reads it. */
internal data class PastInvoiceRow(
    val venueId: Long?,
    val clientId: Long?,
    val venueName: String,
    val eventName: String,
    val gigDate: LocalDate,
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
    @Embedded(prefix = "replacedBy_") val replacedBy: IssuedNumberRow?,
)
