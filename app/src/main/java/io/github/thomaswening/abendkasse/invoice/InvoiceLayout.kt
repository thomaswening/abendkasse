package io.github.thomaswening.abendkasse.invoice

/** A4, 210 mm × 297 mm. */
internal const val A4_WIDTH_MM = 210f
internal const val A4_HEIGHT_MM = 297f

// Positions in mm from the page's left and top edges, after DIN 5008 form B, as in the share and PDF spike
// (docs/spikes/2026-11-12-share-and-pdf/invoice-pdf.js).
internal const val TEXT_LEFT_MM = 25f
internal const val TEXT_RIGHT_MM = 190f
private const val HEADER_TOP_MM = 18f
private const val HEADER_DETAILS_GAP_MM = 9f
private const val RETURN_ADDRESS_TOP_MM = 50f

/** Where the client's address starts: the address zone of the envelope window, DIN 5008 form B. */
internal const val ADDRESS_TOP_MM = 62.7f
private const val INFO_BLOCK_LEFT_MM = 125f
private const val INFO_BLOCK_TOP_MM = 50f
private const val TITLE_TOP_MM = 103f
private const val SALUTATION_TOP_MM = 115f
private const val TABLE_TOP_MM = 132f
private const val DESCRIPTION_LEFT_MM = 37f
internal const val DESCRIPTION_RIGHT_MM = 160f
private const val CLOSING_GAP_MM = 8f
/** Where the footer starts: the rule above the bank details and the tax number. */
internal const val FOOTER_RULE_MM = 270f
private const val FOOTER_TEXT_GAP_MM = 3f
private val FOOTER_COLUMNS_LEFT_MM = listOf(25f, 80f, 135f)

/** Fold marks at a third and two thirds of the page, and the hole-punch mark at half its height. */
private val FOLD_MARKS_TOP_MM = listOf(105f, 210f)
private const val HOLE_MARK_TOP_MM = 148.5f
private const val FOLD_MARK_LENGTH_MM = 5f
private const val HOLE_MARK_LENGTH_MM = 7f

/** Space between a table row's text and the rule below it, and between that rule and the next row. */
private const val RULE_GAP_MM = 1f
private const val ROW_GAP_MM = 3f

/** The double rule under the total, as in the reference invoice. */
private const val DOUBLE_RULE_GAP_MM = 0.8f

private const val LINE_HEIGHT_FACTOR = 1.25f
private const val POINTS_PER_INCH = 72f
private const val MM_PER_INCH = 25.4f

/** A PDF point is 1/72 inch. */
internal const val POINTS_PER_MM = POINTS_PER_INCH / MM_PER_INCH

private const val RULE_POINTS = 0.5f
private const val THIN_RULE_POINTS = 0.3f

/** The look of one run of text: its size in points and whether it is bold. */
internal enum class TextStyle(val sizePoints: Float, val isBold: Boolean) {
    STAGE_NAME(sizePoints = 18f, isBold = true),
    TITLE(sizePoints = 14f, isBold = true),
    BODY(sizePoints = 10f, isBold = false),
    BODY_BOLD(sizePoints = 10f, isBold = true),
    HEADER_DETAILS(sizePoints = 9f, isBold = false),
    FOOTER(sizePoints = 7.5f, isBold = false),
    RETURN_ADDRESS(sizePoints = 7f, isBold = false),
    ;

    /** The distance from one line of this style to the next. */
    val lineHeightMm: Float
        get() = sizePoints * LINE_HEIGHT_FACTOR / POINTS_PER_MM
}

/** One thing drawn on the invoice page, positioned in mm from the page's left and top edges. */
internal sealed interface PageElement {
    /** A line of text whose box starts at [leftMm] and [topMm]. */
    data class TextRun(val content: String, val leftMm: Float, val topMm: Float, val style: TextStyle) : PageElement

    /** A horizontal line [thicknessPoints] thick. */
    data class Rule(val leftMm: Float, val rightMm: Float, val topMm: Float, val thicknessPoints: Float) : PageElement
}

