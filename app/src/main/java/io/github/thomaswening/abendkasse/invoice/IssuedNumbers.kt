package io.github.thomaswening.abendkasse.invoice

import java.time.LocalDate

/**
 * The invoice numbers issued so far, as the form needs them to propose and check a number while the performer types
 * ([REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038)).
 */
internal class IssuedNumbers(private val numbers: Set<InvoiceNumber>) {

    /** Whether [number] was issued before ([REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012)). */
    operator fun contains(number: InvoiceNumber): Boolean = number in numbers

    /**
     * The number to propose for an invoice dated [invoiceDate]: the highest issued in that date's year plus one, or
     * `YYYY-001` if none was. A lower number typed by hand leaves it as it is
     * ([REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038)).
     */
    fun next(invoiceDate: LocalDate): InvoiceNumber =
        numbers.filter { number -> number.year == invoiceDate.year }
            .maxByOrNull { number -> number.sequence }
            ?.next()
            ?: InvoiceNumber.firstOf(invoiceDate)

    companion object {
        val NONE = IssuedNumbers(emptySet())
    }
}
