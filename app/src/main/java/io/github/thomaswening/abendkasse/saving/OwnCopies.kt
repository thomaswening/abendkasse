package io.github.thomaswening.abendkasse.saving

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.ConcurrentHashMap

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

    /** The numbers whose copy is being replaced right now. Their prepared PDF is not left over from a save cut off. */
    private val beingReplaced = ConcurrentHashMap.newKeySet<String>()

    /** Runs [save], from [prepare] to [keepPrepared], while [read] leaves the prepared PDF of [number] alone. */
    suspend fun <Result> whileReplacing(number: String, save: suspend () -> Result): Result {
        beingReplaced += number
        return try {
            save()
        } finally {
            beingReplaced -= number
        }
    }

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

    /**
     * Writes [pdf] next to the copy of [number], which stays as it is until [keepPrepared]; false if the phone refused to
     * write it. A save that is cut off in between leaves both files behind, which [read] sorts out
     * ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)).
     */
    suspend fun prepare(number: String, pdf: ByteArray): Boolean = keep(preparedNameOf(number), pdf)

    /**
     * Makes the prepared PDF the copy of [number], in place of an older one. If the phone refuses, there is no copy: a
     * missing one is drawn again from the stored invoice, an outdated one would open as if it were right.
     */
    suspend fun keepPrepared(number: String) {
        withContext(Dispatchers.IO) {
            try {
                Files.move(fileOf(preparedNameOf(number)).toPath(), fileOf(number).toPath(), StandardCopyOption.REPLACE_EXISTING)
            } catch (problem: IOException) {
                fileOf(number).delete()
            }
        }
    }

    /** Drops the PDF prepared for [number]; its copy, if there is one, stays. */
    suspend fun dropPrepared(number: String) = delete(preparedNameOf(number))

    private fun preparedNameOf(number: String): String = "$number-prepared"

    /**
     * The copy of [number], or null if it is missing, cannot be read or may be outdated. A prepared PDF still there means that
     * a save was cut off, before or after the correction was stored. Neither file is then sure to match the stored invoice, so
     * both are deleted and the copy is drawn again.
     */
    suspend fun read(number: String): ByteArray? = withContext(Dispatchers.IO) {
        if (number !in beingReplaced && fileOf(preparedNameOf(number)).delete()) fileOf(number).delete()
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
