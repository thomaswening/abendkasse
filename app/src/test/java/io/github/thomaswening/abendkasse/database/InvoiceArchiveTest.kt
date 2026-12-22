package io.github.thomaswening.abendkasse.database

import io.github.thomaswening.abendkasse.invoice.INVENTED_CLIENT
import io.github.thomaswening.abendkasse.invoice.INVENTED_PERFORMER
import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import io.github.thomaswening.abendkasse.invoice.PAST_MIDNIGHT_GIG
import io.github.thomaswening.abendkasse.invoice.PostalAddress
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

/** The invented performer after moving house and taking a stage name, as a later profile holds them. */
private val MOVED_PERFORMER = INVENTED_PERFORMER.copy(
    stageName = "DJ Example Moved",
    address = PostalAddress(street = "Neue Straße 1", postalCode = "10115", city = "Berlin"),
)

/**
 * Tests of [InvoiceArchive], on a database in memory: the counter, and the invoices stored with their own copies
 * ([ADR-0002](https://github.com/thomaswening/abendkasse/blob/main/docs/adr/0002-native-android-app-structure-and-build.md), point 3).
 */
@RunWith(RobolectricTestRunner::class)
class InvoiceArchiveTest {

    private val database = emptyDatabase()
    private val archive = InvoiceArchive(database)

    @After
    fun closeDatabase() = database.close()

    /** [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `the first invoice of a year is proposed number 001`() = runTest {
        // Act
        val next = archive.nextNumber(LocalDate.of(2026, 8, 17))

        // Assert
        assertEquals("2026-001", next.toString())
    }

    /** [REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038) */
    @Test
    fun `the next number is the highest issued in the year plus one`() = runTest {
        // Arrange
        archive.issue(STORED_FLAT_INVOICE.numbered("2026-001"))
        archive.issue(STORED_FLAT_INVOICE.numbered("2026-002"))

        // Act
        val next = archive.nextNumber(LocalDate.of(2026, 10, 12))

        // Assert
        assertEquals("2026-003", next.toString())
    }

    /** [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `an invoice dated in January starts the new year at 001 though the old year has numbers`() = runTest {
        // Arrange
        archive.issue(STORED_FLAT_INVOICE.numbered("2026-041"))

        // Act
        val next = archive.nextNumber(LocalDate.of(2027, 1, 2))

        // Assert
        assertEquals("2027-001", next.toString())
    }

    /** [REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038) */
    @Test
    fun `after a higher number typed by hand the counter counts on from it`() = runTest {
        // Arrange
        archive.issue(STORED_FLAT_INVOICE.numbered("2026-001"))
        archive.issue(STORED_FLAT_INVOICE.numbered("2026-005"))

        // Act
        val next = archive.nextNumber(LocalDate.of(2026, 10, 12))

        // Assert
        assertEquals("2026-006", next.toString())
    }

    /** [REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038) */
    @Test
    fun `a lower number typed by hand leaves the next proposal at the highest plus one`() = runTest {
        // Arrange
        archive.issue(STORED_FLAT_INVOICE.numbered("2026-005"))
        archive.issue(STORED_FLAT_INVOICE.numbered("2026-002"))

        // Act
        val next = archive.nextNumber(LocalDate.of(2026, 10, 12))

        // Assert
        assertEquals("2026-006", next.toString())
    }

    /** [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `after 999 the counter goes on with four digits`() = runTest {
        // Arrange
        archive.issue(STORED_FLAT_INVOICE.numbered("2026-999"))

        // Act
        val next = archive.nextNumber(LocalDate.of(2026, 12, 30))

        // Assert
        assertEquals("2026-1000", next.toString())
    }

    /** [REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019) */
    @Test
    fun `a proposed number that is never issued is proposed again`() = runTest {
        // Arrange
        archive.nextNumber(LocalDate.of(2026, 10, 12))

        // Act
        val next = archive.nextNumber(LocalDate.of(2026, 10, 12))

        // Assert
        assertEquals("2026-001", next.toString())
    }

