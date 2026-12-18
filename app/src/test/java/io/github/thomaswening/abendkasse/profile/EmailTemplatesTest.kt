package io.github.thomaswening.abendkasse.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** Tests of [EmailTemplates] ([REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022)). */
class EmailTemplatesTest {

    /** [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022) */
    @Test
    fun `the default subject is the example of the requirement`() {
        // Act
        val subject = EmailTemplates.DEFAULT.subject

        // Assert
        assertEquals("Rechnung {Nummer} – {Veranstaltung}, {Datum}", subject)
    }

    /** [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022) */
    @Test
    fun `a template with the four placeholders is accepted`() {
        // Act
        val problem = EmailTemplates.problemWith("{Nummer} {Veranstaltung} {Datum} {Veranstaltungsort}")

        // Assert
        assertNull(problem)
    }

    /** [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022) */
    @Test
    fun `a misspelt placeholder is named as unknown`() {
        // Act
        val problem = EmailTemplates.problemWith("Rechnung {Numer}")

        // Assert
        assertEquals(PatternProblem.UnknownPlaceholders(listOf("{Numer}")), problem)
    }

    /** [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022) */
    @Test
    fun `templates with an unknown placeholder cannot be made`() {
        // Act and assert
        assertThrows(IllegalArgumentException::class.java) { EmailTemplates(subject = "{Stadt}", body = "") }
    }
}
