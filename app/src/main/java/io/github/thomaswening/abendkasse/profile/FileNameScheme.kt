package io.github.thomaswening.abendkasse.profile

import io.github.thomaswening.abendkasse.invoice.ANY_PLACEHOLDER_TOKEN
import io.github.thomaswening.abendkasse.invoice.Gig
import io.github.thomaswening.abendkasse.invoice.ItemLinePlaceholder
import io.github.thomaswening.abendkasse.invoice.Performer
import io.github.thomaswening.abendkasse.invoice.unknownPlaceholderTokens
import java.text.Normalizer

private const val PDF_EXTENSION = ".pdf"
private const val PART_SEPARATOR = "_"
private const val INVOICE_WORD = "Rechnung"

/** Ends the name of an invoice that says it replaces another, so that it lies next to the first one ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)). */
private const val CORRECTED_SUFFIX = "_berichtigt"

/** What replaces a space or a character that a file name cannot hold. */
private const val REPLACEMENT = "-"

/** Letters spelt out as German does without umlauts ([REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020)). */
private val GERMAN_LETTERS = mapOf(
    "ä" to "ae", "ö" to "oe", "ü" to "ue",
    "Ä" to "Ae", "Ö" to "Oe", "Ü" to "Ue",
    "ß" to "ss",
)

/** The accents that Unicode's decomposition splits off a letter, `é` into `e` and an accent. */
private val ACCENTS = Regex("""\p{M}+""")

/** Whitespace, and the characters Windows, Android or Google Drive refuse in a file name. */
private val NOT_IN_FILE_NAMES = Regex("""[\s\\/:*?"<>|]""")

/** The gig's placeholders an own pattern may use besides [NUMBER_TOKEN]. */
private val GIG_PLACEHOLDERS = listOf(
    ItemLinePlaceholder.DATE,
    ItemLinePlaceholder.EVENT,
    ItemLinePlaceholder.VENUE,
    ItemLinePlaceholder.CITY,
)

/**
 * How the PDF of an invoice is named, chosen in the profile from three presets
 * ([REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020)).
 * Every name contains the invoice number.
 */
internal sealed interface FileNameScheme {

    /**
     * The file name for the invoice [number] of [gig] by [performer], ending in `.pdf`, with umlauts spelt
     * out, accents dropped and spaces as `-`. The name of a [isCorrected] invoice ends in `_berichtigt.pdf`.
     */
    fun fileName(number: String, gig: Gig, performer: Performer, isCorrected: Boolean = false): String {
        val suffix = if (isCorrected) CORRECTED_SUFFIX else ""
        return safeForFileNames(stem(number, gig, performer)) + suffix + PDF_EXTENSION
    }

    /** The name before the extension, as the scheme builds it. */
    fun stem(number: String, gig: Gig, performer: Performer): String

    /** `Rechnung_2026-003_Club-Example.pdf`, the default. */
    data object NumberAndVenue : FileNameScheme {
        override fun stem(number: String, gig: Gig, performer: Performer): String =
            listOf(INVOICE_WORD, number, gig.venueName).joinToString(PART_SEPARATOR)
    }

    /** `DJ-Example_2026-003_Club-Example.pdf`, with the legal name where no stage name is set. */
    data object StageNameNumberAndVenue : FileNameScheme {
        override fun stem(number: String, gig: Gig, performer: Performer): String {
            val name = performer.stageName.ifBlank { performer.name }
            return listOf(name, number, gig.venueName).joinToString(PART_SEPARATOR)
        }
    }

    /**
     * The performer's own [pattern], such as `{Nummer}_{Datum}_{Veranstaltungsort}`. A `.pdf` at its end is
     * not doubled. Throws [IllegalArgumentException] for a pattern that [problemWith] refuses.
     */
    data class Own(val pattern: String) : FileNameScheme {
        init {
            require(problemWith(pattern) == null) { "The file-name pattern $pattern is refused: ${problemWith(pattern)}." }
        }

        override fun stem(number: String, gig: Gig, performer: Performer): String =
            ANY_PLACEHOLDER_TOKEN.replace(pattern.removeSuffix(PDF_EXTENSION)) { match ->
                if (match.value == NUMBER_TOKEN) number else gigPlaceholderOf(match.value).valueFor(gig)
            }

        private fun gigPlaceholderOf(token: String): ItemLinePlaceholder =
            GIG_PLACEHOLDERS.single { placeholder -> placeholder.token == token }

        companion object {
            /** Every placeholder an own pattern may use. */
            val KNOWN_TOKENS = listOf(NUMBER_TOKEN) + GIG_PLACEHOLDERS.map { placeholder -> placeholder.token }

            /** Why [pattern] cannot name a file, or `null` if it can. */
            fun problemWith(pattern: String): PatternProblem? {
                val unknownTokens = unknownPlaceholderTokens(pattern, KNOWN_TOKENS)
                return when {
                    unknownTokens.isNotEmpty() -> PatternProblem.UnknownPlaceholders(unknownTokens)
                    NUMBER_TOKEN !in pattern -> PatternProblem.MissingNumber
                    else -> null
                }
            }
        }
    }
}

/**
 * [text] as part of a file name: umlauts and `ß` spelt out, other accented letters by their base letter, spaces
 * and forbidden characters as `-` ([REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020)).
 */
internal fun safeForFileNames(text: String): String {
    val spelt = GERMAN_LETTERS.entries.fold(text) { partial, (letter, spelling) -> partial.replace(letter, spelling) }
    val withoutAccents = ACCENTS.replace(Normalizer.normalize(spelt, Normalizer.Form.NFD), "")
    return NOT_IN_FILE_NAMES.replace(withoutAccents, REPLACEMENT)
}
