package io.github.thomaswening.abendkasse.profile

import io.github.thomaswening.abendkasse.invoice.ANY_PLACEHOLDER_TOKEN
import io.github.thomaswening.abendkasse.invoice.Gig
import io.github.thomaswening.abendkasse.invoice.ItemLinePlaceholder
import io.github.thomaswening.abendkasse.invoice.unknownPlaceholderTokens

/** The placeholders of the gig that a template may use besides [NUMBER_TOKEN]. */
private val GIG_PLACEHOLDERS = listOf(ItemLinePlaceholder.EVENT, ItemLinePlaceholder.DATE, ItemLinePlaceholder.VENUE)

/** The subject and the body of one email, as the performer finds them in the email app. */
internal data class EmailText(val subject: String, val body: String)

/**
 * The subject and the body of the email that carries the invoice, with placeholders for the invoice number,
 * the event, the gig's date and the venue
 * ([REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022)).
 * Throws [IllegalArgumentException] for a word in curly braces that is no placeholder.
 */
internal data class EmailTemplates(val subject: String, val body: String) {
    init {
        require(problemWith(subject) == null && problemWith(body) == null) {
            "The email templates have placeholders that do not exist. Known: $KNOWN_TOKENS."
        }
    }

    /** The email for the invoice [number] of [gig], with every placeholder replaced by its value. */
    fun textFor(number: String, gig: Gig): EmailText = EmailText(filled(subject, number, gig), filled(body, number, gig))

    /** In one pass, so that an event name that itself contains `{Datum}` stays as it is. */
    private fun filled(template: String, number: String, gig: Gig): String = ANY_PLACEHOLDER_TOKEN.replace(template) { match ->
        if (match.value == NUMBER_TOKEN) {
            number
        } else {
            GIG_PLACEHOLDERS.single { placeholder -> placeholder.token == match.value }.valueFor(gig)
        }
    }

    companion object {
        /** The placeholders of [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022). */
        val KNOWN_TOKENS = listOf(NUMBER_TOKEN) + GIG_PLACEHOLDERS.map { placeholder -> placeholder.token }

        /**
         * The templates a new profile starts with. The subject is the example of
         * [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022). The body
         * has no signature, because the email app adds the performer's own.
         */
        val DEFAULT = EmailTemplates(
            subject = "Rechnung {Nummer} – {Veranstaltung}, {Datum}",
            body = "Guten Tag,\n\nanbei erhalten Sie meine Rechnung {Nummer} für „{Veranstaltung}“, " +
                "{Veranstaltungsort}, am {Datum}.\n\nMit freundlichen Grüßen",
        )

        /** Why [template] cannot be a subject or body, or `null` if it can. */
        fun problemWith(template: String): PatternProblem? =
            unknownPlaceholderTokens(template, KNOWN_TOKENS)
                .takeIf { tokens -> tokens.isNotEmpty() }
                ?.let { tokens -> PatternProblem.UnknownPlaceholders(tokens) }
    }
}
