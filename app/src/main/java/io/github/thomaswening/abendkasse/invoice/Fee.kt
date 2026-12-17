package io.github.thomaswening.abendkasse.invoice

import java.math.BigDecimal
import java.math.RoundingMode

private const val MINUTES_PER_HOUR = 60L

/**
 * What the performer charges for one gig: a flat fee, or an hourly rate times the gig's length
 * ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)).
 * Either way the invoice shows only the resulting total, never the hours or the rate.
 */
internal sealed interface Fee {

    /** The amount the invoice charges for [gig], in euro cents. */
    fun centsFor(gig: Gig): Long

    /** The same amount whatever the gig's length. */
    data class Flat(val cents: Long) : Fee {
        override fun centsFor(gig: Gig): Long = cents
    }

    /**
     * [rateCents] per hour, for the gig's length to the minute
     * ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)).
     * The length is never rounded. Only the amount is rounded to the cent, half a cent up, because an
     * invoice cannot charge a fraction of a cent: 50,00 EUR for 7 minutes is 5,83 EUR.
     */
    data class Hourly(val rateCents: Long) : Fee {
        override fun centsFor(gig: Gig): Long =
            BigDecimal.valueOf(rateCents * gig.length.toMinutes())
                .divide(BigDecimal.valueOf(MINUTES_PER_HOUR), 0, RoundingMode.HALF_UP)
                .longValueExact()
    }
}
