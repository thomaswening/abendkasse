package io.github.thomaswening.abendkasse.backup

import io.github.thomaswening.abendkasse.database.AbendkasseDatabase
import io.github.thomaswening.abendkasse.database.ClientOfInvoice
import io.github.thomaswening.abendkasse.database.CorrectionColumns
import io.github.thomaswening.abendkasse.database.Drafts
import io.github.thomaswening.abendkasse.database.FormPart
import io.github.thomaswening.abendkasse.database.INVENTED_CLIENT_ROW
import io.github.thomaswening.abendkasse.database.InvoiceArchive
import io.github.thomaswening.abendkasse.database.InvoiceToIssue
import io.github.thomaswening.abendkasse.database.KnownVenues
import io.github.thomaswening.abendkasse.database.STORED_FLAT_INVOICE
import io.github.thomaswening.abendkasse.database.STORED_HOURLY_INVOICE
import io.github.thomaswening.abendkasse.database.StoredInvoice
import io.github.thomaswening.abendkasse.database.VenueOfInvoice
import io.github.thomaswening.abendkasse.database.VenueRow
import io.github.thomaswening.abendkasse.database.draftOf
import io.github.thomaswening.abendkasse.database.emptyDatabase
import io.github.thomaswening.abendkasse.database.forVenue
import io.github.thomaswening.abendkasse.database.numbered
import io.github.thomaswening.abendkasse.database.toClient
import io.github.thomaswening.abendkasse.invoice.CORRECTED_GIG_INVOICE
import io.github.thomaswening.abendkasse.invoice.INVENTED_PERFORMER
import io.github.thomaswening.abendkasse.invoice.INVENTED_PROFILE
import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import io.github.thomaswening.abendkasse.profile.ProfileStore
import io.github.thomaswening.abendkasse.profile.inMemoryProfileStore
import io.github.thomaswening.abendkasse.saving.FAKE_PDF
import io.github.thomaswening.abendkasse.saving.OwnCopies
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The day of every export in these tests. */
private val EXPORT_DAY = LocalDate.of(2026, 12, 18)

/** Where CI collects the sample export file for the pull request's demo report. */
private const val SAMPLE_FOLDER = "build/outputs/export-sample"

/** The invented performer under another name, as a profile typed in the setup of a new phone. */
private val PROFILE_TYPED_ON_NEW_PHONE = INVENTED_PROFILE.copy(performer = INVENTED_PERFORMER.copy(name = "Kim Neu"))

/** When the invented drafts were edited last. */
private val DRAFTS_EDITED_AT: Instant = Instant.parse("2026-12-18T21:30:00Z")

/** A date in 2026, for which the counter proposes the next number. */
private val DAY_IN_2026 = LocalDate.of(2026, 12, 20)

/**
 * Tests of [StoredData]: the export file, its import and deleting all data, on databases and profile stores in
 * memory. The phone with the invented data has the profile, one client, one venue, two drafts and the invoices
 * `2026-001` and `2026-014`, as in [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042)'s example.
 */
@RunWith(RobolectricTestRunner::class)
class StoredDataTest {

    private val oldPhone = Phone()
    private val newPhone = Phone()

    @After
    fun closeDatabases() {
        oldPhone.database.close()
        newPhone.database.close()
    }

    /** [REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025) */
    @Test
    fun `an export holds the issued numbers and the invoices without their PDFs`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()

        // Act
        val exported = oldPhone.storedData.export(EXPORT_DAY)

