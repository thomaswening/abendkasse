package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.database.FormPart
import io.github.thomaswening.abendkasse.database.KnownClient
import io.github.thomaswening.abendkasse.database.KnownVenue
import io.github.thomaswening.abendkasse.database.isSameNameAs
import io.github.thomaswening.abendkasse.invoice.Client
import io.github.thomaswening.abendkasse.invoice.Fee
import io.github.thomaswening.abendkasse.invoice.Gig
import io.github.thomaswening.abendkasse.invoice.InvoiceTexts
import io.github.thomaswening.abendkasse.invoice.IssuedNumbers
import io.github.thomaswening.abendkasse.invoice.ItemLinePlaceholder
import io.github.thomaswening.abendkasse.invoice.ItemLineTemplate
import io.github.thomaswening.abendkasse.invoice.PostalAddress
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
 * The venue of the invoice: one abendkasse knows, or a new one with the city it asks for
 * ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)).
 */
internal sealed interface VenueChoice {
    val name: String
    val city: String

    /** The id of a venue abendkasse knows, or null. */
    val id: Long?

    data class Known(val venue: KnownVenue) : VenueChoice {
        override val name: String
            get() = venue.name
        override val city: String
            get() = venue.city
        override val id: Long
            get() = venue.id
    }

    /** [clash] says why the venue cannot be told from the stored ones, or is null. */
    data class New(override val name: String = "", override val city: String = "", val clash: VenueClash? = null) : VenueChoice {
        override val id: Long?
            get() = null
    }
}

/** Why a new venue cannot be told from the stored ones, which name and city together identify ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)). */
internal enum class VenueClash {
    /** Several stored venues have the typed name, and the performer has not said which one is meant. */
    SEVERAL_HAVE_THE_NAME,

    /** A stored venue has the same name and the same city. */
    NAME_AND_CITY_STORED,
}

/** The client of the invoice: one abendkasse knows, or a new one with name, address and, if it has one, [email]. */
internal sealed interface ClientChoice {
    val name: String

    /** The address invoices go to, or empty ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)). */
    val email: String

    /** The id of a client abendkasse knows, or null. */
    val id: Long?

    /** The client as the invoice shows it, every text without its leading and trailing spaces. */
    val client: Client

    data class Known(val known: KnownClient) : ClientChoice {
        override val name: String
            get() = known.client.name
        override val email: String
            get() = known.email
        override val id: Long
            get() = known.id
        override val client: Client
            get() = known.client
    }

    data class New(
        override val name: String = "",
        val street: String = "",
        val postalCode: String = "",
        val city: String = "",
        override val email: String = "",
    ) : ClientChoice {
        override val id: Long?
            get() = null
        override val client: Client
            get() = Client(name.trim(), PostalAddress(street.trim(), postalCode.trim(), city.trim()))
    }
}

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
 * ([REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053)). [prefilled] is what the venue's last
 * invoice filled in ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)).
 * [correction] says which invoice the form corrects, or is null for a new one
 * ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)).
 */
