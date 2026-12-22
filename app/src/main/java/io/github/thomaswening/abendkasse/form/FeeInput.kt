package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.invoice.Fee
import java.time.LocalDate

/** How the fee of one gig is charged ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)). */
internal enum class FeeKind {
    FLAT,
    HOURLY,
}

/**
 * The [fee] of an earlier invoice, which the form suggests for this one
 * ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)). [source] says which invoice, or is null in a
 * draft kept before abendkasse remembered it.
 */
internal data class FeeSuggestion(val fee: Fee, val source: FeeSource?)

/** The gig a suggested fee was charged for. [otherVenueName] names its venue if it is not the one of this invoice. */
internal data class FeeSource(val gigDate: LocalDate, val eventName: String, val otherVenueName: String? = null)

/**
 * The fee as the form holds it: a flat fee or an hourly rate, each as typed
 * ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)).
 * The flat fee and the rate are kept apart, so switching between them loses neither. [suggestion] is the fee an earlier
 * invoice filled in, or null. [isTypedBeforeSuggestion] is true while the fee was typed before a venue or a client was
 * chosen that suggests one ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)).
 */
internal data class FeeInput(
    val kind: FeeKind = FeeKind.FLAT,
    val flatText: String = "",
    val rateText: String = "",
    val suggestion: FeeSuggestion? = null,
    val isTypedBeforeSuggestion: Boolean = false,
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

    /** Where the fee shown comes from while it is the suggested one, not changed by the performer; else null. */
    val shownSource: FeeSource?
        get() = suggestion?.source.takeIf { cents != null && cents == suggestedCents(kind) }

    /**
     * The suggested fee while the performer's own, typed before the venue or the client was chosen, is another one; else
     * null ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)). Decided by Thomas,
     * 22 December 2026: the typed fee stays, and the form asks whether it is right.
     */
    val differingSuggestion: FeeSuggestion?
        get() = suggestion.takeIf { isTypedBeforeSuggestion && isTyped(kind) }

    fun afterKindChosen(chosen: FeeKind): FeeInput = copy(kind = chosen)

    /** The performer typed [text], knowing the venue and the client: there is nothing left to ask about. */
    fun afterTyped(text: String): FeeInput = when (kind) {
        FeeKind.FLAT -> copy(flatText = text, isTypedBeforeSuggestion = false)
        FeeKind.HOURLY -> copy(rateText = text, isTypedBeforeSuggestion = false)
    }

    /**
     * The fee once the venue or the client was chosen: [suggested], with its kind, or nothing. A fee the performer typed
     * stays, with its kind ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)). Whether it is right is asked
     * only if [suggested] is new to them.
     */
    fun withSuggestion(suggested: FeeSuggestion?): FeeInput {
        val proposed = copy(suggestion = suggested)
        val filled = proposed.copy(
            kind = if (isTyped(kind)) kind else suggested?.fee?.kind ?: kindWithoutSuggestion,
            flatText = if (isTyped(FeeKind.FLAT)) flatText else proposed.suggestedCents(FeeKind.FLAT).orEmptyInput(),
            rateText = if (isTyped(FeeKind.HOURLY)) rateText else proposed.suggestedCents(FeeKind.HOURLY).orEmptyInput(),
        )
        val isNews = suggested != suggestion || isTypedBeforeSuggestion
        return filled.copy(isTypedBeforeSuggestion = suggested != null && isNews && filled.isTyped(filled.kind))
    }

    /** The kind while nothing is suggested: the performer's choice, or the flat fee if an earlier suggestion set the kind. */
    private val kindWithoutSuggestion: FeeKind
        get() = if (suggestion == null) kind else FeeKind.FLAT

    /** Whether the performer typed the amount of [kind], other than the suggested one. */
    private fun isTyped(kind: FeeKind): Boolean {
        val text = when (kind) {
            FeeKind.FLAT -> flatText
            FeeKind.HOURLY -> rateText
        }
        val suggestedCents = suggestedCents(kind)
        return text.isNotBlank() && (suggestedCents == null || parseEuroCents(text) != suggestedCents)
    }

    /** The suggested amount in cents if the suggestion is of [kind], else null. */
    private fun suggestedCents(kind: FeeKind): Long? = suggestion?.fee?.takeIf { fee -> fee.kind == kind }?.inputCents
}

/** How this fee is charged. */
internal val Fee.kind: FeeKind
    get() = when (this) {
        is Fee.Flat -> FeeKind.FLAT
        is Fee.Hourly -> FeeKind.HOURLY
    }

/** The amount the fee field holds for this fee: the flat fee, or the rate for one hour. */
internal val Fee.inputCents: Long
    get() = when (this) {
        is Fee.Flat -> cents
        is Fee.Hourly -> rateCents
    }

private fun Long?.orEmptyInput(): String = this?.let(::formatEuroForInput).orEmpty()
