package io.github.thomaswening.abendkasse.saving

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** The folder in the app's own files that holds the copies; the backup rules leave it out. */
internal const val OWN_COPIES_FOLDER = "invoices"

/**
 * abendkasse's own copy of every PDF it generated, one file per invoice number in [directory]
 * ([REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019)).
 * The email attaches it ([REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022)).
 * The list opens and re-sends an invoice from it ([REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033)).
 * It is not an archive: it is lost with the app's data
 * ([REQ-021](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-021)).
 */
internal class OwnCopies(private val directory: File) {

    /** The copy of the invoice [number], such as `2026-003.pdf`. */
    fun fileOf(number: String): File = directory.resolve("$number.pdf")

    /** Keeps [pdf] as the copy of [number], replacing an older one; false if the phone refused to write it. */
    suspend fun keep(number: String, pdf: ByteArray): Boolean = withContext(Dispatchers.IO) {
        try {
            directory.mkdirs()
            fileOf(number).writeBytes(pdf)
            true
        } catch (problem: IOException) {
            false
        }
    }

    /** The copy of [number], or null if it is missing or cannot be read. */
    suspend fun read(number: String): ByteArray? = withContext(Dispatchers.IO) {
        try {
            fileOf(number).takeIf { file -> file.exists() }?.readBytes()
        } catch (problem: IOException) {
            null
        }
    }

    /** Deletes the copy of [number], if there is one. */
    suspend fun delete(number: String) {
        withContext(Dispatchers.IO) { fileOf(number).delete() }
    }

    /** Deletes every copy ([REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042)). */
    suspend fun deleteAll() {
        withContext(Dispatchers.IO) { directory.deleteRecursively() }
    }
}
