package io.github.thomaswening.abendkasse.backup

import io.github.thomaswening.abendkasse.database.AbendkasseDatabase
import io.github.thomaswening.abendkasse.database.Drafts
import io.github.thomaswening.abendkasse.database.INVENTED_CLIENT_ROW
import io.github.thomaswening.abendkasse.database.FormPart
import io.github.thomaswening.abendkasse.database.InvoiceArchive
import io.github.thomaswening.abendkasse.database.STORED_FLAT_INVOICE
import io.github.thomaswening.abendkasse.database.STORED_HOURLY_INVOICE
import io.github.thomaswening.abendkasse.database.StoredInvoice
import io.github.thomaswening.abendkasse.database.VenueRow
import io.github.thomaswening.abendkasse.database.draftOf
import io.github.thomaswening.abendkasse.database.emptyDatabase
import io.github.thomaswening.abendkasse.database.forVenue
import io.github.thomaswening.abendkasse.database.numbered
import io.github.thomaswening.abendkasse.invoice.INVENTED_PERFORMER
import io.github.thomaswening.abendkasse.invoice.INVENTED_PROFILE
import io.github.thomaswening.abendkasse.profile.ProfileStore
import io.github.thomaswening.abendkasse.profile.inMemoryProfileStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** The day of every export in these tests. */
private val EXPORT_DAY = LocalDate.of(2026, 12, 18)

/** Where CI collects the sample export file for the pull request's demo report. */
private const val SAMPLE_FOLDER = "build/outputs/export-sample"

/** The invented performer under another name, as a profile typed in the setup of a new phone. */
private val PROFILE_TYPED_ON_NEW_PHONE = INVENTED_PROFILE.copy(performer = INVENTED_PERFORMER.copy(name = "Kim Neu"))

/** The hourly rate the performer keeps for the invented venue (REQ-048). */
private const val VENUE_HOURLY_RATE_CENTS = 6_000L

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

/** The export file [text] as version 1 wrote it, before there were drafts. */
private fun asVersion1(text: String): String {
    val file = Json.parseToJsonElement(text).jsonObject
    return JsonObject(file - "drafts" + ("version" to JsonPrimitive(1))).toString()
}

/** The export file [text] as version 2 wrote it, when the form had one screen. */
private fun asVersion2(text: String): String {
    val file = Json.parseToJsonElement(text).jsonObject
    val drafts = file.getValue("drafts").jsonArray.map { draft -> JsonObject(asVersion3(draft.jsonObject) - "part" - "confirmedNotes") }
    return JsonObject(file + ("drafts" to JsonArray(drafts)) + ("version" to JsonPrimitive(2))).toString()
}

/** The export file [text] as version 3 wrote it, before a draft had an email address and pre-filled values. */
private fun asVersion3(text: String): String {
    val file = Json.parseToJsonElement(text).jsonObject
    val drafts = file.getValue("drafts").jsonArray.map { draft -> asVersion3(draft.jsonObject) }
    return JsonObject(file + ("drafts" to JsonArray(drafts)) + ("version" to JsonPrimitive(3))).toString()
}

private fun asVersion3(draft: JsonObject): JsonObject {
    val fee = JsonObject(draft.getValue("fee").jsonObject - "prefilledFlatCents" - "isTypedBeforeVenue")
    return JsonObject(draft - "clientEmail" - "prefilledEventName" - "prefilledStart" - "prefilledEnd" + ("fee" to fee))
}

/** The export file [text] as version 4 wrote it, whose drafts are laid out as today's. */
private fun asVersion4(text: String): String =
    JsonObject(Json.parseToJsonElement(text).jsonObject + ("version" to JsonPrimitive(4))).toString()

/** The export file [text] as version 5 wrote it, with an address of its own, ticked to be kept, in every draft. */
private fun asVersion5WithOwnRecipients(text: String): String {
    val file = Json.parseToJsonElement(text).jsonObject
    val ownRecipient = mapOf(
        "clientEmail" to JsonPrimitive("kasse@example.org"),
        "isOwnRecipient" to JsonPrimitive(true),
        "isKeepingRecipient" to JsonPrimitive(true),
    )
    val drafts = file.getValue("drafts").jsonArray.map { draft -> JsonObject(draft.jsonObject + ownRecipient) }
    return JsonObject(file + ("drafts" to JsonArray(drafts)) + ("version" to JsonPrimitive(5))).toString()
}

/** [this] invoice under [number], keeping its own invoice date, which lies in 2026 like the number. */
private fun StoredInvoice.withNumber(number: String): StoredInvoice = copy(invoice = invoice.copy(number = number))

/** One phone's database and profile store, both in memory. */
private class Phone {
    val database: AbendkasseDatabase = emptyDatabase()
    val profileStore: ProfileStore = inMemoryProfileStore()
    val storedData = StoredData(database, profileStore)

    /** The invented profile, client and venue with its hourly rate, and the invoices `2026-001` and `2026-014` and two drafts written for the venue. */
    suspend fun fillWithInventedData() {
        profileStore.save(INVENTED_PROFILE)
        val clientId = database.clients().insert(INVENTED_CLIENT_ROW)
        val venueId = database.venues().insert(
            VenueRow(name = "Club Example", city = "Hamburg", clientId = clientId, hourlyRateCents = VENUE_HOURLY_RATE_CENTS),
        )
        val archive = InvoiceArchive(database)
        archive.issue(STORED_FLAT_INVOICE.withNumber("2026-001").forVenue(venueId))
        archive.issue(STORED_HOURLY_INVOICE.withNumber("2026-014").forVenue(venueId))
        val drafts = Drafts(database, now = { DRAFTS_EDITED_AT })
        drafts.keep(null, draftOf("Winter Night").copy(venueId = venueId, venueName = "Club Example", clientId = clientId))
        drafts.keep(null, draftOf("").copy(venueName = "Bar Muster", start = null, typedNumber = "2026-020"))
    }
}
