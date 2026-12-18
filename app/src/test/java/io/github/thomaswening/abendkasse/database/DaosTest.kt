package io.github.thomaswening.abendkasse.database

import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Tests of the clients and venues tables, on a database in memory ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)). */
@RunWith(RobolectricTestRunner::class)
class DaosTest {

    private val database = emptyDatabase()

    @After
    fun closeDatabase() = database.close()

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `a stored client is read back with its address and email`() = runTest {
        // Arrange
        val clientId = database.clients().insert(INVENTED_CLIENT_ROW)

        // Act
        val client = database.clients().client(clientId)

        // Assert
        assertEquals(INVENTED_CLIENT_ROW.copy(id = clientId), client)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a stored venue is read back with its city, client and hourly rate`() = runTest {
        // Arrange
        val clientId = database.clients().insert(INVENTED_CLIENT_ROW)
        val venue = VenueRow(name = "Halle Example", city = "Berlin", clientId = clientId, hourlyRateCents = 5_000)
        val venueId = database.venues().insert(venue)

        // Act
        val stored = database.venues().venue(venueId)

        // Assert
        assertEquals(venue.copy(id = venueId), stored)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `an edited venue is read back as edited`() = runTest {
        // Arrange
        val clientId = database.clients().insert(INVENTED_CLIENT_ROW)
        val venueId = database.venues().insert(VenueRow(name = "Clbu Example", city = "Hamburg", clientId = clientId, hourlyRateCents = null))
        val corrected = VenueRow(id = venueId, name = "Club Example", city = "Hamburg", clientId = clientId, hourlyRateCents = null)
        database.venues().update(corrected)

        // Act
        val stored = database.venues().venue(venueId)

        // Assert
        assertEquals(corrected, stored)
    }

    /** [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042) */
    @Test
    fun `a deleted venue is gone`() = runTest {
        // Arrange
        val clientId = database.clients().insert(INVENTED_CLIENT_ROW)
        val venue = VenueRow(name = "Club Example", city = "Hamburg", clientId = clientId, hourlyRateCents = null)
        val venueId = database.venues().insert(venue)
        database.venues().delete(venue.copy(id = venueId))

        // Act
        val stored = database.venues().venue(venueId)

        // Assert
        assertNull(stored)
    }
}
