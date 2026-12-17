package io.github.thomaswening.abendkasse.invoice

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Day, month and year as on a German invoice, `19.09.2026`. The pattern has no names of months or days,
 * so the phone's language and locale data cannot change it.
 */
private val GERMAN_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy")

/** Hours and minutes on the 24-hour clock, `23:00`, as the item line writes a time. */
private val GERMAN_TIME = DateTimeFormatter.ofPattern("HH:mm")

private const val CENTS_PER_EURO = 100
private const val CENT_DIGITS = 2
private const val DIGITS_PER_GROUP = 3
private const val THOUSANDS_SEPARATOR = "."
private const val DECIMAL_SEPARATOR = ","
private const val CURRENCY = "EUR"

/**
 * The date as German invoices write it, `19.09.2026`
 * ([REQ-009](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-009)).
 */
internal fun formatGermanDate(date: LocalDate): String = date.format(GERMAN_DATE)

/**
 * The time of day as German invoices write it, `01:00`, without the word "Uhr", which the item line's
 * template adds ([REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006)).
 */
internal fun formatGermanTime(time: LocalTime): String = time.format(GERMAN_TIME)

/**
 * The amount of [cents] as German invoices write it, `1.250,00 EUR`
 * ([REQ-009](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-009)).
 * Written by hand rather than with the locale's number format, so that no locale data can change the PDF.
 * Throws [IllegalArgumentException] for a negative amount, which no invoice of the first release has.
 */
internal fun formatEuro(cents: Long): String {
    require(cents >= 0) { "An invoice amount is never negative, not $cents cents." }
    val euros = groupThousands(cents / CENTS_PER_EURO)
    val centPart = (cents % CENTS_PER_EURO).toString().padStart(CENT_DIGITS, '0')
    return "$euros$DECIMAL_SEPARATOR$centPart $CURRENCY"
}

/** `1250000` becomes `1.250.000`. */
private fun groupThousands(euros: Long): String =
    euros.toString()
        .reversed()
        .chunked(DIGITS_PER_GROUP)
        .joinToString(THOUSANDS_SEPARATOR)
        .reversed()
