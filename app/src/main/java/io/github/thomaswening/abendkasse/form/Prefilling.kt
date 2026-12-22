package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.database.KnownVenue
import io.github.thomaswening.abendkasse.database.LastInvoice
import io.github.thomaswening.abendkasse.profile.ProfileSwitches
import java.time.LocalTime

/**
 * The event name and the times that were pre-filled from the venue's last invoice, each null if it was not, so that the
 * form tells them from what the performer entered
 * ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)).
 */
internal data class PrefilledGig(val eventName: String? = null, val start: LocalTime? = null, val end: LocalTime? = null)

/**
 * This venue with only those values of its last invoice that [switches] let the form pre-fill
 * ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)). The hourly rate the venue
 * keeps has no switch: it is always pre-filled ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)).
 */
internal fun KnownVenue.prefilling(switches: ProfileSwitches): KnownVenue = copy(
    lastInvoice = lastInvoice?.let { last ->
        LastInvoice(
            eventName = last.eventName.takeIf { switches.prefillsEventName },
            start = last.start.takeIf { switches.prefillsTimes },
            end = last.end.takeIf { switches.prefillsTimes },
            flatFeeCents = last.flatFeeCents.takeIf { switches.prefillsFee },
        )
    },
)
