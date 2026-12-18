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
}
