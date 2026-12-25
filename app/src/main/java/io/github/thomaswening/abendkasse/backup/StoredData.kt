package io.github.thomaswening.abendkasse.backup

import android.database.SQLException
import androidx.room.withTransaction
import io.github.thomaswening.abendkasse.database.AbendkasseDatabase
import io.github.thomaswening.abendkasse.profile.ProfileStore
import io.github.thomaswening.abendkasse.saving.OwnCopies
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.time.LocalDate

/** The export file's JSON: indented for a person to read, and with every field written, also an empty one. */
private val EXPORT_JSON = Json {
    prettyPrint = true
    encodeDefaults = true
}

/** Reads only the header of an export file, whatever a later version adds to it. */
private val HEADER_JSON = Json { ignoreUnknownKeys = true }

/** What became of an import. */
internal sealed interface ImportResult {
    /** The file's data is stored; the counter continues from its highest number. */
    data object Imported : ImportResult

    /** Refused, nothing changed: a client, venue, invoice, draft or issued number is stored already. */
    data object DataExists : ImportResult

    /** Nothing changed yet: a profile is stored, and the performer is asked before the file's replaces it. */
    data object ProfileExists : ImportResult

    /** Refused, nothing changed: the file is not an export of abendkasse, or is damaged. */
    data object NotAnExport : ImportResult

    /** Refused, nothing changed: the file comes from a later version of abendkasse. */
    data object NewerVersion : ImportResult
}

/**
 * Everything abendkasse stores on the phone, taken as a whole: exported to one file, imported from one, or deleted
 * ([REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025),
 * [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041),
 * [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042)).
 * abendkasse's own PDF copies, [ownCopies], are never exported or imported, only deleted.
 */
internal class StoredData(
    private val database: AbendkasseDatabase,
    private val profileStore: ProfileStore,
    private val ownCopies: OwnCopies,
) {

    /** True if a client, venue, invoice, draft or issued number is stored, so that an import would be refused. */
    suspend fun holdsData(): Boolean = database.storedData().holdsAny()

    /** The export file, as JSON text, of everything stored, dated [today]. */
    suspend fun export(today: LocalDate): String {
        val file = database.withTransaction {
            ExportFile(
                format = EXPORT_FORMAT,
                version = EXPORT_VERSION,
                exportedOn = today.toString(),
                profile = exportedProfile(profileStore.entries()),
                clients = database.clients().all().map { client -> client.exported() },
                venues = database.venues().all().map { venue -> venue.exported() },
                issuedNumbers = database.invoices().allNumbers().map { number -> number.exported() },
                invoices = database.invoices().allInvoices().map { invoice -> invoice.exported() },
                drafts = database.drafts().all().map { draft -> draft.exported() },
            )
        }
        return EXPORT_JSON.encodeToString(ExportFile.serializer(), file)
    }

    /**
     * Stores the data of the export file [text], all of it or nothing. Refused while a client, venue, invoice,
     * draft or issued number is stored. A stored profile is replaced only if [replacesProfile]; otherwise the result is
     * [ImportResult.ProfileExists] and nothing changes
     * ([REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041)).
     */
    suspend fun import(text: String, replacesProfile: Boolean): ImportResult {
        if (holdsData()) return ImportResult.DataExists
        val header = parsed(text, HEADER_JSON, ExportHeader.serializer())
        if (header?.format != EXPORT_FORMAT) return ImportResult.NotAnExport
        if (header.version > EXPORT_VERSION) return ImportResult.NewerVersion
        val file = parsed(text, EXPORT_JSON, ExportFile.serializer()) ?: return ImportResult.NotAnExport
        if (!replacesProfile && profileStore.entries().isNotEmpty()) return ImportResult.ProfileExists
        return try {
            store(file)
            ImportResult.Imported
        } catch (problem: IllegalArgumentException) {
            ImportResult.NotAnExport
        } catch (problem: SQLException) {
            // An invoice without its client or its issued number: the file was changed by hand.
            ImportResult.NotAnExport
        }
    }

    /**
     * Deletes the profile, the clients, the venues, the invoices with their PDF copies, the drafts and the record of issued numbers
     * ([REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042)).
     */
    suspend fun deleteAll() {
        database.withTransaction {
            database.drafts().deleteAll()
            database.invoices().deleteInvoices()
            database.venues().deleteAll()
            database.clients().deleteAll()
            database.invoices().deleteNumbers()
        }
        ownCopies.deleteAll()
        // Last, because the app shows the setup as soon as the profile is gone.
        profileStore.clear()
    }

    /** The file's rows and profile, in one transaction: a refused profile leaves the database as it was. */
    private suspend fun store(file: ExportFile) {
        // No invoice is stored yet, so a copy still here belongs to none. It would open for an imported one with its number.
        ownCopies.deleteAll()
        database.withTransaction {
            database.clients().insertAll(file.clients.map { client -> client.toRow() })
            database.venues().insertAll(file.venues.map { venue -> venue.toRow() })
            database.invoices().insertNumbers(file.issuedNumbers.map(::issuedNumberRowOf))
            database.invoices().insertInvoices(file.invoices.map { invoice -> invoice.toRow(file) })
            database.drafts().insertAll(file.drafts.map { draft -> draft.toRow(file) })
            profileStore.replaceWith(importedProfile(file.profile))
        }
    }

    private fun <Content> parsed(text: String, json: Json, layout: KSerializer<Content>): Content? = try {
        json.decodeFromString(layout, text)
    } catch (problem: IllegalArgumentException) {
        // Also a SerializationException, which is one: the text is no JSON, or not of the export file's layout.
        null
    }
}