        // Assert
        val file = parsedExport(exported)
        assertEquals(listOf("2026-001", "2026-014"), file.issuedNumbers)
        assertEquals(listOf("2026-001", "2026-014"), file.invoices.map { invoice -> invoice.number })
    }

    /** [REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025) */
    @Test
    fun `an export holds the profile, the client and the venue`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()

        // Act
        val exported = oldPhone.storedData.export(EXPORT_DAY)

        // Assert
        val file = parsedExport(exported)
        assertEquals(INVENTED_PERFORMER.name, file.profile.getValue("performer.name").content)
        assertEquals(listOf(INVENTED_CLIENT_ROW.name), file.clients.map { client -> client.name })
        assertEquals(listOf("Club Example"), file.venues.map { venue -> venue.name })
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `an export imported on a new phone gives back the same data`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        val exported = oldPhone.storedData.export(EXPORT_DAY)

        // Act
        newPhone.storedData.import(exported, replacesProfile = false)

        // Assert
        assertEquals(exported, newPhone.storedData.export(EXPORT_DAY))
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `an import into an empty app reports it as imported`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()

        // Act
        val result = newPhone.storedData.import(oldPhone.storedData.export(EXPORT_DAY), replacesProfile = false)

        // Assert
        assertEquals(ImportResult.Imported, result)
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `after an import the counter continues from the highest number issued`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        newPhone.storedData.import(oldPhone.storedData.export(EXPORT_DAY), replacesProfile = false)

        // Act
        val next = InvoiceArchive(newPhone.database).nextNumber(DAY_IN_2026)

        // Assert
        assertEquals("2026-015", next.toString())
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `an import is refused while an invoice is stored`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        InvoiceArchive(newPhone.database).issue(STORED_FLAT_INVOICE.numbered("2026-003"))

        // Act
        val result = newPhone.storedData.import(oldPhone.storedData.export(EXPORT_DAY), replacesProfile = true)

        // Assert
        assertEquals(ImportResult.DataExists, result)
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `an import is refused while a client is stored`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        newPhone.database.clients().insert(INVENTED_CLIENT_ROW)

        // Act
        val result = newPhone.storedData.import(oldPhone.storedData.export(EXPORT_DAY), replacesProfile = true)

        // Assert
        assertEquals(ImportResult.DataExists, result)
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `a refused import changes nothing`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        InvoiceArchive(newPhone.database).issue(STORED_FLAT_INVOICE.numbered("2026-003"))
        val before = newPhone.storedData.export(EXPORT_DAY)

        // Act
        newPhone.storedData.import(oldPhone.storedData.export(EXPORT_DAY), replacesProfile = true)

        // Assert
        assertEquals(before, newPhone.storedData.export(EXPORT_DAY))
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `an import over a typed profile asks first and keeps that profile`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        newPhone.profileStore.save(PROFILE_TYPED_ON_NEW_PHONE)

        // Act
        val result = newPhone.storedData.import(oldPhone.storedData.export(EXPORT_DAY), replacesProfile = false)

        // Assert
        assertEquals(ImportResult.ProfileExists, result)
        assertEquals(PROFILE_TYPED_ON_NEW_PHONE, newPhone.profileStore.profile.first())
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `an import allowed to replace a typed profile replaces it`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        newPhone.profileStore.save(PROFILE_TYPED_ON_NEW_PHONE)

        // Act
        newPhone.storedData.import(oldPhone.storedData.export(EXPORT_DAY), replacesProfile = true)

        // Assert
        assertEquals(INVENTED_PROFILE, newPhone.profileStore.profile.first())
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `a JSON file that is not an export is refused`() = runTest {
        // Act
        val result = newPhone.storedData.import("""{"invoices": []}""", replacesProfile = false)

        // Assert
        assertEquals(ImportResult.NotAnExport, result)
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `an export of another program is refused`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        val otherProgram = changed(oldPhone.storedData.export(EXPORT_DAY)) { file -> file.copy(format = "other-export") }

        // Act
        val result = newPhone.storedData.import(otherProgram, replacesProfile = false)

        // Assert
        assertEquals(ImportResult.NotAnExport, result)
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `an export of a later version of abendkasse is refused`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        val laterVersion = changed(oldPhone.storedData.export(EXPORT_DAY)) { file -> file.copy(version = EXPORT_VERSION + 1) }

        // Act
        val result = newPhone.storedData.import(laterVersion, replacesProfile = false)

        // Assert
        assertEquals(ImportResult.NewerVersion, result)
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `an export whose invoice lost its issued number is refused and changes nothing`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        val damaged = changed(oldPhone.storedData.export(EXPORT_DAY)) { file -> file.copy(issuedNumbers = listOf("2026-001")) }

        // Act
        val result = newPhone.storedData.import(damaged, replacesProfile = false)

        // Assert
        assertEquals(ImportResult.NotAnExport, result)
        assertFalse(newPhone.storedData.holdsData())
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `an export whose profile lost its name is refused and changes nothing`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        val damaged = changed(oldPhone.storedData.export(EXPORT_DAY)) { file -> file.copy(profile = file.profile - "performer.name") }

        // Act
        val result = newPhone.storedData.import(damaged, replacesProfile = false)

        // Assert
        assertEquals(ImportResult.NotAnExport, result)
        assertFalse(newPhone.storedData.holdsData())
    }

    /** [REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025) */
    @Test
    fun `an export holds the drafts`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()

        // Act
        val exported = oldPhone.storedData.export(EXPORT_DAY)

        // Assert
        assertEquals(listOf("Club Example", "Bar Muster"), parsedExport(exported).drafts.map { draft -> draft.venueName })
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `an import is refused while a draft is stored`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        Drafts(newPhone.database).keep(null, draftOf("Winter Night"))

        // Act
        val result = newPhone.storedData.import(oldPhone.storedData.export(EXPORT_DAY), replacesProfile = true)

        // Assert
        assertEquals(ImportResult.DataExists, result)
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `an export of version 1, without drafts, is taken over`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        val version1 = asVersion1(oldPhone.storedData.export(EXPORT_DAY))

        // Act
        val result = newPhone.storedData.import(version1, replacesProfile = false)

        // Assert
        assertEquals(ImportResult.Imported, result)
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041), [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052) */
    @Test
    fun `an export of version 2, whose drafts have no part, is taken over with its drafts at part 1`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        val version2 = asVersion2(oldPhone.storedData.export(EXPORT_DAY))

        // Act
        val result = newPhone.storedData.import(version2, replacesProfile = false)

        // Assert
        assertEquals(ImportResult.Imported, result)
        assertEquals(listOf(FormPart.GIG, FormPart.GIG), newPhone.database.drafts().all().map { draft -> draft.content.part })
    }

    /** [REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025), [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052) */
    @Test
    fun `an export brings back the part a draft was left in and its confirmed notes`() = runTest {
        // Arrange
        val left = draftOf("Winter Night").copy(part = FormPart.INVOICE, confirmedNotes = listOf("LONG_GIG: PT23H"))
        oldPhone.profileStore.save(INVENTED_PROFILE)
        Drafts(oldPhone.database).keep(null, left)

        // Act
        newPhone.storedData.import(oldPhone.storedData.export(EXPORT_DAY), replacesProfile = false)

        // Assert
        assertEquals(listOf(left), newPhone.database.drafts().all().map { draft -> draft.content })
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `an export of version 3, whose drafts have no email address, is taken over with its drafts`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        val version3 = asVersion3(oldPhone.storedData.export(EXPORT_DAY))

        // Act
        val result = newPhone.storedData.import(version3, replacesProfile = false)

        // Assert
        assertEquals(ImportResult.Imported, result)
        assertEquals(oldPhone.database.drafts().all(), newPhone.database.drafts().all())
    }

    /** [REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023), [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `an export brings back a draft's email address and pre-filled values`() = runTest {
        // Arrange
        val draft = draftOf("Winter Night")
        val left = draft.copy(
            clientEmail = "kasse@example.org",
            prefilledEventName = "Winter Night",
            prefilledStart = LocalTime.of(22, 0),
            prefilledEnd = LocalTime.of(4, 0),
            fee = draft.fee.copy(prefilledFlatCents = 25_000, isTypedBeforeVenue = true),
        )
        oldPhone.profileStore.save(INVENTED_PROFILE)
        Drafts(oldPhone.database).keep(null, left)

        // Act
        newPhone.storedData.import(oldPhone.storedData.export(EXPORT_DAY), replacesProfile = false)

        // Assert
        assertEquals(listOf(left), newPhone.database.drafts().all().map { row -> row.content })
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `an export of version 4, whose drafts have no recipient of their own, is taken over with its drafts`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        val version4 = asVersion4(oldPhone.storedData.export(EXPORT_DAY))

        // Act
        val result = newPhone.storedData.import(version4, replacesProfile = false)

        // Assert
        assertEquals(ImportResult.Imported, result)
        assertEquals(oldPhone.database.drafts().all(), newPhone.database.drafts().all())
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `a draft with a recipient of its own in an export of version 5 takes the client's stored address`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        val version5 = asVersion5WithOwnRecipients(oldPhone.storedData.export(EXPORT_DAY))

        // Act
        val result = newPhone.storedData.import(version5, replacesProfile = false)

        // Assert
        assertEquals(ImportResult.Imported, result)
        assertEquals(INVENTED_CLIENT_ROW.email, newPhone.database.drafts().all().first().content.clientEmail)
    }

    /** [REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025) */
    @Test
    fun `an export names no recipient of a draft's own any more`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()

        // Act
        val exported = oldPhone.storedData.export(EXPORT_DAY)

        // Assert
        assertFalse("isOwnRecipient" in exported)
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `an export of a later version that holds something new is refused as such`() = runTest {
        // Act
        val result = newPhone.storedData.import("""{"format": "$EXPORT_FORMAT", "version": 99, "receipts": []}""", replacesProfile = false)

        // Assert
        assertEquals(ImportResult.NewerVersion, result)
    }

    /** [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042) */
    @Test
    fun `deleting all data starts the counter at 001 again`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()

        // Act
        oldPhone.storedData.deleteAll()

        // Assert
        assertEquals("2026-001", InvoiceArchive(oldPhone.database).nextNumber(DAY_IN_2026).toString())
    }

    /** [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042) */
    @Test
    fun `deleting all data leaves nothing stored, the issued numbers included`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()

        // Act
        oldPhone.storedData.deleteAll()

        // Assert
        assertFalse(oldPhone.storedData.holdsData())
        assertNull(oldPhone.profileStore.profile.first())
    }

    /** [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042) */
    @Test
    fun `deleting all data deletes abendkasse's own PDF copies`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        oldPhone.ownCopies.keep("2026-001", FAKE_PDF)

        // Act
        oldPhone.storedData.deleteAll()

        // Assert
        assertNull(oldPhone.ownCopies.read("2026-001"))
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041), [REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033) */
    @Test
    fun `an import leaves no older PDF copy that could open for an imported invoice`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        newPhone.ownCopies.keep("2026-001", FAKE_PDF)

        // Act
        newPhone.storedData.import(oldPhone.storedData.export(EXPORT_DAY), replacesProfile = false)

        // Assert
        assertNull(newPhone.ownCopies.read("2026-001"))
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `a refused import keeps the PDF copies`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        oldPhone.ownCopies.keep("2026-001", FAKE_PDF)

        // Act
        oldPhone.storedData.import(oldPhone.storedData.export(EXPORT_DAY), replacesProfile = false)

        // Assert
        assertNotNull(oldPhone.ownCopies.read("2026-001"))
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `after deleting all data an import is taken over`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        val exported = oldPhone.storedData.export(EXPORT_DAY)
        oldPhone.storedData.deleteAll()

        // Act
        val result = oldPhone.storedData.import(exported, replacesProfile = false)

        // Assert
        assertEquals(ImportResult.Imported, result)
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041), [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `an export of version 6 is taken over with every invoice linked to its client`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        val exported = oldPhone.storedData.export(EXPORT_DAY)

        // Act
        val result = newPhone.storedData.import(asVersion6(exported), replacesProfile = false)

        // Assert
        assertEquals(ImportResult.Imported, result)
        assertEquals(exported, newPhone.storedData.export(EXPORT_DAY))
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041), [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `an invoice of version 6 that shows no stored client's address is linked to its venue's client`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        val moved = changed(asVersion6(oldPhone.storedData.export(EXPORT_DAY))) { file ->
            file.copy(clients = file.clients.map { client -> client.copy(name = "Beispiel Nachfolge GmbH") })
        }

        // Act
        newPhone.storedData.import(moved, replacesProfile = false)

        // Assert
        val clientId = newPhone.database.clients().all().single().id
        assertEquals(listOf(clientId, clientId), KnownVenues(newPhone.database).pastInvoices().map { past -> past.clientId })
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041), [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `an export of version 1 is taken over with every invoice linked to its client`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()

        // Act
        newPhone.storedData.import(asVersion1(oldPhone.storedData.export(EXPORT_DAY)), replacesProfile = false)

        // Assert
        assertEquals(KnownVenues(oldPhone.database).pastInvoices(), KnownVenues(newPhone.database).pastInvoices())
    }

    /** [REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025) */
    @Test
    fun `an export names no client and no rate of a venue any more`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()

        // Act
        val exported = oldPhone.storedData.export(EXPORT_DAY)

        // Assert
        val venue = Json.parseToJsonElement(exported).jsonObject.getValue("venues").jsonArray.single().jsonObject
        assertEquals(setOf("id", "name", "city"), venue.keys)
    }

    /** [REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025), [REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015) */
    @Test
    fun `an export brings back which gig a draft's fee is suggested from`() = runTest {
        // Arrange
        val draft = draftOf("Winter Night")
        val left = draft.copy(
            fee = draft.fee.copy(
                prefilledGigDate = LocalDate.of(2026, 9, 19),
                prefilledEventName = "Example Night",
                prefilledVenueName = "Bar Muster",
            ),
        )
        oldPhone.profileStore.save(INVENTED_PROFILE)
        Drafts(oldPhone.database).keep(null, left)

        // Act
        newPhone.storedData.import(oldPhone.storedData.export(EXPORT_DAY), replacesProfile = false)

        // Assert
        assertEquals(listOf(left), newPhone.database.drafts().all().map { row -> row.content })
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039), [REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025) */
    @Test
    fun `an export brings back what replaces which invoice and what a draft corrects`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        oldPhone.correctUnderNewNumber()
        val exported = oldPhone.storedData.export(EXPORT_DAY)

        // Act
        val result = newPhone.storedData.import(exported, replacesProfile = false)

        // Assert
        val archive = InvoiceArchive(newPhone.database)
        assertEquals(ImportResult.Imported, result)
        assertEquals(InvoiceNumber(2026, 15), archive.replacementOf(InvoiceNumber(2026, 1))?.number)
        assertEquals(CORRECTED_GIG_INVOICE.replaces, archive.invoice(InvoiceNumber(2026, 15))?.invoice?.replaces)
        assertEquals(CORRECTION_OF_014, Drafts(newPhone.database).correctionOf(InvoiceNumber(2026, 14))?.content?.correction)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039), [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `an export of version 7 is taken over without any correction`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        val exported = oldPhone.storedData.export(EXPORT_DAY)

        // Act
        val result = newPhone.storedData.import(asVersion7(exported), replacesProfile = false)

        // Assert
        assertEquals(ImportResult.Imported, result)
        assertEquals(exported, newPhone.storedData.export(EXPORT_DAY))
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039), [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `a file whose draft corrects an invoice it does not hold is refused`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()
        oldPhone.correctUnderNewNumber()
        val incomplete = changed(oldPhone.storedData.export(EXPORT_DAY)) { file ->
            file.copy(invoices = file.invoices.filterNot { invoice -> invoice.number == "2026-014" })
        }

        // Act
        val result = newPhone.storedData.import(incomplete, replacesProfile = false)

        // Assert
        assertEquals(ImportResult.NotAnExport, result)
    }

    /**
     * Writes the export of the invented data to the build folder, for the demo report. It compares nothing.
     * [REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025)
     */
    @Test
    fun `sample export file of invented data`() = runTest {
        // Arrange
        oldPhone.fillWithInventedData()

        // Act
        val exported = oldPhone.storedData.export(EXPORT_DAY)

        // Assert
        val sample = File(SAMPLE_FOLDER, "abendkasse-export-$EXPORT_DAY.json")
        sample.parentFile?.mkdirs()
        sample.writeText(exported)
        assertTrue(sample.exists())
    }
}

