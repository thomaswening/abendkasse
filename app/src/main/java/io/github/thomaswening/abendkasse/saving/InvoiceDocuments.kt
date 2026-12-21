package io.github.thomaswening.abendkasse.saving

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.github.thomaswening.abendkasse.invoice.Invoice
import io.github.thomaswening.abendkasse.invoice.InvoicePdfWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/** The type of an invoice file, which Android's save dialog shows. */
internal const val PDF_MIME_TYPE = "application/pdf"

/** How many pixels the preview draws per PDF point: sharp enough to zoom in on a phone. */
private const val PREVIEW_PIXELS_PER_POINT = 3

/** The scratch file the preview reads the PDF from, in the app's cache. */
private const val PREVIEW_FILE = "preview.pdf"

/** The first page of every invoice; the first release has only one. */
private const val FIRST_PAGE = 0

/** What the save flow does with files: the PDF, its picture for the preview, and the place the performer chose. */
internal interface InvoiceDocuments {
    /** The PDF of [invoice] ([REQ-017](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-017)). */
    suspend fun pdfOf(invoice: Invoice): ByteArray

    /** The first page of [pdf] as a picture ([REQ-047](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-047)). */
    suspend fun pageOf(pdf: ByteArray): ImageBitmap

    /** Writes [pdf] to [uri], the place chosen in the save dialog; false if that place refused it. */
    suspend fun writeTo(uri: Uri, pdf: ByteArray): Boolean

    /** Deletes the file at [uri] again, if the place allows it. */
    suspend fun deleteAt(uri: Uri)
}

/** [InvoiceDocuments] on the phone: [writer] draws the PDF, Android's PdfRenderer the preview. */
internal class PhoneDocuments(private val context: Context, private val writer: InvoicePdfWriter) : InvoiceDocuments {

    override suspend fun pdfOf(invoice: Invoice): ByteArray = withContext(Dispatchers.Default) {
        ByteArrayOutputStream().also { output -> writer.write(invoice, output) }.toByteArray()
    }

    override suspend fun pageOf(pdf: ByteArray): ImageBitmap = withContext(Dispatchers.IO) {
        val file = File(context.cacheDir, PREVIEW_FILE).apply { writeBytes(pdf) }
        try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    renderer.openPage(FIRST_PAGE).use { page ->
                        val bitmap = Bitmap.createBitmap(
                            page.width * PREVIEW_PIXELS_PER_POINT,
                            page.height * PREVIEW_PIXELS_PER_POINT,
                            Bitmap.Config.ARGB_8888,
                        )
                        // A PDF page has no background of its own: without white, the paper would be see-through.
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap.asImageBitmap()
                    }
                }
            }
        } finally {
            file.delete()
        }
    }

    override suspend fun writeTo(uri: Uri, pdf: ByteArray): Boolean = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openOutputStream(uri, "wt") ?: return@withContext false
            stream.use { output -> output.write(pdf) }
            true
        } catch (problem: IOException) {
            false
        }
    }

    override suspend fun deleteAt(uri: Uri) {
        withContext(Dispatchers.IO) {
            try {
                DocumentsContract.deleteDocument(context.contentResolver, uri)
            } catch (problem: FileNotFoundException) {
                // Already gone: nothing is left to delete.
            } catch (problem: UnsupportedOperationException) {
                // The place does not let apps delete; the file stays, without a number in the list.
            }
        }
    }
}
