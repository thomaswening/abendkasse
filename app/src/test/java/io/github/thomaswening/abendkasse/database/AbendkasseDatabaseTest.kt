package io.github.thomaswening.abendkasse.database

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import io.github.thomaswening.abendkasse.invoice.AccountHolderLabel
import io.github.thomaswening.abendkasse.invoice.BankAccount
import io.github.thomaswening.abendkasse.invoice.Client
import io.github.thomaswening.abendkasse.invoice.Fee
import io.github.thomaswening.abendkasse.invoice.Gig
import io.github.thomaswening.abendkasse.invoice.Invoice
import io.github.thomaswening.abendkasse.invoice.InvoiceAmounts
import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import io.github.thomaswening.abendkasse.invoice.Performer
import io.github.thomaswening.abendkasse.invoice.PostalAddress
import io.github.thomaswening.abendkasse.invoice.TaxIdentifier
import io.github.thomaswening.abendkasse.invoice.TaxIdentifierKind
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

private const val TEST_DATABASE_FILE = "older-version.db"

/*
 * A database of version 1 with one invented client, venue and invoice, written as version 1 wrote it
 * (REQ-024: https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-024).
 * These rows never change with the code: they are what a phone holds after installing a build of version 1.
 */
private val VERSION_1_ROWS = listOf(
    """INSERT INTO clients (id, name, email, street, postalCode, city)
       VALUES (1, 'Example Events GmbH', 'buchhaltung@example.com', 'Beispielweg 5', '50667', 'Köln')""",
    """INSERT INTO venues (id, name, city, clientId, hourlyRateCents) VALUES (1, 'Halle Example', 'Berlin', 1, 5000)""",
    """INSERT INTO issued_numbers (year, sequence) VALUES (2026, 3)""",
    """INSERT INTO invoices (numberYear, numberSequence, invoiceDate, serviceDate, venueId, itemDescription,
         performer_name, performer_stageName, performer_email, performer_phone, performer_taxIdentifierKind,
         performer_taxIdentifier, performer_accountHolder, performer_iban, performer_bic, performer_bankName,
         performer_accountHolderLabel, performer_street, performer_postalCode, performer_city,
         client_name, client_street, client_postalCode, client_city,
         gig_eventName, gig_venueName, gig_city, gig_date, gig_start, gig_end, fee_kind, fee_cents,
         taxCase, netCents, vatRatePercent, vatCents)
       VALUES (2026, 3, '2026-10-12', '2026-10-10', 1, 'DJ-Set Example Warehouse Rave, Halle Example, Berlin',
         'Max Mustermann', 'DJ Example', 'max@example.com', '+49 40 1234567', 'TAX_NUMBER',
         '12/345/67890', 'Max Mustermann', 'DE89 3704 0044 0532 0130 00', 'COBADEFFXXX', 'Beispielbank',
         'NEUTRAL', 'Musterstraße 12', '20095', 'Hamburg',
         'Example Events GmbH', 'Beispielweg 5', '50667', 'Köln',
         'Example Warehouse Rave', 'Halle Example', 'Berlin', '2026-10-10', '23:00', '05:30', 'HOURLY', 5000,
         'SMALL_BUSINESS', 32500, 0, 0)""",
)

/** A draft as version 2 wrote it, whose form had one screen, added to [VERSION_1_ROWS]. It never changes either. */
private val VERSION_2_ROWS = VERSION_1_ROWS +
    """INSERT INTO drafts (id, editedAtMillis, venueId, venueName, venueCity, clientId, eventName, gigDate, isGigDatePicked,
         start, `end`, editedItemLine, editedItemLineBasis, pickedInvoiceDate, typedNumber, client_name, client_street,
         client_postalCode, client_city, fee_kind, fee_flatText, fee_rateText, fee_isKeepingRate, fee_prefilledRateCents)
       VALUES (1, 1797638400000, NULL, '', '', NULL, 'Winter Night', '2026-12-19', 1,
         '22:00', NULL, NULL, NULL, NULL, NULL, '', '', '', '', 'HOURLY', '', '50,00', 0, 5000)"""