private fun parsedExport(text: String): ExportFile = Json.decodeFromString(ExportFile.serializer(), text)

/** The export file [text] after [change], as a file changed by hand or by another program. */
private fun changed(text: String, change: (ExportFile) -> ExportFile): String =
    Json.encodeToString(ExportFile.serializer(), change(parsedExport(text)))

/**
 * The export file [text] as version 6 wrote it: its venue names the client and a rate, its invoices name no client, and
 * a draft says whether its rate is kept, not which gig a suggested fee is from.
 */
private fun asVersion6(text: String): String {
    val file = Json.parseToJsonElement(text).jsonObject
    val client = file.getValue("clients").jsonArray.first().jsonObject.getValue("id")
    val venues = file.getValue("venues").jsonArray
        .map { venue -> JsonObject(venue.jsonObject + ("clientId" to client) + ("hourlyRateCents" to JsonPrimitive(6_000))) }
    val invoices = file.getValue("invoices").jsonArray.map { invoice -> JsonObject(invoice.jsonObject - "clientId") }
    val drafts = file.getValue("drafts").jsonArray.map { draft -> asVersion6(draft.jsonObject) }
    val changed = mapOf("venues" to JsonArray(venues), "invoices" to JsonArray(invoices), "drafts" to JsonArray(drafts))
    return JsonObject(file + changed + ("version" to JsonPrimitive(6))).toString()
}

