package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.database.FormPart
import io.github.thomaswening.abendkasse.database.KnownClient
import io.github.thomaswening.abendkasse.database.KnownVenue
import io.github.thomaswening.abendkasse.database.LastInvoice
import io.github.thomaswening.abendkasse.invoice.Fee
import io.github.thomaswening.abendkasse.invoice.Gig
import io.github.thomaswening.abendkasse.invoice.InvoiceTexts
import io.github.thomaswening.abendkasse.invoice.IssuedNumbers
import io.github.thomaswening.abendkasse.invoice.ItemLinePlaceholder
import io.github.thomaswening.abendkasse.invoice.ItemLineTemplate
import io.github.thomaswening.abendkasse.invoice.formatGermanDate
import io.github.thomaswening.abendkasse.invoice.formatGermanTime
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * From this time on, an invoice is taken to be written on the evening of the gig, so the gig date defaults to
 * today; before it, to yesterday ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)).
 */
private val EVENING_START: LocalTime = LocalTime.of(18, 0)

/** What the item line shows for gig data not entered yet, an ellipsis. */
internal const val MISSING_VALUE_MARK = "\u2026"

/**
 * The venue of the invoice: one abendkasse knows, or a new one with the city and the client it asks for
 * ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)).
 */
internal sealed interface VenueChoice {
    val name: String
    val city: String
    val clientName: String

    /** The client, if abendkasse knows it. */
    val knownClient: KnownClient?

    /** The address the client gets invoices at, or empty. */
    val clientEmail: String

    data class Known(val venue: KnownVenue) : VenueChoice {
        override val name: String
            get() = venue.name
        override val city: String
            get() = venue.city
        override val clientName: String
            get() = venue.client.client.name
        override val knownClient: KnownClient
            get() = venue.client
        override val clientEmail: String
            get() = venue.client.email
    }

    data class New(
        override val name: String = "",
        override val city: String = "",
        val client: ClientChoice = ClientChoice.New(),
    ) : VenueChoice {
        override val clientName: String
            get() = client.name
        override val knownClient: KnownClient?
            get() = (client as? ClientChoice.Known)?.client
        override val clientEmail: String
            get() = client.email
    }
}

/** The client of a new venue: one abendkasse knows, or a new one with name, address and, if it has one, [email]. */
internal sealed interface ClientChoice {
    val name: String

    /** The address invoices go to, or empty ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)). */
    val email: String

    data class Known(val client: KnownClient) : ClientChoice {
        override val name: String
            get() = client.client.name
        override val email: String
            get() = client.email
    }

    data class New(
        override val name: String = "",
        val street: String = "",
        val postalCode: String = "",
        val city: String = "",
        override val email: String = "",
    ) : ClientChoice
}

/**
 * The address the performer entered for this one invoice's email, in place of the known client's, or empty for an email
 * without a recipient. [isKeptForClient] says whether the client keeps it once the invoice is saved
 * ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)).
 * Decided by Thomas, 22 December 2026: the recipient belongs to the invoice, and a tick keeps it for the client.
 */
internal data class OwnRecipient(val email: String, val isKeptForClient: Boolean = false)

/** The address fields of a new client. */
internal enum class ClientAddressField {
    STREET,
    POSTAL_CODE,
    CITY,
}

/**
 * The item line of this one invoice: built from the template, or worded by the performer
 * ([REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006)).
 */
internal sealed interface ItemLineChoice {
    data object FromTemplate : ItemLineChoice

    /**
     * The performer's own [text]. [basis] is the line the template gave when the performer began to edit it, so
     * that a later change of the gig data can be noticed. Decided by Thomas, 19 December 2026: the edit is kept,
     * and the form says when it no longer matches the gig data.
     */
    data class Edited(val text: String, val basis: String) : ItemLineChoice
}

