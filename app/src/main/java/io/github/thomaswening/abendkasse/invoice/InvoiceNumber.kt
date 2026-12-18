package io.github.thomaswening.abendkasse.invoice

import java.time.LocalDate

/** The counter has at least three digits, `001` to `999`, and more from `1000` on. */
private const val MIN_SEQUENCE_DIGITS = 3
private const val YEAR_DIGITS = 4
private const val FIRST_SEQUENCE = 1
private val FOUR_DIGIT_YEARS = 1000..9999

/** `YYYY-NNN`: four digits of the year, a hyphen and at least three digits of the counter. */
private val NUMBER_FORM = Regex("""(\d{$YEAR_DIGITS})-(\d{$MIN_SEQUENCE_DIGITS,})""")

/**
 * An [invoice number](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#invoice-number),
 * `YYYY-NNN`: the [year] of the invoice date and the [sequence] counted within it
 * ([REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012)).
 * Throws [IllegalArgumentException] for a year without four digits or a sequence below one.
 */
internal data class InvoiceNumber(val year: Int, val sequence: Int) {
    init {
        require(year in FOUR_DIGIT_YEARS) { "The year of an invoice number has four digits, not $year." }
        require(sequence >= FIRST_SEQUENCE) { "The counter of an invoice number starts at 1, not $sequence." }
    }

    /** The number after this one in the same year. */
    fun next(): InvoiceNumber = copy(sequence = sequence + 1)

    /** `2026-003`, and `2026-1000` after `2026-999`. */
    override fun toString(): String = "$year-${sequence.toString().padStart(MIN_SEQUENCE_DIGITS, '0')}"

    companion object {
        /** The first number of the year of [invoiceDate]: `YYYY-001`. */
        fun firstOf(invoiceDate: LocalDate): InvoiceNumber = InvoiceNumber(invoiceDate.year, FIRST_SEQUENCE)

        /**
         * The number [text] spells, or null if it does not have the form of
         * [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012).
         * Four digits of the counter with a leading zero, such as `2026-0005`, are refused: written so, the
         * number would differ from `2026-005` as text but not as a count.
         */
        fun parse(text: String): InvoiceNumber? {
            val match = NUMBER_FORM.matchEntire(text) ?: return null
            val (yearDigits, sequenceDigits) = match.destructured
            val year = yearDigits.toInt()
            val sequence = sequenceDigits.toIntOrNull() ?: return null
            if (year !in FOUR_DIGIT_YEARS || sequence < FIRST_SEQUENCE) return null
            return InvoiceNumber(year, sequence).takeIf { it.toString() == text }
        }
    }
}