private fun asVersion6(draft: JsonObject): JsonObject {
    val fee = draft.getValue("fee").jsonObject - "prefilledGigDate" - "prefilledEventName" - "prefilledVenueName"
    return JsonObject(draft - "prefilledClientId" + ("fee" to JsonObject(fee + ("isKeepingRate" to JsonPrimitive(true)))))
}

/** The export file [text] as version 5 wrote it, with an address of its own, ticked to be kept, in every draft. */
private fun asVersion5WithOwnRecipients(text: String): String {
    val file = Json.parseToJsonElement(asVersion6(text)).jsonObject
    val ownRecipient = mapOf(
        "clientEmail" to JsonPrimitive("kasse@example.org"),
        "isOwnRecipient" to JsonPrimitive(true),
        "isKeepingRecipient" to JsonPrimitive(true),
    )
    val drafts = file.getValue("drafts").jsonArray.map { draft -> JsonObject(draft.jsonObject + ownRecipient) }
    return JsonObject(file + ("drafts" to JsonArray(drafts)) + ("version" to JsonPrimitive(5))).toString()
}

/** The export file [text] as version 4 wrote it, whose drafts are laid out as those of version 6. */
private fun asVersion4(text: String): String =
    JsonObject(Json.parseToJsonElement(asVersion6(text)).jsonObject + ("version" to JsonPrimitive(4))).toString()