/** A draft as version 3 wrote it, without an email address or pre-filled values, added to [VERSION_1_ROWS]. It never changes either. */
private val VERSION_3_ROWS = VERSION_1_ROWS +
    """INSERT INTO drafts (id, editedAtMillis, venueId, venueName, venueCity, clientId, eventName, gigDate, isGigDatePicked,
         start, `end`, editedItemLine, editedItemLineBasis, pickedInvoiceDate, typedNumber, client_name, client_street,
         client_postalCode, client_city, fee_kind, fee_flatText, fee_rateText, fee_isKeepingRate, fee_prefilledRateCents,
         part, confirmedNotes)
       VALUES (1, 1797638400000, NULL, '', '', NULL, 'Winter Night', '2026-12-19', 1,
         '22:00', NULL, NULL, NULL, NULL, NULL, '', '', '', '', 'HOURLY', '', '50,00', 0, 5000,
         'INVOICE', '["LONG_GIG: PT23H"]')"""

/** A draft for the venue as version 4 wrote it, whose email goes to the client's own address, added to [VERSION_1_ROWS]. It never changes either. */
private val VERSION_4_ROWS = VERSION_1_ROWS +
    """INSERT INTO drafts (id, editedAtMillis, venueId, venueName, venueCity, clientId, eventName, gigDate, isGigDatePicked,
         start, `end`, editedItemLine, editedItemLineBasis, pickedInvoiceDate, typedNumber, client_name, client_street,
         client_postalCode, client_city, fee_kind, fee_flatText, fee_rateText, fee_isKeepingRate, fee_prefilledRateCents,
         fee_prefilledFlatCents, fee_isTypedBeforeVenue, part, confirmedNotes, clientEmail, prefilledEventName,
         prefilledStart, prefilledEnd)
       VALUES (1, 1797638400000, 1, 'Halle Example', 'Berlin', 1, 'Winter Night', '2026-12-19', 1,
         '22:00', NULL, NULL, NULL, NULL, NULL, 'Example Events GmbH', 'Beispielweg 5', '50667', 'Köln',
         'HOURLY', '', '50,00', 0, 5000, NULL, 0, 'INVOICE', '[]', 'buchhaltung@example.com', 'Winter Night',
         '22:00', NULL)"""

/**
 * Two drafts as version 5 wrote them, added to [VERSION_1_ROWS]: one whose own recipient is ticked to be kept for the
 * client, and one for a new venue with an address typed for its new client. They never change either.
 */
private val VERSION_5_ROWS = VERSION_1_ROWS +
    """INSERT INTO drafts (id, editedAtMillis, venueId, venueName, venueCity, clientId, eventName, gigDate, isGigDatePicked,
         start, `end`, editedItemLine, editedItemLineBasis, pickedInvoiceDate, typedNumber, client_name, client_street,
         client_postalCode, client_city, fee_kind, fee_flatText, fee_rateText, fee_isKeepingRate, fee_prefilledRateCents,
         fee_prefilledFlatCents, fee_isTypedBeforeVenue, part, confirmedNotes, clientEmail, prefilledEventName,
         prefilledStart, prefilledEnd, isOwnRecipient, isKeepingRecipient)
       VALUES (1, 1797638400000, 1, 'Halle Example', 'Berlin', 1, 'Winter Night', '2026-12-19', 1,
         '22:00', NULL, NULL, NULL, NULL, NULL, 'Example Events GmbH', 'Beispielweg 5', '50667', 'Köln',
         'HOURLY', '', '50,00', 0, 5000, NULL, 0, 'INVOICE', '[]', 'kasse@example.org', 'Winter Night',
         '22:00', NULL, 1, 1)""" +
    """INSERT INTO drafts (id, editedAtMillis, venueId, venueName, venueCity, clientId, eventName, gigDate, isGigDatePicked,
         start, `end`, editedItemLine, editedItemLineBasis, pickedInvoiceDate, typedNumber, client_name, client_street,
         client_postalCode, client_city, fee_kind, fee_flatText, fee_rateText, fee_isKeepingRate, fee_prefilledRateCents,
         fee_prefilledFlatCents, fee_isTypedBeforeVenue, part, confirmedNotes, clientEmail, prefilledEventName,
         prefilledStart, prefilledEnd, isOwnRecipient, isKeepingRecipient)
       VALUES (2, 1797638400000, NULL, 'Keller Example', 'Bremen', NULL, 'Winter Night', '2026-12-19', 1,
         '22:00', NULL, NULL, NULL, NULL, NULL, 'Keller Kultur e. V.', 'Musterweg 1', '28195', 'Bremen',
         'HOURLY', '', '50,00', 0, 5000, NULL, 0, 'GIG', '[]', 'keller@example.org', NULL, NULL, NULL, 0, 0)"""