/** Measures how wide a text is drawn, so that the layout can align it right and wrap it. */
internal fun interface TextMeasurer {
    fun widthMm(content: String, style: TextStyle): Float
}

/**
 * Lays out [invoice] on one A4 page in the reference invoice's layout
 * ([REQ-018](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-018)):
 * the performer's details in the header, the client's address in the envelope window, number and dates, the
 * item table with the total, the tax note and the closing line, and the bank details and tax number in the
 * footer. Returns what to draw, in the order to draw it.
 */
internal fun layOutInvoice(invoice: Invoice, measurer: TextMeasurer): List<PageElement> {
    val page = PageBuilder(measurer)
    page.drawFoldMarks()
    page.drawHeader(invoice.performer)
    page.drawAddressField(invoice)
    page.drawInfoBlock(invoice)
    val tableTopMm = page.drawLetterOpening(invoice)
    val tableEndMm = page.drawItemTable(invoice, tableTopMm)
    page.drawClosing(invoice, tableEndMm + CLOSING_GAP_MM)
    page.drawFooter(invoice.performer)
    return page.elements
}

/** Collects the page's elements while the parts of the invoice are drawn one after another. */
private class PageBuilder(private val measurer: TextMeasurer) {
    val elements = mutableListOf<PageElement>()

    fun drawFoldMarks() {
        FOLD_MARKS_TOP_MM.forEach { topMm -> rule(0f, FOLD_MARK_LENGTH_MM, topMm, THIN_RULE_POINTS) }
        rule(0f, HOLE_MARK_LENGTH_MM, HOLE_MARK_TOP_MM, THIN_RULE_POINTS)
    }

    fun drawHeader(performer: Performer) {
        text(performer.stageName.ifBlank { performer.name }, TEXT_LEFT_MM, HEADER_TOP_MM, TextStyle.STAGE_NAME)
        val contact = joinedNonBlank(performer.email, performer.phone)
        lines(listOf(oneLineAddress(performer), contact), TEXT_LEFT_MM, HEADER_TOP_MM + HEADER_DETAILS_GAP_MM, TextStyle.HEADER_DETAILS)
    }

    fun drawAddressField(invoice: Invoice) {
        val returnAddress = oneLineAddress(invoice.performer)
        text(returnAddress, TEXT_LEFT_MM, RETURN_ADDRESS_TOP_MM, TextStyle.RETURN_ADDRESS)
        val underlineTopMm = RETURN_ADDRESS_TOP_MM + TextStyle.RETURN_ADDRESS.lineHeightMm
        val underlineRightMm = TEXT_LEFT_MM + measurer.widthMm(returnAddress, TextStyle.RETURN_ADDRESS)
        rule(TEXT_LEFT_MM, underlineRightMm, underlineTopMm, THIN_RULE_POINTS)
        val client = invoice.client
        val addressLines = listOf(client.name, client.address.street, cityLine(client.address))
        lines(addressLines, TEXT_LEFT_MM, ADDRESS_TOP_MM, TextStyle.BODY)
    }

    fun drawInfoBlock(invoice: Invoice) {
        val rows = listOf(
            InvoiceTexts.NUMBER_LABEL to invoice.number,
            InvoiceTexts.INVOICE_DATE_LABEL to formatGermanDate(invoice.invoiceDate),
            InvoiceTexts.SERVICE_DATE_LABEL to formatGermanDate(invoice.serviceDate),
        )
        rows.forEachIndexed { index, (label, value) ->
            val topMm = INFO_BLOCK_TOP_MM + index * TextStyle.BODY.lineHeightMm
            text(label, INFO_BLOCK_LEFT_MM, topMm, TextStyle.BODY)
            textRight(value, TEXT_RIGHT_MM, topMm, TextStyle.BODY)
        }
    }