/** The export file [text] as version 3 wrote it, before a draft had an email address and pre-filled values. */
private fun asVersion3(text: String): String {
    val file = Json.parseToJsonElement(asVersion6(text)).jsonObject
    val drafts = file.getValue("drafts").jsonArray.map { draft -> asVersion3(draft.jsonObject) }
    return JsonObject(file + ("drafts" to JsonArray(drafts)) + ("version" to JsonPrimitive(3))).toString()
}

private fun asVersion3(draft: JsonObject): JsonObject {
    val fee = JsonObject(draft.getValue("fee").jsonObject - "prefilledFlatCents" - "isTypedBeforeVenue")
    return JsonObject(draft - "clientEmail" - "prefilledEventName" - "prefilledStart" - "prefilledEnd" + ("fee" to fee))
}

/** The export file [text] as version 2 wrote it, when the form had one screen. */
private fun asVersion2(text: String): String {
    val file = Json.parseToJsonElement(asVersion3(text)).jsonObject
    val drafts = file.getValue("drafts").jsonArray.map { draft -> JsonObject(draft.jsonObject - "part" - "confirmedNotes") }
    return JsonObject(file + ("drafts" to JsonArray(drafts)) + ("version" to JsonPrimitive(2))).toString()
}

/** The export file [text] as version 1 wrote it, before there were drafts. */
private fun asVersion1(text: String): String {
    val file = Json.parseToJsonElement(asVersion6(text)).jsonObject
    return JsonObject(file - "drafts" + ("version" to JsonPrimitive(1))).toString()
}

