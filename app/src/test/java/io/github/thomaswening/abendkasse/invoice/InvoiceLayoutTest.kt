package io.github.thomaswening.abendkasse.invoice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Noto Sans's characters are about 0.55 of the text size wide on average. The fake measurer below uses that
 * width for every character, which is close enough to test alignment and wrapping without Android's fonts.
 */
private const val AVERAGE_CHARACTER_WIDTH_EM = 0.55f

private val FAKE_MEASURER = TextMeasurer { content, style ->
    content.length * style.sizePoints * AVERAGE_CHARACTER_WIDTH_EM / POINTS_PER_MM
}

/** The address field of a DIN 5008 form B letter, which a window envelope shows: in mm from the page's edges. */
private const val WINDOW_LEFT_MM = 20f
private const val WINDOW_TOP_MM = 45f
private const val WINDOW_RIGHT_MM = 105f
private const val WINDOW_BOTTOM_MM = 90f

private const val LONG_ITEM_DESCRIPTION =
    "DJ-Tätigkeit am 19.09.2026, erstes Set von 21:00 Uhr bis 23:00 Uhr, zweites Set von 01:00 Uhr bis " +
        "20.09.2026 um 04:00 Uhr, „Example Night mit sehr langem Veranstaltungsnamen“, Club Example, Hamburg"

/** Signs of a detail left out badly: `()`, a separator at either end of a line, or `BIC:` with nothing after it. */
private val EMPTY_PARTS = listOf(Regex("""\(\)"""), Regex("""^\s*·|·\s*$"""), Regex("""BIC:\s*$"""))

/**
 * The content and layout of the invoice page, without Android: what [layOutInvoice] puts where
 * ([REQ-005](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-005),
 * [REQ-008](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-008),
 * [REQ-018](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-018)).
 * The emulator test InvoicePdfTest checks the PDF drawn from it.
 */
class InvoiceLayoutTest {

    /** [REQ-005](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-005) (a) */
    @Test
    fun `the page names the performer with their address`() {
        // Act
        val page = layOutInvoice(PAST_MIDNIGHT_GIG_INVOICE, FAKE_MEASURER)

        // Assert
        assertTrue(pageText(page).contains("Max Mustermann (DJ Example) Musterstraße 12 20095 Hamburg"))
    }

    /** [REQ-005](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-005) (b) */
    @Test
    fun `the page names the client with their address`() {
        // Act
        val page = layOutInvoice(PAST_MIDNIGHT_GIG_INVOICE, FAKE_MEASURER)

        // Assert
        assertTrue(pageText(page).contains("Example Events GmbH Beispielweg 5 50667 Köln"))
    }

    /** [REQ-005](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-005) (c) and (d) */
    @Test
    fun `the info block shows the invoice number and the invoice date`() {
        // Act
        val page = layOutInvoice(PAST_MIDNIGHT_GIG_INVOICE, FAKE_MEASURER)

        // Assert
        assertEquals(listOf("2026-002", "21.09.2026"), valuesBeside(page, InvoiceTexts.NUMBER_LABEL, InvoiceTexts.INVOICE_DATE_LABEL))
    }

    /** [REQ-005](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-005) (e) and (f) */
    @Test
    fun `the item line describes the service with its date`() {
        // Act
        val page = layOutInvoice(PAST_MIDNIGHT_GIG_INVOICE, FAKE_MEASURER)

        // Assert
        assertTrue(pageText(page).contains(PAST_MIDNIGHT_GIG_INVOICE.itemDescription))
    }

