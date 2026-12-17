package io.github.thomaswening.abendkasse.invoice

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The file CI pulls from the phone or emulator for the pull request's demo report, in the app's own
 * folder under Android/data.
 */
private const val PDF_FILE_NAME = "placeholder-invoice.pdf"

/** An A4 page in PDF points (1/72 inch): 210 mm × 297 mm. */
private const val A4_WIDTH_POINTS = 595
private const val A4_HEIGHT_POINTS = 842

private const val MARGIN_POINTS = 56f
private const val LINE_HEIGHT_POINTS = 20f
private const val TEXT_SIZE_POINTS = 12f

/** Every file that is a PDF starts with these bytes. */
private const val PDF_SIGNATURE = "%PDF-"

/** Invented data only ([REQ-024](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-024)). */
private val PLACEHOLDER_LINES = listOf(
    "Platzhalter: die echte Rechnung kommt in Phase 1.",
    "Rechnung Nr. 2026-001 vom 19.09.2026",
    "DJ Beispiel, Musterstraße 1, 12345 Musterstadt",
    "An: Musterclub GmbH, Clubweg 2, 54321 Beispielstadt",
    "DJ-Set am 18.09.2026, 22:00 bis 02:00 Uhr: 50,00 EUR",
)

/**
 * A stand-in for the invoice PDF test of Phase 1 (docs/roadmap.md, slice 0.1). It draws invented text
 * on an A4 page with Android's PdfDocument and saves the PDF, so that CI can attach it to a pull request.
 * It runs on a phone or an emulator, because PdfDocument draws with Android's native code, which
 * Robolectric does not have.
 */
@RunWith(AndroidJUnit4::class)
class PlaceholderInvoicePdfTest {

    @Test
    fun placeholderInvoice_isSavedAsPdf() {
        // Arrange
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val pdfFile = File(context.getExternalFilesDir(null), PDF_FILE_NAME)

        // Act
        writePlaceholderPdf(pdfFile)

        // Assert
        assertEquals(PDF_SIGNATURE, pdfFile.readBytes().decodeToString(0, PDF_SIGNATURE.length))
    }

    private fun writePlaceholderPdf(pdfFile: File) {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH_POINTS, A4_HEIGHT_POINTS, 1).create()
        val page = document.startPage(pageInfo)
        drawPlaceholderPage(page.canvas)
        document.finishPage(page)
        pdfFile.outputStream().use(document::writeTo)
        document.close()
    }

    private fun drawPlaceholderPage(canvas: Canvas) {
        canvas.drawColor(Color.WHITE)
        val paint = Paint().apply {
            color = Color.BLACK
            textSize = TEXT_SIZE_POINTS
            isAntiAlias = true
        }
        PLACEHOLDER_LINES.forEachIndexed { index, line ->
            canvas.drawText(line, MARGIN_POINTS, MARGIN_POINTS + index * LINE_HEIGHT_POINTS, paint)
        }
    }
}