/** The export file [text] as version 7 wrote it, before there were corrections. */
private fun asVersion7(text: String): String {
    val file = Json.parseToJsonElement(text).jsonObject
    val invoices = file.getValue("invoices").jsonArray.map { invoice -> JsonObject(invoice.jsonObject - "replaces" - "replacedBy") }
    val drafts = file.getValue("drafts").jsonArray.map { draft -> JsonObject(draft.jsonObject - "correction") }
    val changed = mapOf("invoices" to JsonArray(invoices), "drafts" to JsonArray(drafts), "version" to JsonPrimitive(7))
    return JsonObject(file + changed).toString()
}

/** What the draft of [correctUnderNewNumber] corrects ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)). */
private val CORRECTION_OF_014 = CorrectionColumns(year = 2026, sequence = 14, keepsNumber = true, isAlreadySent = false)

/** [this] invoice under [number], keeping its own invoice date, which lies in 2026 like the number. */
private fun StoredInvoice.withNumber(number: String): StoredInvoice = copy(invoice = invoice.copy(number = number))

/** One phone's database and profile store, both in memory. */
private class Phone {
    val database: AbendkasseDatabase = emptyDatabase()
    val profileStore: ProfileStore = inMemoryProfileStore()
    val ownCopies = OwnCopies(Files.createTempDirectory("abendkasse-copies").toFile().apply { deleteOnExit() })
    val storedData = StoredData(database, profileStore, ownCopies)

