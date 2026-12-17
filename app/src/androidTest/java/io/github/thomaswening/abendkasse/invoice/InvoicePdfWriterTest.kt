package io.github.thomaswening.abendkasse.invoice

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * The file CI pulls from the phone or emulator for the pull request's demo report, in the app's own folder
 * under Android/data. tools/run-invoice-pdf-test.sh names it too.
 */
private const val PDF_FILE_NAME = "invoice.pdf"

/** A4 in PDF points, as Android reports a page's size. */
private const val A4_WIDTH_POINTS = 595
private const val A4_HEIGHT_POINTS = 842

/**
 * The parts of a PDF that differ from one run to the next by design: the creation and modification
 * timestamps and the document ID
 * ([REQ-017](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-017), acceptance).
 */
private val VARYING_PARTS = listOf(
    Regex("""/CreationDate\s*\([^)]*\)"""),
    Regex("""/ModDate\s*\([^)]*\)"""),
    Regex("""/ID\s*\[[^\]]*]"""),
)

private val BASE_FONT = Regex("""/BaseFont\s*/([^\s/>\]]+)""")
/**
 * A font drawn as a Type 3 font: its glyphs are pictures, and it has no font name to check. Skia draws a
 * font this way when it cannot embed it as a font program.
 */
private val TYPE_3_FONT = Regex("""/Subtype\s*/Type3\b""")
private const val TYPE_3_FONT_NAME = "a Type 3 font"
private val FONT_DESCRIPTOR = Regex("""/Type\s*/FontDescriptor\b""")

/** A font program embedded in the PDF: FontFile2 for TrueType, FontFile3 for CFF, FontFile for Type 1. */
private val EMBEDDED_FONT_FILE = Regex("""/FontFile[23]?\s""")
private const val INVOICE_FONT_NAME = "NotoSans"

/**
 * The invoice PDF drawn on a phone or emulator with Android's PdfDocument, which Robolectric cannot run
 * ([REQ-017](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-017),
 * [REQ-018](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-018),
 * [ADR-0002](https://github.com/thomaswening/abendkasse/blob/main/docs/adr/0002-native-android-app-structure-and-build.md), point 5).
 * The PDF is the invented invoice; CI renders the saved file as a picture for the demo report.
 */
@RunWith(AndroidJUnit4::class)
class InvoicePdfWriterTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val writer = InvoicePdfWriter(InvoiceFonts.fromAssets(context.assets))

    /** [REQ-018](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-018) */
    @Test
    fun inventedInvoice_isSavedAsOneA4Page() {
        // Arrange
        val pdfFile = File(context.getExternalFilesDir(null), PDF_FILE_NAME)

        // Act
        pdfFile.outputStream().use { output -> writer.write(INVENTED_INVOICE, output) }

        // Assert
        assertEquals(listOf(A4_WIDTH_POINTS to A4_HEIGHT_POINTS), pageSizes(pdfFile))
    }

    /** [REQ-017](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-017) */
    @Test
    fun invoicePdf_usesOnlyNotoSans() {
        // Act
        val pdf = pdfText(writeInvoice())

        // Assert
        assertEquals(emptyList<String>(), fontsOtherThanNotoSans(pdf))
    }

    /** [REQ-017](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-017) */
    @Test
    fun invoicePdf_embedsEveryFontItUses() {
        // Act
        val pdf = pdfText(writeInvoice())

        // Assert
        assertEquals(FONT_DESCRIPTOR.findAll(pdf).count(), EMBEDDED_FONT_FILE.findAll(pdf).count())
    }

    /** [REQ-017](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-017) */
    @Test
    fun invoicePdf_embedsAtLeastOneFont() {
        // Act
        val pdf = pdfText(writeInvoice())

        // Assert
        assertNotEquals(0, EMBEDDED_FONT_FILE.findAll(pdf).count())
    }

    /** [REQ-017](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-017), acceptance */
    @Test
    fun invoicePdf_isTheSameOnASecondRun_exceptTimestampsAndId() {
        // Arrange
        val firstRun = writeInvoice()

        // Act
        val secondRun = writeInvoice()

        // Assert
        assertEquals(withoutVaryingParts(firstRun), withoutVaryingParts(secondRun))
    }

    private fun writeInvoice(): ByteArray =
        ByteArrayOutputStream().also { output -> writer.write(INVENTED_INVOICE, output) }.toByteArray()

    /**
     * The PDF's bytes as text, one character per byte. The dictionaries that name and embed the fonts are
     * plain text; the compressed streams between them become meaningless characters, which no pattern matches.
     */
    private fun pdfText(pdf: ByteArray): String = pdf.toString(Charsets.ISO_8859_1)

    private fun fontsOtherThanNotoSans(pdf: String): List<String> {
        val otherNamedFonts = BASE_FONT.findAll(pdf).map { match -> match.groupValues[1] }.filterNot { name -> INVOICE_FONT_NAME in name }
        val type3Fonts = TYPE_3_FONT.findAll(pdf).map { TYPE_3_FONT_NAME }
        return (otherNamedFonts + type3Fonts).toList()
    }

    private fun withoutVaryingParts(pdf: ByteArray): String =
        VARYING_PARTS.fold(pdfText(pdf)) { text, pattern -> pattern.replace(text, "") }

    /** The width and height of each page, in points. */
    private fun pageSizes(pdfFile: File): List<Pair<Int, Int>> =
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                (0 until renderer.pageCount).map { index -> renderer.openPage(index).use { page -> page.width to page.height } }
            }
        }
}
