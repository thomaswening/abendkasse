package io.github.thomaswening.abendkasse.saving

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/** What a stream returns instead of a byte once nothing is left to read. */
private const val END_OF_FILE = -1

/**
 * The file at [uri], the place the performer chose in Android's save dialog. The dialog has already created it, empty,
 * unless the performer chose an existing file to overwrite.
 * Another app answers for the place, such as Google Drive, and may fail with any exception, not only an [IOException].
 */
internal class ChosenPlace(private val resolver: ContentResolver, private val uri: Uri) {

    /**
     * Writes [content] to the file; false if the place refused it. The file the dialog created is then deleted again, so
     * that no broken one stays behind. One the performer chose to overwrite stays.
     */
    suspend fun write(content: ByteArray): Boolean = withContext(Dispatchers.IO) {
        val wasEmpty = isEmpty()
        val isWritten = isWritten(content)
        if (!isWritten && wasEmpty) delete()
        isWritten
    }

    /** Deletes the file, if the place allows it. */
    suspend fun delete() {
        withContext(Dispatchers.IO) {
            try {
                DocumentsContract.deleteDocument(resolver, uri)
            } catch (problem: IOException) {
                // Already gone: nothing is left to delete.
            } catch (problem: RuntimeException) {
                // The place does not let apps delete, so the file stays.
            }
        }
    }

    /** Deletes the file if nothing was ever written to it. */
    suspend fun deleteIfEmpty() {
        if (withContext(Dispatchers.IO) { isEmpty() }) delete()
    }

    private fun isWritten(content: ByteArray): Boolean = try {
        resolver.openOutputStream(uri, "wt")?.use { output -> output.write(content) } != null
    } catch (problem: IOException) {
        false
    } catch (problem: RuntimeException) {
        false
    }

    /**
     * Whether the file is certainly empty: the place gives its size as zero, and there is nothing to read in it. A place may
     * give a wrong size, so in any doubt the file counts as one with content.
     */
    private fun isEmpty(): Boolean = try {
        hasSizeZero() && resolver.openInputStream(uri)?.use { input -> input.read() == END_OF_FILE } == true
    } catch (problem: IOException) {
        false
    } catch (problem: RuntimeException) {
        false
    }

    private fun hasSizeZero(): Boolean = resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { row ->
        row.moveToFirst() && !row.isNull(0) && row.getLong(0) == 0L
    } ?: false
}
