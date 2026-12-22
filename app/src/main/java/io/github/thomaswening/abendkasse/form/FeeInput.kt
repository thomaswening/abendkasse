package io.github.thomaswening.abendkasse.form

/** How the fee of one gig is charged ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)). */
internal enum class FeeKind {
    FLAT,
    HOURLY,
}

/**
 * The fee as the form holds it: a flat fee or an hourly rate, each as typed, and whether a changed rate is kept for
 * the venue ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)).
 * The flat fee and the rate are kept apart, so switching between them loses neither. [prefilledRateCents] is the venue's
 * rate as it was pre-filled, or null for a venue without one, so that a draft notices when the venue's rate changes
 * ([REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053)).
 */
internal data class FeeInput(
    val kind: FeeKind = FeeKind.FLAT,
    val flatText: String = "",
    val rateText: String = "",
    val isKeepingRate: Boolean = false,
    val prefilledRateCents: Long? = null,
) {
    /** What the amount field shows for the chosen [kind]. */
    val shownText: String
        get() = when (kind) {
            FeeKind.FLAT -> flatText
            FeeKind.HOURLY -> rateText
        }

    /** The typed flat fee or rate in cents, or null while it is empty or not an amount. */
    val cents: Long?
        get() = parseEuroCents(shownText)

    fun afterKindChosen(chosen: FeeKind): FeeInput = copy(kind = chosen)

    fun afterTyped(text: String): FeeInput = when (kind) {
        FeeKind.FLAT -> copy(flatText = text)
        FeeKind.HOURLY -> copy(rateText = text)
    }

    fun afterKeepingRateChosen(isKeeping: Boolean): FeeInput = copy(isKeepingRate = isKeeping)

    /**
     * The fee for a venue just picked: its hourly rate if it keeps one
     * ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)), else a flat fee.
     */
    fun forVenueRate(rateCents: Long?): FeeInput = when (rateCents) {
        null -> copy(kind = FeeKind.FLAT, prefilledRateCents = null)
        else -> copy(kind = FeeKind.HOURLY, rateText = formatEuroForInput(rateCents), prefilledRateCents = rateCents)
    }

    /** The performer took over the venue's new rate; there is nothing left to keep for the venue. */
    fun afterRateTakenOver(rateCents: Long): FeeInput = forVenueRate(rateCents).copy(isKeepingRate = false)
}
