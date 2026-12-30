package io.github.thomaswening.abendkasse.saving

import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import io.github.thomaswening.abendkasse.invoice.Invoice
import java.io.IOException

/** A stand-in PDF: the tests check where it goes, not what it shows. */
internal val FAKE_PDF = "%PDF-1.4 invented".toByteArray()

/** A copy that is no whole PDF, which Android refuses to draw. */
internal val DAMAGED_PDF = "%PDF-".toByteArray()

/** The picture the fake preview shows, an empty sheet in the proportions of A4. */
private const val FAKE_PAGE_WIDTH = 210
private const val FAKE_PAGE_HEIGHT = 297

/**
 * [InvoiceDocuments] without Android's PDF classes, which the tests on the computer lack. It remembers what was
 * written where; [isRefusingWrites] plays a place that refuses the file.
 */
internal class FakeDocuments(private val isRefusingWrites: Boolean = false) : InvoiceDocuments {
    val written = mutableMapOf<Uri, ByteArray>()
    val deleted = mutableListOf<Uri>()

    override suspend fun pdfOf(invoice: Invoice): ByteArray = FAKE_PDF

    override suspend fun pageOf(pdf: ByteArray): ImageBitmap {
        if (pdf.contentEquals(DAMAGED_PDF)) throw IOException("This invented PDF is damaged.")
        return ImageBitmap(FAKE_PAGE_WIDTH, FAKE_PAGE_HEIGHT)
    }

    override suspend fun writeTo(uri: Uri, pdf: ByteArray): Boolean {
        if (isRefusingWrites) return false
        written[uri] = pdf
        return true
    }

    override suspend fun deleteAt(uri: Uri) {
        written.remove(uri)
        deleted += uri
    }

    override suspend fun deleteEmptyAt(uri: Uri) {
        if (uri !in written) deleted += uri
    }
}
