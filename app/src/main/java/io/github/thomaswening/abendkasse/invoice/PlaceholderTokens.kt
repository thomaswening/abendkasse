package io.github.thomaswening.abendkasse.invoice

private const val TOKEN_START = "{"
private const val TOKEN_END = "}"

/**
 * Any text in curly braces, so that a misspelt placeholder is found, not printed. Both braces are escaped:
 * Android's regular expressions refuse a bare closing brace, which the JVM of the unit tests accepts.
 */
internal val ANY_PLACEHOLDER_TOKEN = Regex("""\{[^{}]*\}""")

/** How a placeholder called [name] is written in a template, `{Datum}`. */
internal fun placeholderToken(name: String): String = "$TOKEN_START$name$TOKEN_END"

/**
 * The words in curly braces in [text] that are not among [knownTokens], in the order they appear. The item line,
 * the email templates and the file-name pattern share the placeholder names
 * ([REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020),
 * [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022)).
 */
internal fun unknownPlaceholderTokens(text: String, knownTokens: Collection<String>): List<String> =
    ANY_PLACEHOLDER_TOKEN.findAll(text).map { match -> match.value }.filterNot { token -> token in knownTokens }.toList()
