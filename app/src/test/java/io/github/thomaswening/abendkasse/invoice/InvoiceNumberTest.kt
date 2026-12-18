package io.github.thomaswening.abendkasse.invoice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Tests of [InvoiceNumber]: how a number is written ([REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012)). */
class InvoiceNumberTest {

    /** [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `a counter below 1000 is written with three digits`() {
        // Act
        val text = InvoiceNumber(2026, 3).toString()

        // Assert
        assertEquals("2026-003", text)
    }

    /** [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `a counter from 1000 on is written with as many digits as it has`() {
        // Act
        val text = InvoiceNumber(2026, 1000).toString()

        // Assert
        assertEquals("2026-1000", text)
    }

    /** [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `the number after 999 is 1000 in the same year`() {
        // Act
        val next = InvoiceNumber(2026, 999).next()

        // Assert
        assertEquals(InvoiceNumber(2026, 1000), next)
    }

    /** [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `a number of the form YYYY-NNN is read as its year and counter`() {
        // Act
        val number = InvoiceNumber.parse("2026-042")

        // Assert
        assertEquals(InvoiceNumber(2026, 42), number)
    }

    /** [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `a four-digit counter from 1000 on is read`() {
        // Act
        val number = InvoiceNumber.parse("2026-1000")

        // Assert
        assertEquals(InvoiceNumber(2026, 1000), number)
    }
}

/** Texts that are not invoice numbers of the form `YYYY-NNN` ([REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012)). */
@RunWith(Parameterized::class)
class InvoiceNumberRefusedTest(private val text: String, private val why: String) {

    /** [REQ-012](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-012) */
    @Test
    fun `a text not of the form YYYY-NNN is not a number`() {
        // Act
        val number = InvoiceNumber.parse(text)

        // Assert
        assertNull(why, number)
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}: {1}")
        fun texts(): List<Array<String>> = listOf(
            arrayOf("2026-03", "two digits of the counter"),
            arrayOf("2026-0005", "a leading zero before three digits"),
            arrayOf("2026-000", "counter zero"),
            arrayOf("26-003", "two digits of the year"),
            arrayOf("0999-003", "a year below 1000"),
            arrayOf("2026/003", "a slash instead of the hyphen"),
            arrayOf(" 2026-003", "a space before it"),
            arrayOf("2026-003a", "a letter after it"),
            arrayOf("", "nothing"),
        )
    }
}