    /** [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `a number issued before is refused`() = runTest {
        // Arrange
        archive.issue(STORED_FLAT_INVOICE)

        // Act
        val result = archive.issue(STORED_HOURLY_INVOICE.numbered(STORED_FLAT_INVOICE.invoice.number))

        // Assert
        assertEquals(IssueResult.NumberAlreadyIssued, result)
    }

    /** [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `a refused second invoice under a number leaves the first one stored`() = runTest {
        // Arrange
        archive.issue(STORED_FLAT_INVOICE)
        val secondUnderSameNumber = STORED_HOURLY_INVOICE.numbered(STORED_FLAT_INVOICE.invoice.number)
        archive.issue(secondUnderSameNumber)

        // Act
        val stored = archive.invoice(InvoiceNumber.parse(STORED_FLAT_INVOICE.invoice.number)!!)

        // Assert
        assertEquals(STORED_FLAT_INVOICE, stored)
    }

    /** [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `a number whose year is not the invoice date's is refused`() = runTest {
        // Arrange
        val datedIn2026 = STORED_HOURLY_INVOICE.copy(invoice = STORED_HOURLY_INVOICE.invoice.copy(number = "2025-007"))

        // Act
        val result = archive.issue(datedIn2026)

        // Assert
        assertEquals(IssueResult.YearDiffersFromInvoiceDate, result)
    }

    /** [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `a number not of the form YYYY-NNN is refused`() = runTest {
        // Arrange
        val badlyNumbered = STORED_HOURLY_INVOICE.copy(invoice = STORED_HOURLY_INVOICE.invoice.copy(number = "2026-03"))

        // Act
        val result = archive.issue(badlyNumbered)

        // Assert
        assertEquals(IssueResult.NotANumber, result)
    }

    /** [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `a refused invoice uses up no number`() = runTest {
        // Arrange
        val wrongYear = STORED_HOURLY_INVOICE.copy(invoice = STORED_HOURLY_INVOICE.invoice.copy(number = "2026-001", invoiceDate = LocalDate.of(2027, 1, 2)))
        archive.issue(wrongYear)

        // Act
        val next = archive.nextNumber(LocalDate.of(2026, 10, 12))

        // Assert
        assertEquals("2026-001", next.toString())
    }

    /** [REQ-030](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-030), [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `an issued invoice is read back with its tax case, amounts, gig and hourly rate`() = runTest {
        // Arrange
        archive.issue(STORED_HOURLY_INVOICE)

        // Act
        val stored = archive.invoice(InvoiceNumber(2026, 3))

        // Assert
        assertEquals(STORED_HOURLY_INVOICE, stored)
    }

    /** [REQ-030](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-030) */
    @Test
    fun `an invoice for a flat fee is read back with its flat fee`() = runTest {
        // Arrange
        archive.issue(STORED_FLAT_INVOICE)

        // Act
        val stored = archive.invoice(InvoiceNumber(2026, 2))

        // Assert
        assertEquals(STORED_FLAT_INVOICE, stored)
    }

    /** [REQ-030](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-030) */
    @Test
    fun `a number never issued has no invoice`() = runTest {
        // Act
        val stored = archive.invoice(InvoiceNumber(2026, 1))

        // Assert
        assertNull(stored)
    }