    /**
     * The title and the salutation. A corrected invoice names the one it replaces between them, which moves the letter down
     * by that line. Returns where the item table starts, in mm from the top
     * ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)).
     */
    fun drawLetterOpening(invoice: Invoice): Float {
        val replaced = invoice.replaces
        val title = if (replaced == null) InvoiceTexts.TITLE else InvoiceTexts.CORRECTED_TITLE
        text(title, TEXT_LEFT_MM, TITLE_TOP_MM, TextStyle.TITLE)
        if (replaced != null) {
            text(InvoiceTexts.replacesNote(replaced), TEXT_LEFT_MM, TITLE_TOP_MM + TextStyle.TITLE.lineHeightMm, TextStyle.BODY)
        }
        val noteHeightMm = if (replaced == null) 0f else TextStyle.BODY.lineHeightMm
        val opening = listOf(InvoiceTexts.SALUTATION, "", InvoiceTexts.INTRODUCTION)
        lines(opening, TEXT_LEFT_MM, SALUTATION_TOP_MM + noteHeightMm, TextStyle.BODY)
        return TABLE_TOP_MM + noteHeightMm
    }

    /** Draws the table of the one item and its total from [topMm] on, and returns where it ends, in mm from the top. */
    fun drawItemTable(invoice: Invoice, topMm: Float): Float {
        val lineHeightMm = TextStyle.BODY.lineHeightMm
        text(InvoiceTexts.POSITION_HEADING, TEXT_LEFT_MM, topMm, TextStyle.BODY_BOLD)
        text(InvoiceTexts.DESCRIPTION_HEADING, DESCRIPTION_LEFT_MM, topMm, TextStyle.BODY_BOLD)
        textRight(InvoiceTexts.AMOUNT_HEADING, TEXT_RIGHT_MM, topMm, TextStyle.BODY_BOLD)
        rule(TEXT_LEFT_MM, TEXT_RIGHT_MM, topMm + lineHeightMm + RULE_GAP_MM, RULE_POINTS)

        val rowTopMm = topMm + lineHeightMm + ROW_GAP_MM
        val description = wrap(invoice.itemDescription, DESCRIPTION_RIGHT_MM - DESCRIPTION_LEFT_MM, TextStyle.BODY)
        text("1", TEXT_LEFT_MM, rowTopMm, TextStyle.BODY)
        val rowEndMm = lines(description, DESCRIPTION_LEFT_MM, rowTopMm, TextStyle.BODY)
        textRight(formatEuro(invoice.amounts.netCents), TEXT_RIGHT_MM, rowTopMm, TextStyle.BODY)
        rule(TEXT_LEFT_MM, TEXT_RIGHT_MM, rowEndMm + RULE_GAP_MM, RULE_POINTS)

        // No VAT line: under the small-business rule the fee is the total ([REQ-008](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-008)).
        val totalTopMm = rowEndMm + ROW_GAP_MM
        text(InvoiceTexts.TOTAL_LABEL, DESCRIPTION_LEFT_MM, totalTopMm, TextStyle.BODY_BOLD)
        textRight(formatEuro(invoice.amounts.totalCents), TEXT_RIGHT_MM, totalTopMm, TextStyle.BODY_BOLD)
        val totalEndMm = totalTopMm + lineHeightMm + RULE_GAP_MM
        rule(TEXT_LEFT_MM, TEXT_RIGHT_MM, totalEndMm, RULE_POINTS)
        rule(TEXT_LEFT_MM, TEXT_RIGHT_MM, totalEndMm + DOUBLE_RULE_GAP_MM, RULE_POINTS)
        return totalEndMm + DOUBLE_RULE_GAP_MM
    }

    fun drawClosing(invoice: Invoice, topMm: Float) {
        val paragraphs = listOf(
            InvoiceTexts.taxNote(invoice.amounts.taxCase),
            "",
            InvoiceTexts.PAYMENT_REQUEST,
            InvoiceTexts.THANKS,
            "",
            InvoiceTexts.VALEDICTION,
            "",
            invoice.performer.name,
        )
        val closingLines = paragraphs.flatMap { paragraph -> wrap(paragraph, TEXT_RIGHT_MM - TEXT_LEFT_MM, TextStyle.BODY) }
        lines(closingLines, TEXT_LEFT_MM, topMm, TextStyle.BODY)
    }

