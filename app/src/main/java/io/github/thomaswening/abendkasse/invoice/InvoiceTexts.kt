package io.github.thomaswening.abendkasse.invoice

/**
 * The fixed wording of the invoice, kept in one place
 * ([REQ-009](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-009)).
 * The invoice is German only in the first release
 * ([REQ-004](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-004)),
 * so these texts are not in strings.xml, which follows the phone's language.
 */
internal object InvoiceTexts {
    const val TITLE = "Rechnung"

    /** The title of an invoice that replaces another ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)). Decided by Thomas, 26 December 2026. */
    const val CORRECTED_TITLE = "Berichtigte Rechnung"

    /** `Ersetzt die Rechnung 2026-014 vom 21.12.2026.`, below [CORRECTED_TITLE]. */
    fun replacesNote(replaced: InvoiceReference): String =
        "Ersetzt die Rechnung ${replaced.number} vom ${formatGermanDate(replaced.invoiceDate)}."

    const val NUMBER_LABEL = "Rechnungsnummer:"
    const val INVOICE_DATE_LABEL = "Rechnungsdatum:"
    const val SERVICE_DATE_LABEL = "Leistungsdatum:"

    const val SALUTATION = "Guten Tag,"
    const val INTRODUCTION = "für meine Leistung stelle ich Ihnen in Rechnung:"

    const val POSITION_HEADING = "Pos."
    const val DESCRIPTION_HEADING = "Beschreibung"
    const val AMOUNT_HEADING = "Betrag"
    const val TOTAL_LABEL = "Gesamtbetrag"

    /**
     * The note of [REQ-008](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-008),
     * word for word.
     */
    const val SMALL_BUSINESS_NOTE =
        "Gemäß § 19 UStG wird keine Umsatzsteuer berechnet (Steuerbefreiung für Kleinunternehmer)."

    const val PAYMENT_REQUEST = "Bitte überweisen Sie den Betrag innerhalb von 14 Tagen auf das unten genannte Konto."
    const val THANKS = "Vielen Dank für die gute Zusammenarbeit!"
    const val VALEDICTION = "Mit freundlichen Grüßen"

    /** The label before the account holder, in the form the performer chose. */
    fun accountHolderLabel(label: AccountHolderLabel): String = when (label) {
        AccountHolderLabel.NEUTRAL -> "Kontoinhaber*in:"
        AccountHolderLabel.FEMININE -> "Kontoinhaberin:"
        AccountHolderLabel.MASCULINE -> "Kontoinhaber:"
    }

    const val IBAN_LABEL = "IBAN:"
    const val BIC_LABEL = "BIC:"

    /** Follows a time of day in the item line, `23:00 Uhr`. */
    const val CLOCK_SUFFIX = "Uhr"

    /** Joins the day a gig past midnight ends to its end time, `20.09.2026 um 01:00 Uhr`. */
    const val DATE_TIME_JOINER = "um"

    /**
     * Marks a time in winter time (mitteleuropäische Zeit, § 4 EinhZeitG) on a gig through a change of the clocks.
     * Decided by Thomas, 17 December 2026.
     */
    const val STANDARD_TIME_LABEL = "MEZ"

    /** Marks a time in summer time (mitteleuropäische Sommerzeit, § 4 EinhZeitG), as [STANDARD_TIME_LABEL]. */
    const val SUMMER_TIME_LABEL = "MESZ"

    /** Separates the parts of an address or a contact written on one line. */
    const val INLINE_SEPARATOR = " · "

    /** The label the footer prints above the performer's tax number of this [kind]. */
    fun taxIdentifierLabel(kind: TaxIdentifierKind): String = when (kind) {
        TaxIdentifierKind.TAX_NUMBER -> "Steuernummer:"
        TaxIdentifierKind.VAT_ID -> "USt-IdNr.:"
        TaxIdentifierKind.SMALL_BUSINESS_ID -> "Kleinunternehmer-Identifikationsnummer:"
    }

    /** The note that names the tax case on the invoice. */
    fun taxNote(taxCase: TaxCase): String = when (taxCase) {
        TaxCase.SMALL_BUSINESS -> SMALL_BUSINESS_NOTE
    }
}