    /** [REQ-010](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-010) */
    @Test
    fun `an invoice keeps the performer it was issued with after the profile changes`() = runTest {
        // Arrange
        archive.issue(STORED_FLAT_INVOICE)
        val afterProfileChange = STORED_HOURLY_INVOICE.copy(invoice = STORED_HOURLY_INVOICE.invoice.copy(performer = MOVED_PERFORMER))
        archive.issue(afterProfileChange)

        // Act
        val stored = archive.invoice(InvoiceNumber(2026, 2))

        // Assert
        assertEquals(INVENTED_PERFORMER, stored?.invoice?.performer)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `an invoice keeps its client's address after the client is edited`() = runTest {
        // Arrange
        val clientId = database.clients().insert(INVENTED_CLIENT_ROW)
        val venueId = database.venues().insert(VenueRow(name = "Club Example", city = "Hamburg", clientId = clientId, hourlyRateCents = null))
        archive.issue(STORED_FLAT_INVOICE.forVenue(venueId))
        database.clients().update(INVENTED_CLIENT_ROW.copy(id = clientId, address = AddressColumns("Umzugsweg 9", "50668", "Köln")))

        // Act
        val stored = archive.invoice(InvoiceNumber(2026, 2))

        // Assert
        assertEquals(STORED_FLAT_INVOICE.invoice.client, stored?.invoice?.client)
    }

    /** [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042) */
    @Test
    fun `deleting a venue keeps its invoices`() = runTest {
        // Arrange
        val clientId = database.clients().insert(INVENTED_CLIENT_ROW)
        val venue = VenueRow(name = "Club Example", city = "Hamburg", clientId = clientId, hourlyRateCents = null)
        val venueId = database.venues().insert(venue)
        archive.issue(STORED_FLAT_INVOICE.forVenue(venueId))
        database.venues().delete(venue.copy(id = venueId))

        // Act
        val stored = archive.invoice(InvoiceNumber(2026, 2))

        // Assert
        assertEquals(STORED_FLAT_INVOICE, stored)
    }
    /** [REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038) */
    @Test
    fun `the issued numbers handed to the form propose the same next number as the counter`() = runTest {
        // Arrange
        archive.issue(STORED_FLAT_INVOICE.numbered("2026-001"))
        archive.issue(STORED_FLAT_INVOICE.numbered("2026-007"))

        // Act
        val issued = archive.issuedNumbers()

        // Assert
        assertEquals(InvoiceNumber(2026, 8), issued.next(LocalDate.of(2026, 9, 20)))
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `issuing an invoice for a new venue stores the venue and its new client`() = runTest {
        // Arrange
        val toIssue = TO_ISSUE.copy(venue = VenueOfInvoice.New("Keller Example", "Bremen", ClientOfVenue.New(INVENTED_CLIENT)))

        // Act
        archive.issue(toIssue)

        // Assert
        val venue = database.venues().all().single()
        assertEquals(listOf("Keller Example", "Bremen"), listOf(venue.name, venue.city))
        assertEquals(INVENTED_CLIENT.name, database.clients().client(venue.clientId)?.name)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `issuing an invoice for a new client stores the client's email address`() = runTest {
        // Arrange
        val client = ClientOfVenue.New(INVENTED_CLIENT, email = "buchhaltung@example.com")
        val toIssue = TO_ISSUE.copy(venue = VenueOfInvoice.New("Keller Example", "Bremen", client))

        // Act
        archive.issue(toIssue)

        // Assert
        assertEquals("buchhaltung@example.com", database.clients().all().single().email)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `the invoice for a new venue is linked to it`() = runTest {
        // Arrange
        val toIssue = TO_ISSUE.copy(venue = VenueOfInvoice.New("Keller Example", "Bremen", ClientOfVenue.New(INVENTED_CLIENT)))

        // Act
        archive.issue(toIssue)

        // Assert
        val venueId = database.venues().all().single().id
        assertEquals(venueId, archive.invoice(InvoiceNumber(2026, 2))?.venueId)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a rate kept for a known venue is stored with the venue`() = runTest {
        // Arrange
        val venueId = storedVenue()
        val toIssue = TO_ISSUE.copy(venue = VenueOfInvoice.Known(venueId, keptRateCents = 6_000))

        // Act
        archive.issue(toIssue)

        // Assert
        assertEquals(6_000L, database.venues().venue(venueId)?.hourlyRateCents)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a known venue keeps its rate when none is kept with the invoice`() = runTest {
        // Arrange
        val venueId = storedVenue(hourlyRateCents = 5_000)

        // Act
        archive.issue(TO_ISSUE.copy(venue = VenueOfInvoice.Known(venueId)))

        // Assert
        assertEquals(5_000L, database.venues().venue(venueId)?.hourlyRateCents)
    }

    /** [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `an invoice refused for its number stores no new venue`() = runTest {
        // Arrange
        archive.issue(STORED_FLAT_INVOICE)
        val toIssue = TO_ISSUE.copy(venue = VenueOfInvoice.New("Keller Example", "Bremen", ClientOfVenue.New(INVENTED_CLIENT)))

        // Act
        val result = archive.issue(toIssue)

        // Assert
        assertEquals(IssueResult.NumberAlreadyIssued, result)
        assertEquals(emptyList<VenueRow>(), database.venues().all())
    }

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033) */
    @Test
    fun `the list shows the newest number first`() = runTest {
        // Arrange
        archive.issue(STORED_FLAT_INVOICE.numbered("2025-009"))
        archive.issue(STORED_FLAT_INVOICE.numbered("2026-002"))
        archive.issue(STORED_FLAT_INVOICE.numbered("2026-001"))

        // Act
        val numbers = archive.listed().map { listed -> listed.number.toString() }

        // Assert
        assertEquals(listOf("2026-002", "2026-001", "2025-009"), numbers)
    }

    /** [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033) */
    @Test
    fun `a listed invoice shows its date, venue and what the client pays`() = runTest {
        // Arrange
        archive.issue(STORED_FLAT_INVOICE)

        // Act
        val listed = archive.listed().single()

        // Assert
        val expected = ListedInvoice(InvoiceNumber(2026, 2), LocalDate.of(2026, 9, 21), PAST_MIDNIGHT_GIG.venueName, 25_000)
        assertEquals(expected, listed)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `an address kept for a known client is stored with the invoice`() = runTest {
        // Arrange
        val venueId = storedVenue()
        val clientId = database.clients().all().single().id
        val toIssue = TO_ISSUE.copy(venue = VenueOfInvoice.Known(venueId), keptClientEmail = KeptClientEmail(clientId, "kasse@example.org"))

        // Act
        archive.issue(toIssue)

        // Assert
        assertEquals("kasse@example.org", database.clients().client(clientId)?.email)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `an emptied address kept for a known client removes the client's`() = runTest {
        // Arrange
        val venueId = storedVenue()
        val clientId = database.clients().all().single().id
        val toIssue = TO_ISSUE.copy(venue = VenueOfInvoice.Known(venueId), keptClientEmail = KeptClientEmail(clientId, ""))

        // Act
        archive.issue(toIssue)

        // Assert
        assertEquals("", database.clients().client(clientId)?.email)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `a known client keeps its address when none is kept with the invoice`() = runTest {
        // Arrange
        val venueId = storedVenue()

        // Act
        archive.issue(TO_ISSUE.copy(venue = VenueOfInvoice.Known(venueId)))

        // Assert
        assertEquals(INVENTED_CLIENT_ROW.email, database.clients().all().single().email)
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023), [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `an invoice refused for its number leaves the client's address`() = runTest {
        // Arrange
        val venueId = storedVenue()
        val clientId = database.clients().all().single().id
        archive.issue(STORED_FLAT_INVOICE)
        val toIssue = TO_ISSUE.copy(venue = VenueOfInvoice.Known(venueId), keptClientEmail = KeptClientEmail(clientId, "kasse@example.org"))

        // Act
        archive.issue(toIssue)

        // Assert
        assertEquals(INVENTED_CLIENT_ROW.email, database.clients().client(clientId)?.email)
    }

    private suspend fun storedVenue(hourlyRateCents: Long? = null): Long {
        val clientId = database.clients().insert(INVENTED_CLIENT_ROW)
        return database.venues().insert(VenueRow(name = "Club Example", city = "Hamburg", clientId = clientId, hourlyRateCents = hourlyRateCents))
    }
}

/** [STORED_FLAT_INVOICE] as the form hands it over, for a venue each test sets. */
private val TO_ISSUE = InvoiceToIssue(
    invoice = STORED_FLAT_INVOICE.invoice,
    gig = STORED_FLAT_INVOICE.gig,
    fee = STORED_FLAT_INVOICE.fee,
    venue = VenueOfInvoice.Known(id = 0),
)
