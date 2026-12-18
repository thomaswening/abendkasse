package io.github.thomaswening.abendkasse.profile

import io.github.thomaswening.abendkasse.invoice.TaxIdentifierKind

/**
 * The form checks of the setup ([REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046)).
 * Decided by Thomas, 18 December 2026.
 */

/** A German postal code: five digits. */
private val POSTAL_CODE_SHAPE = Regex("""[0-9]{5}""")

/** A tax number's digits: 10 or 11 in a federal state's own form, 13 in the federal form used by ELSTER. */
private val TAX_NUMBER_DIGIT_COUNTS = 10..13

/** What a tax number may hold besides its digits: the slashes and spaces of the federal states' forms. */
private val TAX_NUMBER_SEPARATORS = setOf('/', ' ')

/** `DE` and nine digits, the last of them the check digit. */
private val VAT_ID_SHAPE = Regex("""DE([0-9]{8})([0-9])""")

/** `DE`, nine digits, a hyphen and five digits: `DE123456789-00001`. */
private val SMALL_BUSINESS_ID_SHAPE = Regex("""DE[0-9]{9}-[0-9]{5}""")

/** The German VAT ID's check digit follows ISO 7064, MOD 11,10. */
private const val CHECK_MODULUS = 11
private const val DIGIT_MODULUS = 10

/** Whether [text] is a German postal code. Spaces around it are allowed. */
internal fun isValidPostalCode(text: String): Boolean = POSTAL_CODE_SHAPE.matches(text.trim())

/** Whether [text] has the form of a number of [kind]. Spaces and small letters are allowed. */
internal fun isValidTaxIdentifier(kind: TaxIdentifierKind, text: String): Boolean = when (kind) {
    TaxIdentifierKind.TAX_NUMBER -> isValidTaxNumber(text.trim())
    TaxIdentifierKind.VAT_ID -> isValidVatId(compactIdentifier(text))
    TaxIdentifierKind.SMALL_BUSINESS_ID -> SMALL_BUSINESS_ID_SHAPE.matches(compactIdentifier(text))
}

/**
 * [text] as stored and printed for a number of [kind]: a VAT ID or small-business ID without spaces and in
 * capitals (`DE123456788`), a tax number as typed, with the slashes of its federal state.
 */
internal fun normalisedTaxIdentifier(kind: TaxIdentifierKind, text: String): String = when (kind) {
    TaxIdentifierKind.TAX_NUMBER -> text.trim()
    TaxIdentifierKind.VAT_ID, TaxIdentifierKind.SMALL_BUSINESS_ID -> compactIdentifier(text)
}

private fun compactIdentifier(text: String): String = text.filterNot(Char::isWhitespace).uppercase()

private fun isValidTaxNumber(text: String): Boolean =
    text.all { character -> character.isDigit() || character in TAX_NUMBER_SEPARATORS } &&
        text.count(Char::isDigit) in TAX_NUMBER_DIGIT_COUNTS

private fun isValidVatId(text: String): Boolean {
    val match = VAT_ID_SHAPE.matchEntire(text) ?: return false
    val (body, checkDigit) = match.destructured
    return checkDigitOf(body) == checkDigit.toInt()
}

/** The check digit of a German VAT ID's first eight digits, by ISO 7064, MOD 11,10. */
private fun checkDigitOf(body: String): Int {
    var product = DIGIT_MODULUS
    body.forEach { character ->
        val sum = (character.digitToInt() + product) % DIGIT_MODULUS
        product = (2 * (if (sum == 0) DIGIT_MODULUS else sum)) % CHECK_MODULUS
    }
    return (CHECK_MODULUS - product) % DIGIT_MODULUS
}