internal data class InvoiceFormState(
    val template: ItemLineTemplate,
    val gigDate: LocalDate,
    val invoiceDate: LocalDate,
    val venue: VenueChoice = VenueChoice.New(),
    val client: ClientChoice = ClientChoice.New(),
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
    val prefilled: PrefilledFromVenue = PrefilledFromVenue(),
    val correction: Correction? = null,
) {
    /**
     * Whether the performer has entered anything, or changed anything of the invoice they correct, so that there is a draft
     * to keep ([REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051),
     * [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)).
     */
    val hasEntries: Boolean
        get() {
            if (correction != null) return !toDraftContent().hasSameEntriesAs(correction.untouched)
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
     * The venues to offer for what is typed into the venue field, in the order [remembered] has them: all of them while
     * the field is empty or holds a known venue, else those whose name or city contains the typed text
     * ([REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)).
     */
    fun venueSuggestions(remembered: Remembered): List<KnownVenue> = when (venue) {
        is VenueChoice.Known -> remembered.venues
        is VenueChoice.New -> remembered.venues.filter { candidate -> candidate.matches(venue.name) }
    }

    /** The clients to offer, as [venueSuggestions] does for venues; those already invoiced for the venue come first. */
    fun clientSuggestions(remembered: Remembered): List<KnownClient> {
        val clients = remembered.clientsFor(venue.id)
        return when (client) {
            is ClientChoice.Known -> clients
            is ClientChoice.New -> clients.filter { candidate -> candidate.client.name.containsIgnoringCase(client.name) }
        }
    }

    /**
     * The venue field holds [text]. If it is the name of exactly one venue in [remembered], that venue is chosen. If it
     * is the name of several, the performer has to pick one or start a new one. Otherwise the venue is a new one. It
     * keeps the city typed for it so far.
     */
    fun afterVenueTyped(text: String, remembered: Remembered): InvoiceFormState {
        val matches = remembered.venues.filter { candidate -> candidate.name.isSameNameAs(text) }
        if (matches.size == 1) return afterVenuePicked(matches.single(), remembered)
        val city = (venue as? VenueChoice.New)?.city.orEmpty()
        val clash = VenueClash.SEVERAL_HAVE_THE_NAME.takeIf { matches.isNotEmpty() }
        return withVenue(VenueChoice.New(name = text, city = city, clash = clash), remembered)
    }

    /** Whether a stored venue has the name in the venue field, so that a new one of that name has to be asked for. */
    fun isVenueNameStored(remembered: Remembered): Boolean =
        remembered.venues.any { candidate -> candidate.name.isSameNameAs(venue.name) }

    /**
     * The performer asked for a new venue with the name in the venue field, which a stored one has too: the form at the
     * screen for its details ([REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)).
     */
    fun afterNamesakeStarted(remembered: Remembered): InvoiceFormState =
        withVenue(VenueChoice.New(name = venue.name.trim()), remembered).afterDetailsOpened()

    /** The performer picked [picked] from the list. */
    fun afterVenuePicked(picked: KnownVenue, remembered: Remembered): InvoiceFormState =
        withVenue(VenueChoice.Known(picked), remembered)

    /**
     * The form for [chosen]: each value the performer has not entered, the client included, is the one of the venue's last
     * invoice, or empty. What an earlier venue filled in goes with it
     * ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015)).
     */
    private fun withVenue(chosen: VenueChoice, remembered: Remembered): InvoiceFormState {
        val proposed = remembered.prefilledFor(chosen.id)
        return copy(
            venue = chosen,
            client = if (isClientEntered) client else remembered.client(proposed.clientId)?.let(ClientChoice::Known) ?: ClientChoice.New(),
            eventName = if (eventName.isBlank() || eventName == prefilled.eventName) proposed.eventName.orEmpty() else eventName,
            start = if (start == null || start == prefilled.start) proposed.start else start,
            end = if (end == null || end == prefilled.end) proposed.end else end,
            prefilled = proposed,
        ).withSuggestedFee(remembered)
    }

    /** Whether the performer chose or typed the client, other than the one that was pre-filled. */
    private val isClientEntered: Boolean
        get() = when (client) {
            is ClientChoice.Known -> client.id != prefilled.clientId
            is ClientChoice.New -> client != ClientChoice.New()
        }

    /** The form with the fee the last invoice for its client suggests, unless the performer typed one. */
    private fun withSuggestedFee(remembered: Remembered): InvoiceFormState =
        copy(fee = fee.withSuggestion(remembered.suggestedFee(client.id, venue.id)))

    /** The city of a new venue holds [text]; [remembered] tells whether a stored venue has the same name and city. */
    fun afterVenueCityTyped(text: String, remembered: Remembered): InvoiceFormState {
        val newVenue = venue as? VenueChoice.New ?: return this
        val isStored = remembered.venues.any { candidate -> candidate.isAt(newVenue.name, text) }
        return copy(venue = newVenue.copy(city = text, clash = VenueClash.NAME_AND_CITY_STORED.takeIf { isStored }))
    }

    /** The client field holds [text], chosen as [afterVenueTyped] chooses a venue. */
    fun afterClientTyped(text: String, remembered: Remembered): InvoiceFormState {
        val match = remembered.clients.singleOrNull { candidate -> candidate.client.name.isSameNameAs(text) }
        if (match != null) return afterClientPicked(match, remembered)
        val newClient = client as? ClientChoice.New ?: ClientChoice.New()
        return copy(client = newClient.copy(name = text)).withSuggestedFee(remembered)
    }

    /** The performer picked [picked] as the client, for this invoice; the fee suggested is this client's. */
    fun afterClientPicked(picked: KnownClient, remembered: Remembered): InvoiceFormState =
        copy(client = ClientChoice.Known(picked)).withSuggestedFee(remembered)

    /**
     * The performer changed the stored client of this invoice in its own editor: the form shows it as [changed]. The fee
     * stays, because it is still the same client ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)).
     */
    fun afterClientEdited(changed: KnownClient): InvoiceFormState =
        if (client.id == changed.id) copy(client = ClientChoice.Known(changed)) else this

    /** The [field] of a new client's address holds [text]. */
    fun afterClientAddressTyped(field: ClientAddressField, text: String): InvoiceFormState = withNewClient { newClient ->
        when (field) {
            ClientAddressField.STREET -> newClient.copy(street = text)
            ClientAddressField.POSTAL_CODE -> newClient.copy(postalCode = text)
            ClientAddressField.CITY -> newClient.copy(city = text)
        }
    }

    /** The email address of a new client holds [text] ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)). */
    fun afterClientEmailTyped(text: String): InvoiceFormState = withNewClient { newClient -> newClient.copy(email = text) }

    /** Whom the email with the invoice goes to, or empty ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)). */
    val recipient: String
        get() = client.email.trim()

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

    /** The performer overwrote the proposed number with [text]. */
    fun afterNumberTyped(text: String): InvoiceFormState = copy(typedNumber = text)

    /**
     * The performer chose whether the correction keeps the number or takes the next one
     * ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)).
     */
    fun afterNumberKept(isKept: Boolean): InvoiceFormState = copy(correction = correction?.copy(keepsNumber = isKept))

    /** The performer said whether the first version was sent, which decides on the note of a kept number. */
    fun afterAlreadySent(isSent: Boolean): InvoiceFormState = copy(correction = correction?.copy(isAlreadySent = isSent))

    /** The form at [shown], the screen the performer goes to. */
    fun at(shown: FormPart): InvoiceFormState = copy(part = shown)

    /** The performer opened the screen for the details from part 1; its empty fields are not named before its button. */
    fun afterDetailsOpened(): InvoiceFormState = copy(part = FormPart.NEW_VENUE, checkedParts = checkedParts - FormPart.NEW_VENUE)

    /** The button of the part shown was tapped: from now on its empty fields are named. */
    fun afterPartChecked(): InvoiceFormState = copy(checkedParts = checkedParts + part)

    /** The performer tapped the button that generates: from now on every problem shows below its field. */
    fun afterGenerateTapped(): InvoiceFormState = copy(checkedParts = FormPart.entries.toSet(), isGenerateTapped = true)

    /** The invoice's number: the one a correction keeps, the one typed, or else the next one for the invoice date's year. */
    fun number(issued: IssuedNumbers): String =
        correction?.takeIf { kept -> kept.keepsNumber }?.corrected?.number?.toString() ?: typedNumber ?: issued.next(invoiceDate).toString()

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

    private fun withNewClient(change: (ClientChoice.New) -> ClientChoice.New): InvoiceFormState {
        val newClient = client as? ClientChoice.New ?: return this
        return copy(client = change(newClient))
    }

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

private fun String.orMissing(): String = trim().ifEmpty { MISSING_VALUE_MARK }

/** `23:00 Uhr` for a time picked alone, before the other time says whether the clocks change. */
private fun clockTimeOrMissing(time: LocalTime?): String =
    time?.let { known -> "${formatGermanTime(known)} ${InvoiceTexts.CLOCK_SUFFIX}" } ?: MISSING_VALUE_MARK