/**
 * A draft for the venue as version 6 wrote it, with a rate ticked to be kept, added to [VERSION_1_ROWS]. It never changes
 * either.
 */
private val VERSION_6_ROWS = VERSION_1_ROWS +
    """INSERT INTO drafts (id, editedAtMillis, venueId, venueName, venueCity, clientId, eventName, gigDate, isGigDatePicked,
         start, `end`, editedItemLine, editedItemLineBasis, pickedInvoiceDate, typedNumber, client_name, client_street,
         client_postalCode, client_city, fee_kind, fee_flatText, fee_rateText, fee_isKeepingRate, fee_prefilledRateCents,
         fee_prefilledFlatCents, fee_isTypedBeforeVenue, part, confirmedNotes, clientEmail, prefilledEventName,
         prefilledStart, prefilledEnd)
       VALUES (1, 1797638400000, 1, 'Halle Example', 'Berlin', 1, 'Winter Night', '2026-12-19', 1,
         '22:00', NULL, NULL, NULL, NULL, NULL, 'Example Events GmbH', 'Beispielweg 5', '50667', 'Köln',
         'HOURLY', '', '60', 1, 5000, NULL, 0, 'INVOICE', '["LONG_GIG: PT23H"]', 'buchhaltung@example.com',
         'Winter Night', '22:00', NULL)"""

/**
 * The rows of version 7: the invoice of [VERSION_1_ROWS], linked to its client, and a draft. The invoice's columns are those
 * of version 1 and `clientId`.
 */
private val VERSION_7_ROWS = listOf(
    VERSION_1_ROWS.first(),
    "INSERT INTO venues (id, name, city) VALUES (1, 'Halle Example', 'Berlin')",
) + VERSION_1_ROWS.drop(2) + listOf(
    "UPDATE invoices SET clientId = 1",
    """INSERT INTO drafts (id, editedAtMillis, venueId, venueName, venueCity, clientId, eventName, gigDate, isGigDatePicked,
         start, client_name, client_street, client_postalCode, client_city, fee_kind, fee_flatText, fee_rateText,
         fee_isTypedBeforeVenue, part, confirmedNotes, clientEmail)
       VALUES (1, 1797638400000, 1, 'Halle Example', 'Berlin', 1, 'Winter Night', '2026-12-19', 1,
         '22:00', 'Example Events GmbH', 'Beispielweg 5', '50667', 'Köln', 'HOURLY', '', '60', 0, 'GIG', '[]', '')""",
)

/** A second client in version 6, with the name and address of the first, added to [VERSION_1_ROWS]. */
private const val TWIN_OF_CLIENT = """INSERT INTO clients (id, name, email, street, postalCode, city)
    VALUES (2, 'Example Events GmbH', '', 'Beispielweg 5', '50667', 'Köln')"""

/** The invoice of [VERSION_1_ROWS], as the current version must read it. */
private val VERSION_1_INVOICE = StoredInvoice(
    invoice = Invoice(
        number = "2026-003",
        invoiceDate = LocalDate.of(2026, 10, 12),
        serviceDate = LocalDate.of(2026, 10, 10),
        performer = Performer(
            name = "Max Mustermann",
            stageName = "DJ Example",
            address = PostalAddress(street = "Musterstraße 12", postalCode = "20095", city = "Hamburg"),
            email = "max@example.com",
            phone = "+49 40 1234567",
            taxIdentifier = TaxIdentifier(TaxIdentifierKind.TAX_NUMBER, "12/345/67890"),
            bankAccount = BankAccount(
                holder = "Max Mustermann",
                iban = "DE89 3704 0044 0532 0130 00",
                bic = "COBADEFFXXX",
                bankName = "Beispielbank",
                holderLabel = AccountHolderLabel.NEUTRAL,
            ),
        ),
        client = Client(
            name = "Example Events GmbH",
            address = PostalAddress(street = "Beispielweg 5", postalCode = "50667", city = "Köln"),
        ),
        itemDescription = "DJ-Set Example Warehouse Rave, Halle Example, Berlin",
        amounts = InvoiceAmounts.smallBusiness(netCents = 32_500),
    ),
    gig = Gig(
        eventName = "Example Warehouse Rave",
        venueName = "Halle Example",
        city = "Berlin",
        date = LocalDate.of(2026, 10, 10),
        start = LocalTime.of(23, 0),
        end = LocalTime.of(5, 30),
    ),
    fee = Fee.Hourly(rateCents = 5_000),
    venueId = 1,
    clientId = 1,
)

