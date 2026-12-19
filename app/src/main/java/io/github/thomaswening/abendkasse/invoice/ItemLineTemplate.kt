package io.github.thomaswening.abendkasse.invoice

import java.time.LocalTime

/**
 * A placeholder in the item line's template, written in curly braces, `{Datum}`. Its name is German, because
 * the performer will edit the template in the profile.
 */
internal enum class ItemLinePlaceholder(val placeholderName: String) {
    /** The day the gig starts, `19.09.2026`. */
    DATE("Datum"),

    /**
     * The start time, `23:00 Uhr`. On a gig through a change of the clocks it names winter or summer time,
     * `23:00 Uhr MEZ` ([REQ-007](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-007)).
     */
    START("Beginn"),

    /**
     * The end time, `01:00 Uhr`. For a gig past midnight it is preceded by the day it ends,
     * `20.09.2026 um 01:00 Uhr`, so the line names both dates. It names winter or summer time as [START] does
     * ([REQ-007](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-007)).
     */
    END("Ende"),

    /** The event's name, `Example Night`. */
    EVENT("Veranstaltung"),

    /** The venue's name, `Club Example`. */
    VENUE("Veranstaltungsort"),

    /** The venue's city, `Hamburg`. */
    CITY("Stadt"),
    ;

    /** How the placeholder is written in a template. */
    val token: String
        get() = placeholderToken(placeholderName)

    /** What the placeholder stands for in the item line of [gig]. */
    fun valueFor(gig: Gig): String = when (this) {
        DATE -> formatGermanDate(gig.date)
        START -> clockTime(gig.start, isSummerTime = gig.startsInSummerTime, isLabelled = gig.spansClockChange)
        END -> endOf(gig)
        EVENT -> gig.eventName
        VENUE -> gig.venueName
        CITY -> gig.city
    }

    private fun endOf(gig: Gig): String {
        val endTime = clockTime(gig.end, isSummerTime = gig.endsInSummerTime, isLabelled = gig.spansClockChange)
        return if (gig.endsNextDay) "${formatGermanDate(gig.endDate)} ${InvoiceTexts.DATE_TIME_JOINER} $endTime" else endTime
    }

    /** `23:00 Uhr`, or `23:00 Uhr MEZ` when [isLabelled]. The time is shown as entered, even in a skipped hour. */
    private fun clockTime(time: LocalTime, isSummerTime: Boolean, isLabelled: Boolean): String {
        val clockTime = "${formatGermanTime(time)} ${InvoiceTexts.CLOCK_SUFFIX}"
        val label = if (isSummerTime) InvoiceTexts.SUMMER_TIME_LABEL else InvoiceTexts.STANDARD_TIME_LABEL
        return if (isLabelled) "$clockTime $label" else clockTime
    }
}

/**
 * The template the item line of an invoice is built from, with [ItemLinePlaceholder]s for the
 * [gig data](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#gig-data)
 * ([REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006)).
 * The wording is data, not code, so a performer who is no DJ changes the template, not the app
 * ([REQ-003](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-003)).
 * Throws [IllegalArgumentException] for a word in curly braces that is no placeholder.
 */
internal data class ItemLineTemplate(val text: String) {
    init {
        val unknownTokens = unknownPlaceholderTokens(text, KNOWN_TOKENS)
        require(unknownTokens.isEmpty()) {
            "The item line's template has placeholders that do not exist: $unknownTokens. Known: $KNOWN_TOKENS."
        }
    }

    /**
     * The item line of [gig]: the template with each placeholder replaced by its value. All placeholders are
     * replaced in one pass, so an event name that itself contains `{Stadt}` stays as it is.
     */
    fun fill(gig: Gig): String = fill { placeholder -> placeholder.valueFor(gig) }

    /**
     * The template with each placeholder replaced by [valueOf] it, in one pass. The invoice form uses it to show
     * the line while some of the gig data is still missing
     * ([REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)).
     */
    fun fill(valueOf: (ItemLinePlaceholder) -> String): String =
        ANY_PLACEHOLDER_TOKEN.replace(text) { match -> valueOf(placeholderOf(match.value)) }

    private fun placeholderOf(token: String): ItemLinePlaceholder =
        ItemLinePlaceholder.entries.single { placeholder -> placeholder.token == token }

    companion object {
        /** Every placeholder of the item line, as written in a template. */
        val KNOWN_TOKENS = ItemLinePlaceholder.entries.map { placeholder -> placeholder.token }

        /**
         * The template a new profile starts with: the wording of Thomas's reference invoice
         * ([REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006), example).
         */
        val DEFAULT = ItemLineTemplate(
            "DJ-Tätigkeit am {Datum}, von {Beginn} bis {Ende}, „{Veranstaltung}“, {Veranstaltungsort}, {Stadt}",
        )
    }
}
