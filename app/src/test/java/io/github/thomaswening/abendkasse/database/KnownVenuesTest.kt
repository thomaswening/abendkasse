package io.github.thomaswening.abendkasse.database

import io.github.thomaswening.abendkasse.invoice.INVENTED_CLIENT
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Tests of the venues and clients the invoice form offers, on a database in memory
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
        val clientId = database.clients().insert(INVENTED_CLIENT_ROW)
        val olderVenueId = storeVenue("Bar Example", clientId)
        val newerVenueId = storeVenue("Club Example", clientId)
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
        val clientId = database.clients().insert(INVENTED_CLIENT_ROW)
        val venueOf2025 = storeVenue("Bar Example", clientId)
        val venueOf2026 = storeVenue("Club Example", clientId)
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
        val clientId = database.clients().insert(INVENTED_CLIENT_ROW)
        val invoicedVenueId = storeVenue("Bar Example", clientId)
        storeVenue("Halle Example", clientId)
        archive.issue(STORED_FLAT_INVOICE.numbered("2026-001").forVenue(invoicedVenueId))

        // Act
        val venues = knownVenues.mostRecentFirst()

        // Assert
        assertEquals(listOf("Bar Example", "Halle Example"), venues.map { venue -> venue.name })
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `a known venue comes with its client's name and address`() = runTest {
        // Arrange
        val clientId = database.clients().insert(INVENTED_CLIENT_ROW)
        storeVenue("Club Example", clientId)

        // Act
        val venue = knownVenues.mostRecentFirst().single()

        // Assert
        assertEquals(KnownClient(clientId, INVENTED_CLIENT), venue.client)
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

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a known venue comes with the hourly rate it keeps`() = runTest {
        // Arrange
        val clientId = database.clients().insert(INVENTED_CLIENT_ROW)
        database.venues().insert(VenueRow(name = "Halle Example", city = "Hamburg", clientId = clientId, hourlyRateCents = 5_000))

        // Act
        val venue = knownVenues.mostRecentFirst().single()

        // Assert
        assertEquals(5_000L, venue.hourlyRateCents)
    }

    private suspend fun storeVenue(name: String, clientId: Long): Long =
        database.venues().insert(VenueRow(name = name, city = "Hamburg", clientId = clientId, hourlyRateCents = null))
}