/**
 * Tests that a database written by an older version of abendkasse still opens, with its data
 * ([ADR-0002](https://github.com/thomaswening/abendkasse/blob/main/docs/adr/0002-native-android-app-structure-and-build.md), Consequences;
 * [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041)).
 * The tables of each older version come from `app/schemas`. Each new database version adds a test here with rows
 * as that version wrote them.
 */
@RunWith(RobolectricTestRunner::class)
class AbendkasseDatabaseTest {

    private val databaseFile = RuntimeEnvironment.getApplication().getDatabasePath(TEST_DATABASE_FILE)

    // With a driver and the file's full path: without them, the helper compares the file name by '/' and fails
    // on Windows.
    @get:Rule
    val helper = MigrationTestHelper(
        instrumentation = InstrumentationRegistry.getInstrumentation(),
        file = databaseFile,
        driver = AndroidSQLiteDriver(),
        databaseClass = AbendkasseDatabase::class,
    )

    /** [REQ-030](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-030), [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `a database of version 1 still opens with its invoice`() = runTest {
        // Arrange
        writeDatabase(version = 1, VERSION_1_ROWS)

        // Act
        val stored = InvoiceArchive(openCurrentVersion()).invoice(InvoiceNumber(2026, 3))

        // Assert
        assertEquals(VERSION_1_INVOICE, stored)
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `a database of version 1 still counts on from its highest number`() = runTest {
        // Arrange
        writeDatabase(version = 1, VERSION_1_ROWS)

        // Act
        val next = InvoiceArchive(openCurrentVersion()).nextNumber(LocalDate.of(2026, 11, 2))

        // Assert
        assertEquals("2026-004", next.toString())
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `a database of version 1 still opens with its venue`() = runTest {
        // Arrange
        writeDatabase(version = 1, VERSION_1_ROWS)
        val database = openCurrentVersion()

        // Act
        val venue = database.venues().venue(1)

        // Assert
        assertEquals(VenueRow(id = 1, name = "Halle Example", city = "Berlin"), venue)
    }

    /** [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051), [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `a database of version 1 takes a draft for its venue`() = runTest {
        // Arrange
        writeDatabase(version = 1, VERSION_1_ROWS)
        val drafts = Drafts(openCurrentVersion())
        val content = draftOf("Winter Night").copy(venueId = 1, clientId = 1)

        // Act
        val id = drafts.keep(null, content)

        // Assert
        assertEquals(content, drafts.content(id))
    }

    /** [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051), [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052), [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `a draft of version 2 opens unchanged, at part 1 with no note confirmed`() = runTest {
        // Arrange
        writeDatabase(version = 2, VERSION_2_ROWS)

        // Act
        val draft = Drafts(openCurrentVersion()).content(1)

        // Assert
        assertEquals(draftOf("Winter Night"), draft)
    }

    /** [REQ-030](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-030), [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `a database of version 2 still opens with its invoice`() = runTest {
        // Arrange
        writeDatabase(version = 2, VERSION_2_ROWS)

        // Act
        val stored = InvoiceArchive(openCurrentVersion()).invoice(InvoiceNumber(2026, 3))

        // Assert
        assertEquals(VERSION_1_INVOICE, stored)
    }

    /** [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023), [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015), [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `a draft of version 3 opens unchanged, without an email address and with nothing pre-filled`() = runTest {
        // Arrange
        writeDatabase(version = 3, VERSION_3_ROWS)

        // Act
        val draft = Drafts(openCurrentVersion()).content(1)

        // Assert
        assertEquals(draftOf("Winter Night").copy(part = FormPart.INVOICE, confirmedNotes = listOf("LONG_GIG: PT23H")), draft)
    }

    /** [REQ-030](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-030), [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `a database of version 3 still opens with its invoice`() = runTest {
        // Arrange
        writeDatabase(version = 3, VERSION_3_ROWS)

        // Act
        val stored = InvoiceArchive(openCurrentVersion()).invoice(InvoiceNumber(2026, 3))

        // Assert
        assertEquals(VERSION_1_INVOICE, stored)
    }

    /** [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023), [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `a draft of version 4 opens unchanged, its email going to the client's own address`() = runTest {
        // Arrange
        writeDatabase(version = 4, VERSION_4_ROWS)

        // Act
        val draft = Drafts(openCurrentVersion()).content(1)

        // Assert
        val expected = draftOf("Winter Night").copy(
            venueId = 1,
            venueName = "Halle Example",
            venueCity = "Berlin",
            clientId = 1,
            client = ClientColumns("Example Events GmbH", AddressColumns("Beispielweg 5", "50667", "Köln")),
            part = FormPart.INVOICE,
            clientEmail = "buchhaltung@example.com",
            prefilledEventName = "Winter Night",
            prefilledStart = LocalTime.of(22, 0),
            prefilledClientId = 1,
        )
        assertEquals(expected, draft)
    }

    /** [REQ-030](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-030), [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `a database of version 4 still opens with its invoice`() = runTest {
        // Arrange
        writeDatabase(version = 4, VERSION_4_ROWS)

        // Act
        val stored = InvoiceArchive(openCurrentVersion()).invoice(InvoiceNumber(2026, 3))

        // Assert
        assertEquals(VERSION_1_INVOICE, stored)
    }

    /** [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023), [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `a draft of version 5 with a recipient of its own opens with the client's stored address`() = runTest {
        // Arrange
        writeDatabase(version = 5, VERSION_5_ROWS)

        // Act
        val draft = Drafts(openCurrentVersion()).content(1)

        // Assert
        val expected = draftOf("Winter Night").copy(
            venueId = 1,
            venueName = "Halle Example",
            venueCity = "Berlin",
            clientId = 1,
            client = ClientColumns("Example Events GmbH", AddressColumns("Beispielweg 5", "50667", "Köln")),
            part = FormPart.INVOICE,
            clientEmail = "buchhaltung@example.com",
            prefilledEventName = "Winter Night",
            prefilledStart = LocalTime.of(22, 0),
            prefilledClientId = 1,
        )
        assertEquals(expected, draft)
    }

    /** [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023), [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `a draft of version 5 for a new client opens unchanged`() = runTest {
        // Arrange
        writeDatabase(version = 5, VERSION_5_ROWS)

        // Act
        val draft = Drafts(openCurrentVersion()).content(2)

        // Assert
        val expected = draftOf("Winter Night").copy(
            venueName = "Keller Example",
            venueCity = "Bremen",
            client = ClientColumns("Keller Kultur e. V.", AddressColumns("Musterweg 1", "28195", "Bremen")),
            clientEmail = "keller@example.org",
        )
        assertEquals(expected, draft)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `an address ticked in a draft of version 5 is not stored for the client`() = runTest {
        // Arrange
        writeDatabase(version = 5, VERSION_5_ROWS)

        // Act
        val client = openCurrentVersion().clients().client(1)

        // Assert
        assertEquals("buchhaltung@example.com", client?.email)
    }

    /** [REQ-030](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-030), [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `a database of version 5 still opens with its invoice`() = runTest {
        // Arrange
        writeDatabase(version = 5, VERSION_5_ROWS)

        // Act
        val stored = InvoiceArchive(openCurrentVersion()).invoice(InvoiceNumber(2026, 3))

        // Assert
        assertEquals(VERSION_1_INVOICE, stored)
    }

    /** [REQ-030](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-030), [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041), [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `a database of version 6 still opens with its invoice, linked to its venue and its client`() = runTest {
        // Arrange
        writeDatabase(version = 6, VERSION_6_ROWS)

        // Act
        val stored = InvoiceArchive(openCurrentVersion()).invoice(InvoiceNumber(2026, 3))

        // Assert
        assertEquals(VERSION_1_INVOICE, stored)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `a database of version 6 still opens with its venue`() = runTest {
        // Arrange
        writeDatabase(version = 6, VERSION_6_ROWS)

        // Act
        val venues = openCurrentVersion().venues().all()

        // Assert
        assertEquals(listOf(VenueRow(id = 1, name = "Halle Example", city = "Berlin")), venues)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `an invoice of version 6 is linked to the client whose name and address it shows`() = runTest {
        // Arrange
        val otherOwner = listOf(
            "INSERT INTO clients (id, name, email, street, postalCode, city) VALUES (2, 'Nord Booking UG', '', 'Hafenstraße 3', '20457', 'Hamburg')",
            "UPDATE venues SET clientId = 2",
        )
        writeDatabase(version = 6, VERSION_6_ROWS + otherOwner)

        // Act
        val stored = InvoiceArchive(openCurrentVersion()).invoice(InvoiceNumber(2026, 3))

        // Assert
        assertEquals(1L, stored?.clientId)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `of two equal clients, an invoice of version 6 is linked to its venue's`() = runTest {
        // Arrange
        writeDatabase(version = 6, VERSION_6_ROWS + TWIN_OF_CLIENT + "UPDATE venues SET clientId = 2")

        // Act
        val stored = InvoiceArchive(openCurrentVersion()).invoice(InvoiceNumber(2026, 3))

        // Assert
        assertEquals(2L, stored?.clientId)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `an invoice of version 6 whose client moved is linked to its venue's client`() = runTest {
        // Arrange
        writeDatabase(version = 6, VERSION_6_ROWS + "UPDATE clients SET street = 'Umzugsweg 9'")

        // Act
        val stored = InvoiceArchive(openCurrentVersion()).invoice(InvoiceNumber(2026, 3))

        // Assert
        assertEquals(VERSION_1_INVOICE, stored)
    }

    /** [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051), [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053), [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `a draft of version 6 opens with its client and its own rate`() = runTest {
        // Arrange
        writeDatabase(version = 6, VERSION_6_ROWS)

        // Act
        val draft = Drafts(openCurrentVersion()).content(1)

        // Assert
        val template = draftOf("Winter Night")
        val expected = template.copy(
            venueId = 1,
            venueName = "Halle Example",
            venueCity = "Berlin",
            clientId = 1,
            client = ClientColumns("Example Events GmbH", AddressColumns("Beispielweg 5", "50667", "Köln")),
            fee = template.fee.copy(rateText = "60"),
            part = FormPart.INVOICE,
            confirmedNotes = listOf("LONG_GIG: PT23H"),
            clientEmail = "buchhaltung@example.com",
            prefilledEventName = "Winter Night",
            prefilledStart = LocalTime.of(22, 0),
            prefilledClientId = 1,
        )
        assertEquals(expected, draft)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039), [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `an invoice of version 7 opens as one that replaces none and was not replaced`() = runTest {
        // Arrange
        writeDatabase(version = 7, VERSION_7_ROWS)

        // Act
        val archive = InvoiceArchive(openCurrentVersion())

        // Assert
        assertEquals(VERSION_1_INVOICE, archive.invoice(InvoiceNumber(2026, 3)))
        assertNull(archive.listed().single().replacedBy)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039), [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `a draft of version 7 opens as one that corrects no invoice`() = runTest {
        // Arrange
        writeDatabase(version = 7, VERSION_7_ROWS)

        // Act
        val draft = Drafts(openCurrentVersion()).content(1)

        // Assert
        assertEquals("Winter Night", draft?.eventName)
        assertNull(draft?.correction)
    }

    private val openDatabases = mutableListOf<AbendkasseDatabase>()

    @After
    fun closeDatabases() = openDatabases.forEach(AbendkasseDatabase::close)

    private fun writeDatabase(version: Int, rows: List<String>) {
        helper.createDatabase(version).use { connection -> rows.forEach(connection::execSQL) }
    }

    /** The test database opened as the app opens its own: current version, every migration. */
    private fun openCurrentVersion(): AbendkasseDatabase {
        val database = AbendkasseDatabase.open(RuntimeEnvironment.getApplication(), TEST_DATABASE_FILE)
        openDatabases += database
        return database
    }
}
