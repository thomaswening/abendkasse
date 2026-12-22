package io.github.thomaswening.abendkasse.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.database.KnownVenue
import java.time.LocalTime

/** Where the clock of the time picker starts while no start time is set: a usual start of a club gig. */
private val START_ON_EMPTY_CLOCK: LocalTime = LocalTime.of(22, 0)

/** Where the clock of the time picker starts while no end time is set. */
private val END_ON_EMPTY_CLOCK: LocalTime = LocalTime.of(3, 0)

/**
 * Part 1 of the invoice form, the gig: venue, event name, date and times
 * ([REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)). [onOpenNewVenue] leads to the screen for a new
 * venue's city and client, [onNext] is "Weiter".
 */
@Composable
internal fun GigPart(fields: FieldContext, knownVenues: List<KnownVenue>, onOpenNewVenue: () -> Unit, onNext: () -> Unit) {
    val state = fields.state
    val onChange = fields.onChange
    VenueField(fields, knownVenues, onOpenNewVenue)
    FormTextField(
        label = R.string.form_event_name,
        text = state.eventName,
        onEdit = { text -> onChange(state.afterEventNameTyped(text)) },
        error = fields.messageFor(FormField.EVENT_NAME),
        modifier = fields.placeOf(FormField.EVENT_NAME),
    )
    DateField(
        label = R.string.form_gig_date,
        date = state.gigDate,
        onPick = { date -> onChange(state.afterGigDatePicked(date)) },
        error = fields.messageFor(FormField.GIG_DATE),
        note = fields.noteFor(FormField.GIG_DATE),
        modifier = fields.placeOf(FormField.GIG_DATE),
    )
    TimeFields(fields)
    Button(onClick = onNext, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.form_next))
    }
}

/**
 * The venue field. Tapping it lists the known venues, the most recently invoiced first; typing narrows the list
 * ([REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)).
 * Below the field stand the venue's city and client, and where the email will go
 * ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)); while a new venue's details are missing, only that they are.
 * For a new one, [onOpenNewVenue] leads to the screen that asks for
 * them: by the button below, by the keyboard's "next" key while details are missing, and by "Weiter"
 * ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)).
 */
@Composable
private fun VenueField(fields: FieldContext, knownVenues: List<KnownVenue>, onOpenNewVenue: () -> Unit) {
    val state = fields.state
    val onChange = fields.onChange
    val venue = state.venue
    val isNew = venue is VenueChoice.New && venue.name.isNotBlank()
    SuggestionField(
        label = R.string.form_venue,
        text = venue.name,
        suggestions = state.venueSuggestions(knownVenues),
        onEdit = { text -> onChange(state.afterVenueTyped(text, knownVenues)) },
        onPick = { picked -> onChange(state.afterVenuePicked(picked)) },
        supportingText = when {
            isNew && fields.needsVenueDetails -> stringResource(R.string.form_new_venue_incomplete)
            venue.name.isNotBlank() -> stringResource(R.string.form_venue_details, venue.city.trim(), venue.clientName.trim())
            else -> null
        },
        suggestionText = { suggestion -> suggestion.name },
        suggestionDetail = { suggestion -> suggestion.city },
        error = fields.messageFor(FormField.VENUE),
        modifier = fields.placeOf(FormField.VENUE),
        onNext = onOpenNewVenue.takeIf { isNew && fields.needsVenueDetails },
    )
    if (venue.name.isNotBlank() && !(isNew && fields.needsVenueDetails)) {
        RecipientLine(state.recipient)
    }
    if (isNew) {
        TextButton(onClick = onOpenNewVenue) {
            Text(stringResource(if (fields.needsVenueDetails) R.string.form_new_venue_enter else R.string.form_new_venue_change))
        }
    }
}

/** Start and end time side by side, each picked on Android's clock. */
@Composable
private fun TimeFields(fields: FieldContext) {
    val state = fields.state
    val onChange = fields.onChange
    Row(horizontalArrangement = Arrangement.spacedBy(FIELD_SPACING)) {
        TimeField(
            label = R.string.form_start,
            time = state.start,
            timeOnEmptyClock = START_ON_EMPTY_CLOCK,
            onPick = { time -> onChange(state.afterStartPicked(time)) },
            error = fields.messageFor(FormField.START),
            modifier = fields.placeOf(FormField.START).weight(1f),
        )
        TimeField(
            label = R.string.form_end,
            time = state.end,
            timeOnEmptyClock = END_ON_EMPTY_CLOCK,
            onPick = { time -> onChange(state.afterEndPicked(time)) },
            error = fields.messageFor(FormField.END),
            note = fields.noteFor(FormField.END),
            modifier = fields.placeOf(FormField.END).weight(1f),
        )
    }
}
