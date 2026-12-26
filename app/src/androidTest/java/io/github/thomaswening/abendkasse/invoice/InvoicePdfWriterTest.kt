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

/*
 * The files CI pulls from the phone or emulator for the pull request's demo report, in the app's own folder
 * under Android/data. tools/run-invoice-pdf-test.sh names them too.
 */
private const val EVENING_GIG_PDF = "evening-gig.pdf"
private const val PAST_MIDNIGHT_GIG_PDF = "past-midnight-gig.pdf"
private const val HOURLY_GIG_PDF = "hourly-gig.pdf"
private const val CLOCKS_FORWARD_GIG_PDF = "clocks-forward-gig.pdf"
private const val REQUIRED_DETAILS_ONLY_PDF = "required-details-only.pdf"
private const val CORRECTED_GIG_PDF = "corrected-gig.pdf"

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
 * The PDFs are the invoices of four invented gigs, one of them corrected, and of a profile with only the required details; CI renders the saved files as pictures for the demo report.
 */
@RunWith(AndroidJUnit4::class)
class InvoicePdfWriterTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val writer = InvoicePdfWriter(InvoiceFonts.fromAssets(context.assets))

    /**
     * [REQ-018](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-018),
     * [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006)
     */
    @Test
    fun eveningGigInvoice_isSavedAsOneA4Page() {
        // Act
        val pdfFile = savePdf(EVENING_GIG_INVOICE, EVENING_GIG_PDF)

        // Assert
        assertEquals(listOf(A4_WIDTH_POINTS to A4_HEIGHT_POINTS), pageSizes(pdfFile))
    }

    /**
     * [REQ-018](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-018),
     * [REQ-007](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-007)
     */
    @Test
    fun pastMidnightGigInvoice_isSavedAsOneA4Page() {
        // Act
        val pdfFile = savePdf(PAST_MIDNIGHT_GIG_INVOICE, PAST_MIDNIGHT_GIG_PDF)

        // Assert
        assertEquals(listOf(A4_WIDTH_POINTS to A4_HEIGHT_POINTS), pageSizes(pdfFile))
    }

    /**
     * [REQ-018](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-018),
     * [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)
     */
    @Test
    fun hourlyGigInvoice_isSavedAsOneA4Page() {
        // Act
        val pdfFile = savePdf(HOURLY_GIG_INVOICE, HOURLY_GIG_PDF)

        // Assert
        assertEquals(listOf(A4_WIDTH_POINTS to A4_HEIGHT_POINTS), pageSizes(pdfFile))
    }

    /**
     * [REQ-018](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-018),
     * [REQ-007](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-007),
     * [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)
     */
    @Test
    fun clocksForwardGigInvoice_isSavedAsOneA4Page() {
        // Act
        val pdfFile = savePdf(CLOCKS_FORWARD_GIG_INVOICE, CLOCKS_FORWARD_GIG_PDF)

        // Assert
        assertEquals(listOf(A4_WIDTH_POINTS to A4_HEIGHT_POINTS), pageSizes(pdfFile))
    }

    /**
     * [REQ-018](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-018),
     * [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046)
     */
    @Test
    fun requiredDetailsOnlyInvoice_isSavedAsOneA4Page() {
        // Act
        val pdfFile = savePdf(REQUIRED_DETAILS_ONLY_INVOICE, REQUIRED_DETAILS_ONLY_PDF)

        // Assert
        assertEquals(listOf(A4_WIDTH_POINTS to A4_HEIGHT_POINTS), pageSizes(pdfFile))
    }

    /** [REQ-018](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-018), [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun correctedInvoice_isSavedAsOneA4Page() {
        // Act
        val pdfFile = savePdf(CORRECTED_GIG_INVOICE, CORRECTED_GIG_PDF)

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
        ByteArrayOutputStream().also { output -> writer.write(PAST_MIDNIGHT_GIG_INVOICE, output) }.toByteArray()

    /** Writes [invoice] into the file [fileName] in the app's own folder, where the script pulls it from. */
    private fun savePdf(invoice: Invoice, fileName: String): File =
        File(context.getExternalFilesDir(null), fileName).also { pdfFile ->
            pdfFile.outputStream().use { output -> writer.write(invoice, output) }
        }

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