/**
 * What the invoice form holds: the [gig data](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#gig-data)
 * with the fee, the item line, the invoice date and the number
 * ([REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)).
 * Each change is a member that returns the next state. [template] is the profile's item line template.
 * [typedNumber] is null while the form proposes the number
 * ([REQ-038](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-038)).
 * [part] is the screen shown. Its button adds it to [checkedParts], so that empty fields are named only from then on;
 * [isGenerateTapped] turns true on the first tap of "Rechnung erstellen", from which on a date in the future is refused
 * ([REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016)).
 * [confirmedNotes] are the notes the performer has confirmed, as [askedNotes] writes them.
 * [isGigDatePicked] and [isInvoiceDatePicked] tell a date the performer picked from a default
 * ([REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053)). [prefilledGig] is what the venue's last
 * invoice filled in ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)). [ownRecipient] is null while the
 * email goes to the client's own address ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)).
 */
internal data class InvoiceFormState(
    val template: ItemLineTemplate,
    val gigDate: LocalDate,
    val invoiceDate: LocalDate,
    val venue: VenueChoice = VenueChoice.New(),
    val eventName: String = "",
    val start: LocalTime? = null,
    val end: LocalTime? = null,
    val itemLineChoice: ItemLineChoice = ItemLineChoice.FromTemplate,
    val fee: FeeInput = FeeInput(),
    val typedNumber: String? = null,
    val isGigDatePicked: Boolean = false,
    val isInvoiceDatePicked: Boolean = false,
    val part: FormPart = FormPart.GIG,
    val checkedParts: Set<FormPart> = emptySet(),
    val isGenerateTapped: Boolean = false,
    val confirmedNotes: Set<String> = emptySet(),
    val prefilledGig: PrefilledGig = PrefilledGig(),
    val ownRecipient: OwnRecipient? = null,
) {
    /**
     * Whether the performer has entered anything, so that there is a draft to keep
     * ([REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051)).
     */
    val hasEntries: Boolean
        get() {
            val entries = copy(part = FormPart.GIG, checkedParts = emptySet(), isGenerateTapped = false, confirmedNotes = emptySet())
            return entries != InvoiceFormState(template, gigDate, invoiceDate)
        }

    /** The item line as the template builds it from the gig data, with [MISSING_VALUE_MARK] for what is missing. */
    val templateLine: String
        get() = template.fill(::valueOf)

    /** The item line as the invoice will show it. */
    val itemLine: String
        get() = when (val choice = itemLineChoice) {
            ItemLineChoice.FromTemplate -> templateLine
            is ItemLineChoice.Edited -> choice.text
        }

    /** Whether the performer's own item line was written for other gig data than the form now holds. */
    val isItemLineOutdated: Boolean
        get() = when (val choice = itemLineChoice) {
            ItemLineChoice.FromTemplate -> false
            is ItemLineChoice.Edited -> choice.basis != templateLine
        }

    /**
     * The gig date and the set start or end times that the performer's own item line leaves out, as it would write
     * them. A hint, not a refusal: a set split in two names other times on purpose. Decided by Thomas,
     * 19 December 2026.
     */
    val gigDataMissingInItemLine: List<String>
        get() = when (val choice = itemLineChoice) {
            ItemLineChoice.FromTemplate -> emptyList()
            is ItemLineChoice.Edited -> gigDataTexts().filter { text -> text !in choice.text }
        }

    /**
     * The venues to offer for what is typed into the venue field, in [known]'s order: all of them while the field
     * is empty or holds a known venue, else those whose name or city contains the typed text
     * ([REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)).
     */
    fun venueSuggestions(known: List<KnownVenue>): List<KnownVenue> = when (venue) {
        is VenueChoice.Known -> known
        is VenueChoice.New -> known.filter { candidate -> candidate.matches(venue.name) }
    }

    /** The clients to offer for a new venue, as [venueSuggestions] does for venues. */
    fun clientSuggestions(known: List<KnownClient>): List<KnownClient> {
        val newVenue = venue as? VenueChoice.New ?: return emptyList()
        return when (val client = newVenue.client) {
            is ClientChoice.Known -> known
            is ClientChoice.New -> known.filter { candidate -> candidate.client.name.containsIgnoringCase(client.name) }
        }
    }

    /**
     * The venue field holds [text]. If it is the name of exactly one of [known], that venue is chosen; otherwise
     * the venue is a new one, which keeps the city and client typed for it so far. What a known venue pre-filled goes
     * with it.
     */
    fun afterVenueTyped(text: String, known: List<KnownVenue>): InvoiceFormState {
        val match = known.singleOrNull { candidate -> candidate.name.isSameNameAs(text) }
        if (match != null) return afterVenuePicked(match)
        return when (val chosen = venue) {
            is VenueChoice.New -> withVenue(chosen.copy(name = text))
            is VenueChoice.Known -> prefilledFor(rateCents = null, last = null).withVenue(VenueChoice.New(name = text))
        }
    }

    /**
     * The performer picked [picked] from the list; its client comes with it, and so do its hourly rate and the values of
     * its last invoice where the performer has entered nothing
     * ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)).
     */
    fun afterVenuePicked(picked: KnownVenue): InvoiceFormState {
        val isSameVenue = (venue as? VenueChoice.Known)?.venue?.id == picked.id
        val prefilled = prefilledFor(picked.hourlyRateCents, picked.lastInvoice).withVenue(VenueChoice.Known(picked))
        if (!isSameVenue) return prefilled
        // Picked again, the venue is nothing new to the performer: what they typed for it needs no question.
        return prefilled.copy(
            fee = prefilled.fee.copy(isKeepingRate = fee.isKeepingRate, isTypedBeforeVenue = fee.isTypedBeforeVenue),
        )
    }

    /**
     * The form for another venue, which keeps [rateCents] and whose last invoice was [last]: each value the performer has
     * not entered is the venue's, or empty. A rate ticked to be kept was meant for the venue before.
     */
    private fun prefilledFor(rateCents: Long?, last: LastInvoice?): InvoiceFormState = copy(
        fee = fee.forVenue(rateCents, last?.flatFeeCents).copy(isKeepingRate = false),
        eventName = if (eventName.isBlank() || eventName == prefilledGig.eventName) last?.eventName.orEmpty() else eventName,
        start = if (start == null || start == prefilledGig.start) last?.start else start,
        end = if (end == null || end == prefilledGig.end) last?.end else end,
        prefilledGig = PrefilledGig(last?.eventName, last?.start, last?.end),
    )

    /** The city of a new venue holds [text]. */
    fun afterVenueCityTyped(text: String): InvoiceFormState = withNewVenue { newVenue -> newVenue.copy(city = text) }

    /** The client field of a new venue holds [text], chosen as [afterVenueTyped] chooses a venue. */
    fun afterClientTyped(text: String, known: List<KnownClient>): InvoiceFormState {
        val match = known.singleOrNull { candidate -> candidate.client.name.isSameNameAs(text) }
        if (match != null) return afterClientPicked(match)
        return withNewVenue { newVenue ->
            val newClient = newVenue.client as? ClientChoice.New ?: ClientChoice.New()
            newVenue.copy(client = newClient.copy(name = text))
        }
    }

    /** The performer picked [picked] as the client of the new venue. */
    fun afterClientPicked(picked: KnownClient): InvoiceFormState =
        withNewVenue { newVenue -> newVenue.copy(client = ClientChoice.Known(picked)) }

    /** The [field] of a new client's address holds [text]. */
    fun afterClientAddressTyped(field: ClientAddressField, text: String): InvoiceFormState = withNewVenue { newVenue ->
        val newClient = newVenue.client as? ClientChoice.New ?: return@withNewVenue newVenue
        val edited = when (field) {
            ClientAddressField.STREET -> newClient.copy(street = text)
            ClientAddressField.POSTAL_CODE -> newClient.copy(postalCode = text)
            ClientAddressField.CITY -> newClient.copy(city = text)
        }
        newVenue.copy(client = edited)
    }

    /** The email address of a new client holds [text] ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)). */
    fun afterClientEmailTyped(text: String): InvoiceFormState = withNewVenue { newVenue ->
        val newClient = newVenue.client as? ClientChoice.New ?: return@withNewVenue newVenue
        newVenue.copy(client = newClient.copy(email = text))
    }

    /** Whom the email with the invoice goes to, or empty ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)). */
    val recipient: String
        get() = ownRecipient?.email ?: venue.clientEmail.trim()

    /**
     * The performer entered [text] as the recipient of this invoice's email. The known client's own address, entered
     * again, is no change ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)).
     */
    fun afterRecipientEntered(text: String): InvoiceFormState {
        val client = venue.knownClient ?: return this
        val email = text.trim()
        if (email == client.email) return copy(ownRecipient = null)
        return copy(ownRecipient = OwnRecipient(email, isKeptForClient = ownRecipient?.isKeptForClient == true))
    }

    /** The performer chose whether the client keeps the address entered for this invoice. */
    fun afterKeepingRecipientChosen(isKeeping: Boolean): InvoiceFormState =
        copy(ownRecipient = ownRecipient?.copy(isKeptForClient = isKeeping))

    fun afterEventNameTyped(text: String): InvoiceFormState = copy(eventName = text)

    fun afterGigDatePicked(date: LocalDate): InvoiceFormState = copy(gigDate = date, isGigDatePicked = true)

    fun afterStartPicked(time: LocalTime): InvoiceFormState = copy(start = time)

    fun afterEndPicked(time: LocalTime): InvoiceFormState = copy(end = time)

    fun afterInvoiceDatePicked(date: LocalDate): InvoiceFormState =
        copy(invoiceDate = date, isInvoiceDatePicked = true)

    /**
     * The form as it is on [today]: an invoice date the performer never picked is always today
     * ([REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053)).
     */
    fun datedOn(today: LocalDate): InvoiceFormState = if (isInvoiceDatePicked) this else copy(invoiceDate = today)

    /**
     * The performer changed the item line to [text], for this one invoice; the template stays as it is
     * ([REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006)).
     */
    fun afterItemLineEdited(text: String): InvoiceFormState {
        val basis = when (val choice = itemLineChoice) {
            ItemLineChoice.FromTemplate -> templateLine
            is ItemLineChoice.Edited -> choice.basis
        }
        return copy(itemLineChoice = ItemLineChoice.Edited(text, basis))
    }

    /** The performer dropped their own wording; the line follows the template again. */
    fun afterItemLineRebuilt(): InvoiceFormState = copy(itemLineChoice = ItemLineChoice.FromTemplate)

    fun afterFeeKindChosen(kind: FeeKind): InvoiceFormState = copy(fee = fee.afterKindChosen(kind))

    fun afterFeeTyped(text: String): InvoiceFormState = copy(fee = fee.afterTyped(text))

    fun afterKeepingRateChosen(isKeeping: Boolean): InvoiceFormState = copy(fee = fee.afterKeepingRateChosen(isKeeping))

    /** The performer overwrote the proposed number with [text]. */
    fun afterNumberTyped(text: String): InvoiceFormState = copy(typedNumber = text)

    /** The form at [shown], the screen the performer goes to. */
    fun at(shown: FormPart): InvoiceFormState = copy(part = shown)

    /** The performer opened the screen for the new venue from part 1; its empty fields are not named before its button. */
    fun afterNewVenueOpened(): InvoiceFormState = copy(part = FormPart.NEW_VENUE, checkedParts = checkedParts - FormPart.NEW_VENUE)

    /** The button of the part shown was tapped: from now on its empty fields are named. */
    fun afterPartChecked(): InvoiceFormState = copy(checkedParts = checkedParts + part)

    /** The performer tapped the button that generates: from now on every problem shows below its field. */
    fun afterGenerateTapped(): InvoiceFormState = copy(checkedParts = FormPart.entries.toSet(), isGenerateTapped = true)

    /** The number the field shows: the one typed, or else the next one for the invoice date's year. */
    fun number(issued: IssuedNumbers): String = typedNumber ?: issued.next(invoiceDate).toString()

    /** The hourly rate the venue keeps: a known venue's, or none for a new venue. */
    val venueRateCents: Long?
        get() = (venue as? VenueChoice.Known)?.venue?.hourlyRateCents

    /**
     * The venue's present rate in cents, if it has changed since it was pre-filled and the invoice is not charged at it
     * anyway; else null ([REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053)).
     */
    val changedVenueRateCents: Long?
        get() {
            val charged = fee.cents.takeIf { fee.kind == FeeKind.HOURLY } ?: return null
            val prefilled = fee.prefilledRateCents ?: return null
            return venueRateCents?.takeIf { rate -> rate != prefilled && rate != charged }
        }

    /** The performer took over the venue's present rate, which the note on a changed rate offers. */
    fun afterVenueRateTakenOver(): InvoiceFormState =
        venueRateCents?.let { rate -> copy(fee = fee.afterRateTakenOver(rate)) } ?: this

    /**
     * Whether the form offers to keep the typed rate for the venue: while the fee is hourly and its rate differs
     * from the venue's, also for a venue that keeps none. Not while the form says that the venue's own rate has changed
     * ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)).
     */
    val offersKeepingRate: Boolean
        get() = fee.kind == FeeKind.HOURLY && changedVenueRateCents == null &&
            fee.cents.let { rate -> rate != null && rate > 0 && rate != venueRateCents }

    /** The gig's length, once both times are set. */
    val gigLength: Duration?
        get() = timedGigOrNull()?.length

    /**
     * The fee an hourly rate gives for the gig, in cents, once the rate is an amount and both times are set
     * ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)).
     */
    val calculatedFeeCents: Long?
        get() {
            if (fee.kind != FeeKind.HOURLY) return null
            val rate = fee.cents ?: return null
            val gig = timedGigOrNull() ?: return null
            return Fee.Hourly(rate).centsFor(gig)
        }

    private fun withNewVenue(change: (VenueChoice.New) -> VenueChoice.New): InvoiceFormState {
        val newVenue = venue as? VenueChoice.New ?: return this
        return withVenue(change(newVenue))
    }

    /** The form for [next]. A recipient entered for this invoice was meant for the client before, so it goes with that client. */
    private fun withVenue(next: VenueChoice): InvoiceFormState = copy(
        venue = next,
        ownRecipient = ownRecipient.takeIf { next.knownClient?.id == venue.knownClient?.id },
    )

    /** What the item line shows for [placeholder] while some gig data may still be missing. */
    private fun valueOf(placeholder: ItemLinePlaceholder): String {
        val timedGig = timedGigOrNull()
        return when (placeholder) {
            ItemLinePlaceholder.EVENT -> eventName.orMissing()
            ItemLinePlaceholder.VENUE -> venue.name.orMissing()
            ItemLinePlaceholder.CITY -> venue.city.orMissing()
            ItemLinePlaceholder.DATE -> formatGermanDate(gigDate)
            ItemLinePlaceholder.START, ItemLinePlaceholder.END ->
                timedGig?.let(placeholder::valueFor) ?: clockTimeOrMissing(if (placeholder == ItemLinePlaceholder.START) start else end)
        }
    }

    /** The gig date and the times that are set, as the item line writes them, `18.12.2026`, `20:00`. */
    private fun gigDataTexts(): List<String> =
        listOf(formatGermanDate(gigDate)) + listOfNotNull(start, end).map(::formatGermanTime)

    /** The gig, once both times are known, so that the item line can name the next day and the change of clocks. */
    private fun timedGigOrNull(): Gig? {
        val knownStart = start ?: return null
        val knownEnd = end ?: return null
        return Gig(eventName, venue.name, venue.city, gigDate, knownStart, knownEnd)
    }

    companion object {
        /**
         * The empty form for an invoice started at [now]: the invoice dated today
         * ([REQ-013](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-013)), the gig
         * today from 18:00 on and yesterday before ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)).
         */
        fun startingAt(now: LocalDateTime, template: ItemLineTemplate): InvoiceFormState {
            val today = now.toLocalDate()
            val isEvening = !now.toLocalTime().isBefore(EVENING_START)
            return InvoiceFormState(
                template = template,
                gigDate = if (isEvening) today else today.minusDays(1),
                invoiceDate = today,
            )
        }
    }
}

private fun KnownVenue.matches(text: String): Boolean = name.containsIgnoringCase(text) || city.containsIgnoringCase(text)

private fun String.containsIgnoringCase(text: String): Boolean = contains(text.trim(), ignoreCase = true)

private fun String.isSameNameAs(text: String): Boolean = equals(text.trim(), ignoreCase = true)

private fun String.orMissing(): String = trim().ifEmpty { MISSING_VALUE_MARK }

/** `23:00 Uhr` for a time picked alone, before the other time says whether the clocks change. */
private fun clockTimeOrMissing(time: LocalTime?): String =
    time?.let { known -> "${formatGermanTime(known)} ${InvoiceTexts.CLOCK_SUFFIX}" } ?: MISSING_VALUE_MARK
