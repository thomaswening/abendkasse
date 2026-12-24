package io.github.thomaswening.abendkasse.database

import io.github.thomaswening.abendkasse.invoice.Fee
import io.github.thomaswening.abendkasse.invoice.INVENTED_CLIENT
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.LocalTime

/**
 * Tests of the venues, clients and past invoices the invoice form reads, on a database in memory
 * ([REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014),
 * [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)).
 */
@RunWith(RobolectricTestRunner::class)
class KnownVenuesTest {

    private val database = emptyDatabase()
    private val knownVenues = KnownVenues(database)
    private val archive = InvoiceArchive(database)

    @After
    fun closeDatabase() = database.close()

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `the venue of the most recent invoice comes first`() = runTest {
        // Arrange
        val olderVenueId = storeVenue("Bar Example")
        val newerVenueId = storeVenue("Club Example")
        archive.issue(STORED_FLAT_INVOICE.numbered("2026-001").forVenue(newerVenueId))
        archive.issue(STORED_FLAT_INVOICE.numbered("2026-002").forVenue(olderVenueId))

        // Act
        val venues = knownVenues.mostRecentFirst()

        // Assert
        assertEquals(listOf("Bar Example", "Club Example"), venues.map { venue -> venue.name })
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `an invoice of a later year counts as more recent than a higher number of an earlier year`() = runTest {
        // Arrange
        val venueOf2025 = storeVenue("Bar Example")
        val venueOf2026 = storeVenue("Club Example")
        archive.issue(STORED_FLAT_INVOICE.numbered("2025-090").forVenue(venueOf2025))
        archive.issue(STORED_FLAT_INVOICE.numbered("2026-001").forVenue(venueOf2026))

        // Act
        val venues = knownVenues.mostRecentFirst()

        // Assert
        assertEquals(listOf("Club Example", "Bar Example"), venues.map { venue -> venue.name })
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `a venue without an invoice comes after the invoiced ones`() = runTest {
        // Arrange
        val invoicedVenueId = storeVenue("Bar Example")
        storeVenue("Halle Example")
        archive.issue(STORED_FLAT_INVOICE.numbered("2026-001").forVenue(invoicedVenueId))

        // Act
        val venues = knownVenues.mostRecentFirst()

        // Assert
        assertEquals(listOf("Bar Example", "Halle Example"), venues.map { venue -> venue.name })
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `the clients are listed by name`() = runTest {
        // Arrange
        database.clients().insert(INVENTED_CLIENT_ROW.copy(name = "Zentrale Beispiel KG"))
        database.clients().insert(INVENTED_CLIENT_ROW.copy(name = "beispiel Bar GmbH"))

        // Act
        val clients = knownVenues.clients()

        // Assert
        assertEquals(listOf("beispiel Bar GmbH", "Zentrale Beispiel KG"), clients.map { known -> known.client.name })
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `a client comes with its name, address and email address`() = runTest {
        // Arrange
        val clientId = database.clients().insert(INVENTED_CLIENT_ROW)

        // Act
        val client = knownVenues.clients().single()

        // Assert
        assertEquals(KnownClient(clientId, INVENTED_CLIENT, email = "buchhaltung@example.com"), client)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a past invoice comes with its venue, client, gig and flat fee`() = runTest {
        // Arrange
        val venueId = storeVenue("Club Example")
        val clientId = database.clients().insert(INVENTED_CLIENT_ROW)
        archive.issue(STORED_FLAT_INVOICE.forVenue(venueId).toClient(clientId))

        // Act
        val past = knownVenues.pastInvoices().single()

        // Assert
        val expected = PastInvoice(
            venueId = venueId,
            clientId = clientId,
            venueName = "Club Example",
            eventName = "Example Night",
            gigDate = LocalDate.of(2026, 9, 19),
            start = LocalTime.of(23, 0),
            end = LocalTime.of(1, 0),
            fee = Fee.Flat(cents = 25_000),
        )
        assertEquals(expected, past)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015), [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a past invoice charged by the hour comes with its rate`() = runTest {
        // Arrange
        archive.issue(STORED_HOURLY_INVOICE)

        // Act
        val past = knownVenues.pastInvoices().single()

        // Assert
        assertEquals(STORED_HOURLY_INVOICE.fee, past.fee)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `the past invoice with the highest number comes first, whichever was issued last`() = runTest {
        // Arrange
        archive.issue(STORED_FLAT_INVOICE.numbered("2026-003"))
        archive.issue(STORED_FLAT_INVOICE.copy(fee = Fee.Flat(cents = 40_000)).numbered("2026-007"))
        archive.issue(STORED_FLAT_INVOICE.copy(fee = Fee.Flat(cents = 10_000)).numbered("2025-090"))

        // Act
        val fees = knownVenues.pastInvoices().map { past -> past.fee }

        // Assert
        assertEquals(listOf(Fee.Flat(40_000), Fee.Flat(25_000), Fee.Flat(10_000)), fees)
    }

    /** [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `a draft is no past invoice`() = runTest {
        // Arrange
        Drafts(database).keep(null, draftOf("Winter Night").copy(venueId = storeVenue("Club Example")))

        // Act
        val past = knownVenues.pastInvoices()

        // Assert
        assertEquals(emptyList<PastInvoice>(), past)
    }

    private suspend fun storeVenue(name: String): Long = database.venues().insert(VenueRow(name = name, city = "Hamburg"))
}
