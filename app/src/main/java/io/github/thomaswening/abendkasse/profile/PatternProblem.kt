package io.github.thomaswening.abendkasse.profile

import io.github.thomaswening.abendkasse.invoice.placeholderToken

/** `{Nummer}`, the invoice number in the file-name pattern and the email templates. */
internal val NUMBER_TOKEN = placeholderToken("Nummer")

/** Why abendkasse refuses a template or a file-name pattern the performer typed. */
internal sealed interface PatternProblem {
    /** Words in curly braces that are no placeholder, such as a misspelt `{Datun}`. */
    data class UnknownPlaceholders(val tokens: List<String>) : PatternProblem

    /**
     * An own file-name pattern without [NUMBER_TOKEN]
     * ([REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020)).
     */
    data object MissingNumber : PatternProblem
}
