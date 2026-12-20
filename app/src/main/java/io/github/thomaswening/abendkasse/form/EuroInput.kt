package io.github.thomaswening.abendkasse.form

private const val CENTS_PER_EURO = 100
private const val CENT_DIGITS = 2

/** Up to 999.999.999 EUR: far above any fee, and far below where a count of cents would overflow. */
private const val MAX_EURO_DIGITS = 9

/**
 * An amount as the performer types it: whole euros, optionally with a comma or a point and up to two digits of
 * cents, `250`, `250,5`, `250,50` or `250.50`. A point counts as the decimal separator because some keyboards offer
 * no comma. Thousands separators are refused, since `1.000` could mean one euro or a thousand.
 */
private val AMOUNT_FORM = Regex("""(\d{1,$MAX_EURO_DIGITS})(?:[.,](\d{0,$CENT_DIGITS}))?""")

/** The amount [text] spells in euro cents, or null if it is not an amount of the form [AMOUNT_FORM] describes. */
internal fun parseEuroCents(text: String): Long? {
    val match = AMOUNT_FORM.matchEntire(text.trim()) ?: return null
    val (euroDigits, centDigits) = match.destructured
    val euros = euroDigits.toLong()
    val cents = centDigits.padEnd(CENT_DIGITS, '0').toLong()
    return euros * CENTS_PER_EURO + cents
}

/** [cents] as the amount fields show it, `50,00`, without the currency the field's label names. */
internal fun formatEuroForInput(cents: Long): String =
    "${cents / CENTS_PER_EURO},${(cents % CENTS_PER_EURO).toString().padStart(CENT_DIGITS, '0')}"
