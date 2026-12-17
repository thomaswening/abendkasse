package io.github.thomaswening.abendkasse.invoice

import android.content.res.AssetManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.OutputStream
import kotlin.math.roundToInt

/** Noto Sans from the share and PDF spike, shipped in app/src/main/assets/fonts with its licence, OFL.txt. */
private const val REGULAR_FONT_ASSET = "fonts/NotoSans-Regular.ttf"
private const val BOLD_FONT_ASSET = "fonts/NotoSans-Bold.ttf"

private val A4_WIDTH_POINTS = (A4_WIDTH_MM * POINTS_PER_MM).roundToInt()
private val A4_HEIGHT_POINTS = (A4_HEIGHT_MM * POINTS_PER_MM).roundToInt()
private const val FIRST_PAGE_NUMBER = 1

/** The two cuts of Noto Sans that the invoice is drawn in. */
internal data class InvoiceFonts(val regular: Typeface, val bold: Typeface) {
    companion object {
        /** Loads the fonts the app ships in its assets. */
        fun fromAssets(assets: AssetManager): InvoiceFonts =
            InvoiceFonts(
                regular = Typeface.createFromAsset(assets, REGULAR_FONT_ASSET),
                bold = Typeface.createFromAsset(assets, BOLD_FONT_ASSET),
            )
    }
}

/**
 * Draws the invoice PDF on the phone with Android's PdfDocument, which embeds the fonts it draws with
 * ([REQ-017](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-017),
 * [ADR-0002](https://github.com/thomaswening/abendkasse/blob/main/docs/adr/0002-native-android-app-structure-and-build.md), point 5).
 */
internal class InvoicePdfWriter(private val fonts: InvoiceFonts) {
    private val textPaints = TextStyle.entries.associateWith(::textPaint)

    /** Writes [invoice] as a one-page A4 PDF to [output], which stays open. */
    fun write(invoice: Invoice, output: OutputStream) {
        val document = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH_POINTS, A4_HEIGHT_POINTS, FIRST_PAGE_NUMBER).create()
            val page = document.startPage(pageInfo)
            layOutInvoice(invoice, ::measureWidthMm).forEach { element -> draw(element, page.canvas) }
            document.finishPage(page)
            document.writeTo(output)
        } finally {
            document.close()
        }
    }

    private fun measureWidthMm(content: String, style: TextStyle): Float =
        textPaints.getValue(style).measureText(content) / POINTS_PER_MM

    private fun draw(element: PageElement, canvas: Canvas) = when (element) {
        is PageElement.TextRun -> drawText(element, canvas)
        is PageElement.Rule -> drawRule(element, canvas)
    }

    private fun drawText(run: PageElement.TextRun, canvas: Canvas) {
        // The baseline sits one text size below the top of the text's box, as in the spike's layout.
        val baselinePoints = run.topMm * POINTS_PER_MM + run.style.sizePoints
        canvas.drawText(run.content, run.leftMm * POINTS_PER_MM, baselinePoints, textPaints.getValue(run.style))
    }

    private fun drawRule(rule: PageElement.Rule, canvas: Canvas) {
        val paint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = rule.thicknessPoints
        }
        val topPoints = rule.topMm * POINTS_PER_MM
        canvas.drawLine(rule.leftMm * POINTS_PER_MM, topPoints, rule.rightMm * POINTS_PER_MM, topPoints, paint)
    }

    private fun textPaint(style: TextStyle): Paint = Paint().apply {
        color = Color.BLACK
        typeface = if (style.isBold) fonts.bold else fonts.regular
        textSize = style.sizePoints
        isAntiAlias = true
    }
}