    /** Corrects 2026-001 under the number 2026-015 and leaves a draft that corrects 2026-014. */
    suspend fun correctUnderNewNumber() {
        val correction = InvoiceToIssue(
            invoice = CORRECTED_GIG_INVOICE.copy(number = "2026-015"),
            gig = STORED_FLAT_INVOICE.gig,
            fee = STORED_FLAT_INVOICE.fee,
            venue = VenueOfInvoice.Known(database.venues().all().single().id),
            client = ClientOfInvoice.Known(database.clients().all().single().id),
            corrected = InvoiceNumber(2026, 1),
        )
        InvoiceArchive(database).issue(correction)
        Drafts(database, now = { DRAFTS_EDITED_AT }).keep(null, draftOf("Winter Night").copy(correction = CORRECTION_OF_014))
    }

    /** The invented profile, client and venue, and the invoices `2026-001` and `2026-014` and two drafts written for the venue. */
    suspend fun fillWithInventedData() {
        profileStore.save(INVENTED_PROFILE)
        val clientId = database.clients().insert(INVENTED_CLIENT_ROW)
        val venueId = database.venues().insert(VenueRow(name = "Club Example", city = "Hamburg"))
        val archive = InvoiceArchive(database)
        archive.issue(STORED_FLAT_INVOICE.withNumber("2026-001").forVenue(venueId).toClient(clientId))
        archive.issue(STORED_HOURLY_INVOICE.withNumber("2026-014").forVenue(venueId).toClient(clientId))
        val drafts = Drafts(database, now = { DRAFTS_EDITED_AT })
        drafts.keep(null, draftOf("Winter Night").copy(venueId = venueId, venueName = "Club Example", clientId = clientId, prefilledClientId = clientId))
        drafts.keep(null, draftOf("").copy(venueName = "Bar Muster", start = null, typedNumber = "2026-020"))
    }
}
