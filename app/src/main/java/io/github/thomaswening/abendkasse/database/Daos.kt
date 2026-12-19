package io.github.thomaswening.abendkasse.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update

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

/** Whether anything at all is stored ([REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041)). */
@Dao
internal interface StoredDataDao {
    /** True if any client, venue, invoice or issued number is stored. */
    @Query(
        "SELECT EXISTS(SELECT 1 FROM clients) OR EXISTS(SELECT 1 FROM venues) " +
            "OR EXISTS(SELECT 1 FROM issued_numbers) OR EXISTS(SELECT 1 FROM invoices)",
    )
    suspend fun holdsAny(): Boolean
}
