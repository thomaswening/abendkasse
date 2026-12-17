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
    const val NUMBER_LABEL = "Rechnungsnummer:"
    const val INVOICE_DATE_LABEL = "Rechnungsdatum:"
    const val SERVICE_DATE_LABEL = "Leistungsdatum:"

    const val SALUTATION = "Sehr geehrte Damen und Herren,"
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

    const val ACCOUNT_HOLDER_LABEL = "Kontoinhaber:"
    const val IBAN_LABEL = "IBAN:"
    const val BIC_LABEL = "BIC:"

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