    fun drawFooter(performer: Performer) {
        rule(TEXT_LEFT_MM, TEXT_RIGHT_MM, FOOTER_RULE_MM, THIN_RULE_POINTS)
        val bank = performer.bankAccount
        val columns = listOf(
            listOf(namesOf(performer), performer.address.street, cityLine(performer.address)),
            listOf(
                "${InvoiceTexts.accountHolderLabel(bank.holderLabel)} ${bank.holder}",
                "${InvoiceTexts.IBAN_LABEL} ${bank.iban}",
                joinedNonBlank(labelled(InvoiceTexts.BIC_LABEL, bank.bic), bank.bankName),
            ),
            listOf(InvoiceTexts.taxIdentifierLabel(performer.taxIdentifier.kind), performer.taxIdentifier.value),
        )
        columns.zip(FOOTER_COLUMNS_LEFT_MM) { column, leftMm ->
            lines(column, leftMm, FOOTER_RULE_MM + FOOTER_TEXT_GAP_MM, TextStyle.FOOTER)
        }
    }

    private fun text(content: String, leftMm: Float, topMm: Float, style: TextStyle) {
        elements += PageElement.TextRun(content, leftMm, topMm, style)
    }

    private fun textRight(content: String, rightMm: Float, topMm: Float, style: TextStyle) {
        text(content, rightMm - measurer.widthMm(content, style), topMm, style)
    }

    /** Draws [lines] one below the other and returns where the last one ends, in mm from the top. */
    private fun lines(lines: List<String>, leftMm: Float, topMm: Float, style: TextStyle): Float {
        val nonEmptyLines = lines.withIndex().filter { (_, line) -> line.isNotEmpty() }
        nonEmptyLines.forEach { (index, line) -> text(line, leftMm, topMm + index * style.lineHeightMm, style) }
        return topMm + lines.size * style.lineHeightMm
    }

    private fun rule(leftMm: Float, rightMm: Float, topMm: Float, thicknessPoints: Float) {
        elements += PageElement.Rule(leftMm, rightMm, topMm, thicknessPoints)
    }

    /** Breaks [text] at its own line breaks, and at spaces into lines no wider than [maxWidthMm]. An empty line stays one. */
    private fun wrap(text: String, maxWidthMm: Float, style: TextStyle): List<String> =
        text.lines().flatMap { paragraph -> wrapParagraph(paragraph, maxWidthMm, style) }

    private fun wrapParagraph(paragraph: String, maxWidthMm: Float, style: TextStyle): List<String> =
        paragraph.split(' ').fold(listOf<String>()) { wrapped, word ->
            val candidate = wrapped.lastOrNull()?.let { "$it $word" }
            when {
                candidate == null -> listOf(word)
                measurer.widthMm(candidate, style) <= maxWidthMm -> wrapped.dropLast(1) + candidate
                else -> wrapped + word
            }
        }
}

/** `Max Mustermann (DJ Example)`, or the name alone where the profile has no stage name. */
private fun namesOf(performer: Performer): String =
    if (performer.stageName.isBlank()) performer.name else "${performer.name} (${performer.stageName})"

/**
 * The [parts] that are filled in, joined on one line: the optional details of the profile (contact, BIC, bank)
 * leave no separator behind when they are empty. An empty result is a line the page leaves out.
 */
private fun joinedNonBlank(vararg parts: String): String =
    parts.filter { part -> part.isNotBlank() }.joinToString(InvoiceTexts.INLINE_SEPARATOR)

/** `BIC: COBADEFFXXX`, or nothing where the [value] is not filled in. */
private fun labelled(label: String, value: String): String = if (value.isBlank()) "" else "$label $value"

/** `Musterstraße 12 · 20095 Hamburg`, preceded by the performer's name. */
private fun oneLineAddress(performer: Performer): String =
    listOf(performer.name, performer.address.street, cityLine(performer.address)).joinToString(InvoiceTexts.INLINE_SEPARATOR)

private fun cityLine(address: PostalAddress): String = "${address.postalCode} ${address.city}"
