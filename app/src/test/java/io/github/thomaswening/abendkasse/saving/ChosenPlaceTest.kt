package io.github.thomaswening.abendkasse.saving

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

private const val AUTHORITY = "invented.documents"
private val CHOSEN_FILE: Uri = Uri.parse("content://$AUTHORITY/document/invoice")
private val CONTENT = "%PDF-1.4 invented".toByteArray()

/**
 * Tests of writing to the place chosen in the save dialog, against an invented app that answers for it
 * ([REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019)).
 */
@RunWith(RobolectricTestRunner::class)
class ChosenPlaceTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val provider: InventedDocuments = Robolectric.setupContentProvider(InventedDocuments::class.java, AUTHORITY)
    private val place = ChosenPlace(RuntimeEnvironment.getApplication().contentResolver, CHOSEN_FILE)

    @Before
    fun createFile() {
        provider.file = folder.newFile("invoice.pdf")
    }

    /** [REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019) */
    @Test
    fun `the content is written to the file`() = runTest {
        // Act
        val isWritten = place.write(CONTENT)

        // Assert
        assertTrue(isWritten)
        assertArrayEquals(CONTENT, provider.file.readBytes())
    }

    /** [REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019) */
    @Test
    fun `a new file the place then refuses is deleted again`() = runTest {
        // Arrange
        provider.refusal = SecurityException("Invented refusal.")

        // Act
        val isWritten = place.write(CONTENT)

        // Assert
        assertFalse(isWritten)
        assertEquals(1, provider.deleteCount)
    }

    /** [REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019) */
    @Test
    fun `a file chosen to be overwritten stays when the place refuses it`() = runTest {
        // Arrange
        provider.file.writeText("An older invoice")
        provider.refusal = IllegalStateException("Invented refusal.")

        // Act
        val isWritten = place.write(CONTENT)

        // Assert
        assertFalse(isWritten)
        assertEquals(0, provider.deleteCount)
    }

    /** [REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019) */
    @Test
    fun `a file of unknown size stays when the place refuses it`() = runTest {
        // Arrange
        provider.knowsSize = false
        provider.refusal = IllegalStateException("Invented refusal.")

        // Act
        place.write(CONTENT)

        // Assert
        assertEquals(0, provider.deleteCount)
    }

    /** [REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019) */
    @Test
    fun `cleaning up deletes an empty file`() = runTest {
        // Act
        place.deleteIfEmpty()

        // Assert
        assertEquals(1, provider.deleteCount)
    }

    /** [REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019) */
    @Test
    fun `cleaning up leaves a file with content alone`() = runTest {
        // Arrange
        provider.file.writeText("An older invoice")

        // Act
        place.deleteIfEmpty()

        // Assert
        assertEquals(0, provider.deleteCount)
    }

    /** [REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019) */
    @Test
    fun `cleaning up leaves a file alone whose place wrongly calls it empty`() = runTest {
        // Arrange
        provider.file.writeText("An older invoice")
        provider.saysEmpty = true

        // Act
        place.deleteIfEmpty()

        // Assert
        assertEquals(0, provider.deleteCount)
    }
}

/** An app that keeps one document in [file], and refuses to have it written while there is a [refusal]. */
internal class InventedDocuments : ContentProvider() {
    lateinit var file: File
    var refusal: RuntimeException? = null
    var knowsSize = true
    var saysEmpty = false
    var deleteCount = 0

    override fun onCreate(): Boolean = true

    override fun query(uri: Uri, columns: Array<String>?, where: String?, values: Array<String>?, order: String?): Cursor =
        MatrixCursor(arrayOf(OpenableColumns.SIZE)).apply { addRow(arrayOf(shownSize())) }

    private fun shownSize(): Long? = if (saysEmpty) 0 else file.length().takeIf { knowsSize }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") refusal?.let { problem -> throw problem }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.parseMode(mode))
    }

    /** Android deletes a document through a call to its provider. */
    override fun call(method: String, argument: String?, extras: Bundle?): Bundle {
        if (method == "android:deleteDocument") deleteCount += 1
        return Bundle()
    }

    override fun getType(uri: Uri): String = PDF_MIME_TYPE
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, where: String?, values: Array<String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, where: String?, arguments: Array<String>?): Int = 0
}
