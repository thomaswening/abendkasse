package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.invoice.Fee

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
 * ([REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053)). [prefilledFlatCents] is the flat fee of the
 * venue's last invoice as it was pre-filled, or null. [isTypedBeforeVenue] is true while the fee was typed before a venue
 * was picked that proposes one ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)).
 */
internal data class FeeInput(
    val kind: FeeKind = FeeKind.FLAT,
    val flatText: String = "",
    val rateText: String = "",
    val isKeepingRate: Boolean = false,
    val prefilledRateCents: Long? = null,
    val prefilledFlatCents: Long? = null,
    val isTypedBeforeVenue: Boolean = false,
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

    /** Whether the amount shown is the flat fee of the venue's last invoice, not changed by the performer. */
    val isLastFlatFee: Boolean
        get() = kind == FeeKind.FLAT && cents != null && cents == prefilledFlatCents

    /**
     * The fee the venue proposes while the performer's own, typed before the venue was picked, is another one; else null
     * ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)). Decided by Thomas,
     * 22 December 2026: the typed fee stays, and the form asks whether it is right.
     */
    val differingProposal: Fee?
        get() = when {
            !isTypedBeforeVenue || !isTyped(kind) -> null
            prefilledRateCents != null -> Fee.Hourly(prefilledRateCents)
            prefilledFlatCents != null -> Fee.Flat(prefilledFlatCents)
            else -> null
        }

    fun afterKindChosen(chosen: FeeKind): FeeInput = copy(kind = chosen)

    /** The performer typed [text], knowing the venue: there is nothing left to ask about. */
    fun afterTyped(text: String): FeeInput = when (kind) {
        FeeKind.FLAT -> copy(flatText = text, isTypedBeforeVenue = false)
        FeeKind.HOURLY -> copy(rateText = text, isTypedBeforeVenue = false)
    }

    fun afterKeepingRateChosen(isKeeping: Boolean): FeeInput = copy(isKeepingRate = isKeeping)

    /**
     * The fee for a venue just picked: its hourly rate if it keeps one
     * ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)), else [lastFlatCents], the flat
     * fee of its last invoice, else nothing. A fee the performer typed stays, with its kind
     * ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)).
     */
    fun forVenue(rateCents: Long?, lastFlatCents: Long?): FeeInput {
        val flatCents = lastFlatCents.takeIf { rateCents == null }
        val isTyped = isTyped(kind)
        return copy(
            kind = when {
                isTyped -> kind
                rateCents != null -> FeeKind.HOURLY
                else -> FeeKind.FLAT
            },
            flatText = if (isTyped(FeeKind.FLAT)) flatText else flatCents.orEmptyInput(),
            rateText = if (isTyped(FeeKind.HOURLY)) rateText else rateCents.orEmptyInput(),
            prefilledRateCents = rateCents,
            prefilledFlatCents = flatCents,
            isTypedBeforeVenue = isTyped && (rateCents != null || flatCents != null),
        )
    }

    /** The performer took over the venue's new rate; there is nothing left to keep for the venue. */
    fun afterRateTakenOver(rateCents: Long): FeeInput = copy(
        kind = FeeKind.HOURLY,
        rateText = formatEuroForInput(rateCents),
        prefilledRateCents = rateCents,
        isKeepingRate = false,
        isTypedBeforeVenue = false,
    )

    /** Whether the performer typed the amount of [kind], other than the one that was pre-filled. */
    private fun isTyped(kind: FeeKind): Boolean {
        val (text, prefilledCents) = when (kind) {
            FeeKind.FLAT -> flatText to prefilledFlatCents
            FeeKind.HOURLY -> rateText to prefilledRateCents
        }
        return text.isNotBlank() && (prefilledCents == null || parseEuroCents(text) != prefilledCents)
    }
}

private fun Long?.orEmptyInput(): String = this?.let(::formatEuroForInput).orEmpty()
