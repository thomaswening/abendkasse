package io.github.thomaswening.abendkasse.invoice

/**
 * The tax case an invoice is written under. The first release knows only the small-business rule
 * ([REQ-002](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-002)).
 * A later release with VAT adds a case here, not a new data model
 * ([REQ-030](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-030)).
 */
internal enum class TaxCase {
    /** §19 UStG: no VAT is charged. */
    SMALL_BUSINESS,
}

/**
 * The money of one invoice, in euro cents: the tax case, the net amount, the VAT rate and the VAT amount
 * ([REQ-030](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-030)).
 * They are recorded even though the first release fixes the rate at zero, so that adding VAT later changes
 * the layout and the form, not the stored data. Throws [IllegalArgumentException] for a net amount of zero or
 * less, and for VAT under the small-business rule, which would make the performer owe it
 * ([REQ-008](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-008)).
 */
internal data class InvoiceAmounts(
    val taxCase: TaxCase,
    val netCents: Long,
    val vatRatePercent: Int,
    val vatCents: Long,
) {
    init {
        require(netCents > 0) { "The net amount must be more than zero, not $netCents cents." }
        require(chargesNoVat()) {
            "An invoice under the small-business rule charges no VAT, not $vatRatePercent % and $vatCents cents."
        }
    }

    /** What the client pays: the net amount plus the VAT. */
    val totalCents: Long
        get() = netCents + vatCents

    private fun chargesNoVat(): Boolean = when (taxCase) {
        TaxCase.SMALL_BUSINESS -> vatRatePercent == 0 && vatCents == 0L
    }

    companion object {
        /** The amounts of an invoice under the small-business rule: no VAT, so the total is [netCents]. */
        fun smallBusiness(netCents: Long): InvoiceAmounts =
            InvoiceAmounts(TaxCase.SMALL_BUSINESS, netCents, vatRatePercent = 0, vatCents = 0)
    }
}
