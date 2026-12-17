package io.github.thomaswening.abendkasse.invoice

import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * The time zone the gig's clock times are read in. abendkasse serves performers in Germany
 * ([REQ-002](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-002)), and a fixed zone
 * keeps the fee the same whatever time zone the phone is set to.
 */
private val GIG_TIME_ZONE: ZoneId = ZoneId.of("Europe/Berlin")

/**
 * The [gig data](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#gig-data) that the
 * item line and the fee are built from: the event, where it took place, the [date] it started and its [start]
 * and [end] time. The fee itself is a [Fee], kept apart because the item line never shows it
 * ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)).
 */
internal data class Gig(
    val eventName: String,
    val venueName: String,
    val city: String,
    val date: LocalDate,
    val start: LocalTime,
    val end: LocalTime,
) {
    /**
     * Whether the gig ends on the day after [date]: its end time is earlier than its start time
     * ([REQ-007](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-007)).
     * An end time equal to the start time is the same day, so such a gig has no length.
     */
    val endsNextDay: Boolean
        get() = end < start

    /** The day the gig ends: [date], or the day after it for a gig past midnight. */
    val endDate: LocalDate
        get() = if (endsNextDay) date.plusDays(1) else date

    /**
     * How long the gig lasts, from [start] to [end], to the minute and without rounding
     * ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)).
     * It is the time that passed, not the difference of the clock times: on the night the clocks go forward,
     * 23:00 to 05:30 lasts 5,5 hours, on the night they go back 7,5 hours. Decided by Thomas, 17 December 2026.
     */
    val length: Duration
        get() = Duration.between(startMoment, endMoment)

    /**
     * Whether the clocks change between [start] and [end], so that the item line names summer or winter time
     * for each ([REQ-007](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-007)).
     */
    val spansClockChange: Boolean
        get() = startMoment.offset != endMoment.offset

    /** Whether summer time applies at the gig's start. */
    val startsInSummerTime: Boolean
        get() = isSummerTime(startMoment)

    /** Whether summer time applies at the gig's end. */
    val endsInSummerTime: Boolean
        get() = isSummerTime(endMoment)

    private val startMoment: ZonedDateTime
        get() = date.atTime(start).atZone(GIG_TIME_ZONE)

    private val endMoment: ZonedDateTime
        get() = endDate.atTime(end).atZone(GIG_TIME_ZONE)

    private fun isSummerTime(moment: ZonedDateTime): Boolean = moment.zone.rules.isDaylightSavings(moment.toInstant())
}
