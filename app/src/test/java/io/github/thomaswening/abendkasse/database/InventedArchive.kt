package io.github.thomaswening.abendkasse.database

import androidx.room.Room
import io.github.thomaswening.abendkasse.invoice.Fee
import io.github.thomaswening.abendkasse.invoice.HOURLY_GIG
import io.github.thomaswening.abendkasse.invoice.HOURLY_GIG_INVOICE
import io.github.thomaswening.abendkasse.invoice.HOURLY_RATE
import io.github.thomaswening.abendkasse.invoice.INVENTED_CLIENT
import io.github.thomaswening.abendkasse.invoice.PAST_MIDNIGHT_GIG
import io.github.thomaswening.abendkasse.invoice.PAST_MIDNIGHT_GIG_INVOICE
import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import org.robolectric.RuntimeEnvironment
import java.time.LocalDate

/*
 * Invented invoices, venues and clients as abendkasse stores them, for the database tests
 * (REQ-024: https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-024).
 */

/** The hourly gig's invoice, `2026-003`, dated 12 October 2026, with the rate it was charged at. */
internal val STORED_HOURLY_INVOICE = StoredInvoice(HOURLY_GIG_INVOICE, HOURLY_GIG, HOURLY_RATE, venueId = null)

/** The invoice of the gig past midnight, `2026-002`, dated 21 September 2026, for a flat fee. */
internal val STORED_FLAT_INVOICE =
    StoredInvoice(PAST_MIDNIGHT_GIG_INVOICE, PAST_MIDNIGHT_GIG, Fee.Flat(cents = 25_000), venueId = null)

/** The invented client as a row of the clients table, not yet stored. */
internal val INVENTED_CLIENT_ROW = ClientRow(
    name = INVENTED_CLIENT.name,
    address = AddressColumns(INVENTED_CLIENT.address.street, INVENTED_CLIENT.address.postalCode, INVENTED_CLIENT.address.city),
    email = "buchhaltung@example.com",
)

/** An empty database in memory, gone when the test ends. */
internal fun emptyDatabase(): AbendkasseDatabase =
    Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AbendkasseDatabase::class.java).build()

/**
 * [this] invoice under [number], dated the first of March of the number's year, so that the number's year is the
 * invoice date's year.
 */
internal fun StoredInvoice.numbered(number: String): StoredInvoice {
    val year = requireNotNull(InvoiceNumber.parse(number)) { "$number is not of the form YYYY-NNN." }.year
    return copy(invoice = invoice.copy(number = number, invoiceDate = LocalDate.of(year, 3, 1)))
}

/** [this] invoice written for the venue with [venueId]. */
internal fun StoredInvoice.forVenue(venueId: Long): StoredInvoice = copy(venueId = venueId)