    /** [REQ-005](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-005) (g), [REQ-008](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-008) */
    @Test
    fun `the only amounts on the page are the fee and the same fee as the total`() {
        // Act
        val page = layOutInvoice(PAST_MIDNIGHT_GIG_INVOICE, FAKE_MEASURER)

        // Assert
        assertEquals(listOf("250,00 EUR", "250,00 EUR"), euroAmounts(page))
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `an hourly gig's invoice shows the calculated fee as its amounts`() {
        // Act
        val page = layOutInvoice(HOURLY_GIG_INVOICE, FAKE_MEASURER)

        // Assert
        assertEquals(listOf("325,00 EUR", "325,00 EUR"), euroAmounts(page))
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `an hourly gig's invoice does not show the hourly rate`() {
        // Act
        val page = layOutInvoice(HOURLY_GIG_INVOICE, FAKE_MEASURER)

        // Assert
        assertFalse(pageText(page).contains(formatEuro(HOURLY_RATE.rateCents)))
    }

    /** [REQ-008](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-008) */
    @Test
    fun `the total line shows the fee`() {
        // Act
        val page = layOutInvoice(PAST_MIDNIGHT_GIG_INVOICE, FAKE_MEASURER)

        // Assert
        assertEquals(listOf("250,00 EUR"), valuesBeside(page, InvoiceTexts.TOTAL_LABEL))
    }

    /** [REQ-005](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-005) (h), [REQ-008](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-008) */
    @Test
    fun `the page carries the small-business note word for word`() {
        // Act
        val page = layOutInvoice(PAST_MIDNIGHT_GIG_INVOICE, FAKE_MEASURER)

        // Assert
        assertTrue(pageText(page).contains("Gemäß § 19 UStG wird keine Umsatzsteuer berechnet (Steuerbefreiung für Kleinunternehmer)."))
    }

    /** [REQ-005](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-005) (i), [REQ-018](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-018) */
    @Test
    fun `the footer shows the tax number under its label`() {
        // Act
        val page = layOutInvoice(PAST_MIDNIGHT_GIG_INVOICE, FAKE_MEASURER)

        // Assert
        assertEquals(listOf("Steuernummer:", "12/345/67890"), footerTexts(page).takeLast(2))
    }

    /** [REQ-018](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-018) */
    @Test
    fun `the footer shows the bank details`() {
        // Act
        val page = layOutInvoice(PAST_MIDNIGHT_GIG_INVOICE, FAKE_MEASURER)

        // Assert
        assertTrue(footerTexts(page).contains("IBAN: DE89 3704 0044 0532 0130 00"))
    }

    /** [REQ-018](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-018) */
    @Test
    fun `the header shows the performer's stage name in large type`() {
        // Act
        val page = layOutInvoice(PAST_MIDNIGHT_GIG_INVOICE, FAKE_MEASURER)

        // Assert
        assertEquals(TextStyle.STAGE_NAME, runOf(page, "DJ Example").style)
    }

    /** [REQ-018](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-018), [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `without a stage name the header shows the legal name in large type`() {
        // Act
        val page = layOutInvoice(REQUIRED_DETAILS_ONLY_INVOICE, FAKE_MEASURER)

        // Assert
        assertEquals(TextStyle.STAGE_NAME, firstRunOf(page, "Max Mustermann").style)
    }

    /** [REQ-005](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-005) (a), [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `without a stage name the footer names the performer without brackets`() {
        // Act
        val page = layOutInvoice(REQUIRED_DETAILS_ONLY_INVOICE, FAKE_MEASURER)

        // Assert
        assertEquals("Max Mustermann", footerTexts(page).first())
    }

    /** [REQ-018](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-018) */
    @Test
    fun `the bank details label the account holder in the chosen form`() {
        // Arrange
        val bankAccount = PAST_MIDNIGHT_GIG_INVOICE.performer.bankAccount.copy(holderLabel = AccountHolderLabel.FEMININE)
        val invoice = PAST_MIDNIGHT_GIG_INVOICE.copy(performer = PAST_MIDNIGHT_GIG_INVOICE.performer.copy(bankAccount = bankAccount))

        // Act
        val page = layOutInvoice(invoice, FAKE_MEASURER)

        // Assert
        assertTrue("Kontoinhaberin: Max Mustermann" in footerTexts(page))
    }

    /** [REQ-009](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-009), [REQ-018](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-018) */
    @Test
    fun `the neutral account holder label uses the gender asterisk`() {
        // Arrange
        val bankAccount = PAST_MIDNIGHT_GIG_INVOICE.performer.bankAccount.copy(holderLabel = AccountHolderLabel.NEUTRAL)
        val invoice = PAST_MIDNIGHT_GIG_INVOICE.copy(performer = PAST_MIDNIGHT_GIG_INVOICE.performer.copy(bankAccount = bankAccount))

        // Act
        val page = layOutInvoice(invoice, FAKE_MEASURER)

        // Assert
        assertTrue("Kontoinhaber*in: Max Mustermann" in footerTexts(page))
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `without contact, BIC and bank no empty separators or labels are drawn`() {
        // Act
        val page = layOutInvoice(REQUIRED_DETAILS_ONLY_INVOICE, FAKE_MEASURER)

        // Assert
        assertEquals(emptyList<String>(), runsWithEmptyParts(page))
    }

    /** [REQ-018](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-018) */
    @Test
    fun `the footer shows BIC and bank on one line`() {
        // Act
        val page = layOutInvoice(PAST_MIDNIGHT_GIG_INVOICE, FAKE_MEASURER)

        // Assert
        assertTrue(footerTexts(page).contains("BIC: COBADEFFXXX · Beispielbank"))
    }

    /** [REQ-018](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-018) */
    @Test
    fun `the client's address sits in the window of a DIN 5008 envelope`() {
        // Act
        val page = layOutInvoice(PAST_MIDNIGHT_GIG_INVOICE, FAKE_MEASURER)

        // Assert
        assertEquals(emptyList<PageElement.TextRun>(), clientAddressOutsideWindow(page))
    }

    /** [REQ-018](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-018) */
    @Test
    fun `everything fits on one A4 page`() {
        // Act
        val page = layOutInvoice(PAST_MIDNIGHT_GIG_INVOICE, FAKE_MEASURER)

        // Assert
        assertEquals(emptyList<PageElement>(), elementsOutsidePage(page))
    }

    @Test
    fun `a long item line wraps inside the description column`() {
        // Arrange
        val invoice = PAST_MIDNIGHT_GIG_INVOICE.copy(itemDescription = LONG_ITEM_DESCRIPTION)

        // Act
        val page = layOutInvoice(invoice, FAKE_MEASURER)

        // Assert
        assertEquals(emptyList<PageElement.TextRun>(), runsPastDescriptionColumn(page))
    }

    @Test
    fun `a wrapped item line keeps every word`() {
        // Arrange
        val invoice = PAST_MIDNIGHT_GIG_INVOICE.copy(itemDescription = LONG_ITEM_DESCRIPTION)

        // Act
        val page = layOutInvoice(invoice, FAKE_MEASURER)

        // Assert
        assertTrue(pageText(page).contains(LONG_ITEM_DESCRIPTION))
    }

    private fun textRuns(page: List<PageElement>): List<PageElement.TextRun> =
        page.filterIsInstance<PageElement.TextRun>()

    /** The page's text runs in drawing order, joined by spaces, so that wrapped lines read as one text. */
    private fun pageText(page: List<PageElement>): String =
        textRuns(page).joinToString(" ") { run -> run.content }

    private fun runOf(page: List<PageElement>, content: String): PageElement.TextRun =
        textRuns(page).single { run -> run.content == content }

    /** The text drawn on the same line as each of [labels], to its right. */
    private fun valuesBeside(page: List<PageElement>, vararg labels: String): List<String> =
        labels.map { label ->
            val labelRun = runOf(page, label)
            textRuns(page).single { run -> run.topMm == labelRun.topMm && run.leftMm > labelRun.leftMm }.content
        }

    private fun euroAmounts(page: List<PageElement>): List<String> =
        textRuns(page).map { run -> run.content }.filter { content -> content.endsWith(" EUR") }

    private fun footerTexts(page: List<PageElement>): List<String> =
        textRuns(page).filter { run -> run.topMm > FOOTER_RULE_MM }.map { run -> run.content }

    private fun firstRunOf(page: List<PageElement>, content: String): PageElement.TextRun =
        textRuns(page).first { run -> run.content == content }

    /** Texts with brackets around nothing, a separator at either end, or a label without its value. */
    private fun runsWithEmptyParts(page: List<PageElement>): List<String> =
        textRuns(page).map { run -> run.content }.filter { content -> EMPTY_PARTS.any { pattern -> pattern.containsMatchIn(content) } }

    private fun clientAddressOutsideWindow(page: List<PageElement>): List<PageElement.TextRun> {
        val address = PAST_MIDNIGHT_GIG_INVOICE.client.address
        val addressLines = listOf(PAST_MIDNIGHT_GIG_INVOICE.client.name, address.street, "${address.postalCode} ${address.city}")
        return addressLines.map { line -> runOf(page, line) }.filterNot { run -> isInWindow(run) }
    }

    private fun isInWindow(run: PageElement.TextRun): Boolean =
        run.leftMm >= WINDOW_LEFT_MM &&
            run.leftMm + FAKE_MEASURER.widthMm(run.content, run.style) <= WINDOW_RIGHT_MM &&
            run.topMm >= WINDOW_TOP_MM &&
            run.topMm + run.style.lineHeightMm <= WINDOW_BOTTOM_MM

    private fun elementsOutsidePage(page: List<PageElement>): List<PageElement> =
        page.filterNot { element -> isOnPage(element) }

    private fun isOnPage(element: PageElement): Boolean = when (element) {
        is PageElement.TextRun ->
            element.leftMm >= 0f &&
                element.leftMm + FAKE_MEASURER.widthMm(element.content, element.style) <= A4_WIDTH_MM &&
                element.topMm >= 0f &&
                element.topMm + element.style.lineHeightMm <= A4_HEIGHT_MM
        is PageElement.Rule -> element.leftMm >= 0f && element.rightMm <= A4_WIDTH_MM && element.topMm <= A4_HEIGHT_MM
    }

    /** The lines of the long item text that end right of the description column. The position number is no line of it. */
    private fun runsPastDescriptionColumn(page: List<PageElement>): List<PageElement.TextRun> =
        textRuns(page)
            .filter { run -> run.content in LONG_ITEM_DESCRIPTION && run.content != "1" }
            .filter { run -> run.leftMm < DESCRIPTION_RIGHT_MM } // the service date in the info block repeats a part of it
            .filter { run -> run.leftMm + FAKE_MEASURER.widthMm(run.content, run.style) > DESCRIPTION_RIGHT_MM }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a corrected invoice names the one it replaces below its title`() {
        // Act
        val page = layOutInvoice(CORRECTED_GIG_INVOICE, FAKE_MEASURER)

        // Assert
        assertTrue(pageText(page).contains("Berichtigte Rechnung Ersetzt die Rechnung 2026-002 vom 21.09.2026."))
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `an empty line separates the line about the replaced invoice from the salutation`() {
        // Act
        val page = layOutInvoice(CORRECTED_GIG_INVOICE, FAKE_MEASURER)

        // Assert
        val note = runOf(page, "Ersetzt die Rechnung 2026-002 vom 21.09.2026.")
        val salutation = runOf(page, InvoiceTexts.SALUTATION)
        assertTrue(note.topMm + 2 * note.style.lineHeightMm <= salutation.topMm)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `an invoice that replaces none has the usual title and no line about it`() {
        // Act
        val page = layOutInvoice(PAST_MIDNIGHT_GIG_INVOICE, FAKE_MEASURER)

        // Assert
        assertEquals("Rechnung", runOf(page, InvoiceTexts.TITLE).content)
        assertFalse(pageText(page).contains("Ersetzt"))
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `a corrected invoice with a long item line ends above the footer`() {
        // Act
        val page = layOutInvoice(CORRECTED_GIG_INVOICE.copy(itemDescription = LONG_ITEM_DESCRIPTION), FAKE_MEASURER)

        // Assert
        val signature = runOf(page, INVENTED_PERFORMER.name)
        assertTrue(signature.topMm + signature.style.lineHeightMm <= FOOTER_RULE_MM)
    }

    /** [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `a line break typed into the item line starts a new line on the page`() {
        // Arrange
        val invoice = PAST_MIDNIGHT_GIG_INVOICE.copy(itemDescription = "Set eins, Club Example\nSet zwei, Bar Example")

        // Act
        val page = layOutInvoice(invoice, FAKE_MEASURER)

        // Assert
        val first = runOf(page, "Set eins, Club Example")
        val second = runOf(page, "Set zwei, Bar Example")
        assertEquals(first.topMm + first.style.lineHeightMm, second.topMm)
    }
}
