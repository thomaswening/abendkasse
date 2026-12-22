package io.github.thomaswening.abendkasse.profile

import io.github.thomaswening.abendkasse.invoice.PAST_MIDNIGHT_GIG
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

    /** [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022) */
    @Test
    fun `the default subject is filled as in the requirement's example`() {
        // Arrange
        val gig = PAST_MIDNIGHT_GIG

        // Act
        val email = EmailTemplates.DEFAULT.textFor("2026-003", gig)

        // Assert
        assertEquals("Rechnung 2026-003 – Example Night, 19.09.2026", email.subject)
    }

    /** [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022) */
    @Test
    fun `the default body names the invoice, the event, the venue and the date`() {
        // Arrange
        val gig = PAST_MIDNIGHT_GIG

        // Act
        val email = EmailTemplates.DEFAULT.textFor("2026-003", gig)

        // Assert
        val expected = "Guten Tag,\n\nanbei erhalten Sie meine Rechnung 2026-003 für „Example Night“, Club Example, " +
            "am 19.09.2026.\n\nMit freundlichen Grüßen"
        assertEquals(expected, email.body)
    }

    /** [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022) */
    @Test
    fun `an event name that looks like a placeholder stays as it is`() {
        // Arrange
        val gig = PAST_MIDNIGHT_GIG.copy(eventName = "{Datum}")

        // Act
        val email = EmailTemplates(subject = "{Veranstaltung}", body = "").textFor("2026-003", gig)

        // Assert
        assertEquals("{Datum}", email.subject)
    }
}
