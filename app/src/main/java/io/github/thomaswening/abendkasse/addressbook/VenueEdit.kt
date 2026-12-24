package io.github.thomaswening.abendkasse.addressbook

import io.github.thomaswening.abendkasse.database.KnownVenue
import io.github.thomaswening.abendkasse.form.FormProblem

/** The fields of a venue's editor, in the order they are shown. */
internal enum class VenueField {
    NAME,
    CITY,
}

/**
 * A stored [venue] while the performer changes it: its [name] and [city] as typed
 * ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)). [isSaveTapped] turns true on the first tap of "Speichern";
 * from then on the problems show below their fields.
 */
internal data class VenueEdit(
    val venue: KnownVenue,
    val name: String = venue.name,
    val city: String = venue.city,
    val isSaveTapped: Boolean = false,
) {
    /** The venue as it will be stored. */
    val edited: KnownVenue
        get() = KnownVenue(venue.id, name.trim(), city.trim())

    val isChanged: Boolean
        get() = edited != venue

    /** Why the venue cannot be stored next to the other [stored] ones, which name and city tell apart. */
    fun problems(stored: List<KnownVenue>): Map<VenueField, FormProblem> = buildMap {
        if (name.isBlank()) put(VenueField.NAME, FormProblem.MISSING)
        if (city.isBlank()) put(VenueField.CITY, FormProblem.MISSING)
        if (stored.any { other -> other.id != venue.id && other.isAt(name, city) }) put(VenueField.CITY, FormProblem.ALREADY_STORED)
    }
}
