package io.github.thomaswening.abendkasse.profile

import java.math.BigInteger

/** The shortest and longest IBAN of any country (ISO 13616). */
private const val MIN_IBAN_LENGTH = 15
private const val MAX_IBAN_LENGTH = 34

/** The country code and the two check digits move to the end before the check. */
private const val CHECKED_PREFIX_LENGTH = 4

/** A valid IBAN leaves this remainder when divided by [IBAN_MODULUS] (ISO 7064, MOD 97-10). */
private val VALID_REMAINDER = BigInteger.ONE
private val IBAN_MODULUS = BigInteger.valueOf(97)

/** Two letters for the country, two check digits, then letters and digits. */
private val IBAN_SHAPE = Regex("""[A-Z]{2}[0-9]{2}[A-Z0-9]+""")

private const val IBAN_GROUP_LENGTH = 4
private const val IBAN_GROUP_SEPARATOR = " "

/** [text] without spaces, in capitals: `DE89370400440532013000`. */
private fun compactIban(text: String): String = text.filterNot(Char::isWhitespace).uppercase()

/**
 * Whether [text] is an IBAN whose check digits fit: a typo in one digit, or two digits swapped, is found.
 * Spaces and small letters are allowed.
 */
internal fun isValidIban(text: String): Boolean {
    val iban = compactIban(text)
    if (iban.length !in MIN_IBAN_LENGTH..MAX_IBAN_LENGTH || !IBAN_SHAPE.matches(iban)) return false
    val rearranged = iban.drop(CHECKED_PREFIX_LENGTH) + iban.take(CHECKED_PREFIX_LENGTH)
    // Each letter counts as a number from 10 (A) to 35 (Z), which Character.digit with radix 36 gives.
    val digits = rearranged.map { character -> Character.digit(character, Character.MAX_RADIX) }.joinToString("")
    return BigInteger(digits).mod(IBAN_MODULUS) == VALID_REMAINDER
}

/** [text] in groups of four as printed on the invoice: `DE89 3704 0044 0532 0130 00`. */
internal fun formatIban(text: String): String =
    compactIban(text).chunked(IBAN_GROUP_LENGTH).joinToString(IBAN_GROUP_SEPARATOR)
