package io.github.thomaswening.abendkasse.profile

import io.github.thomaswening.abendkasse.invoice.INVENTED_PERFORMER
import io.github.thomaswening.abendkasse.invoice.PAST_MIDNIGHT_GIG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

private const val NUMBER = "2026-003"
private val PERFORMER_WITHOUT_STAGE_NAME = INVENTED_PERFORMER.copy(stageName = "")
private val GIG_WITH_UMLAUTS = PAST_MIDNIGHT_GIG.copy(venueName = "Großer Saal Köln")

/** Tests of [FileNameScheme] and [safeForFileNames] ([REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020)). */
class FileNameSchemeTest {

    /** [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020) */
    @Test
    fun `the default names the file by invoice, number and venue`() {
        // Act
        val name = FileNameScheme.NumberAndVenue.fileName(NUMBER, PAST_MIDNIGHT_GIG, INVENTED_PERFORMER)

        // Assert
        assertEquals("Rechnung_2026-003_Club-Example.pdf", name)
    }

    /** [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020) */
    @Test
    fun `the stage-name preset starts with the stage name`() {
        // Act
        val name = FileNameScheme.StageNameNumberAndVenue.fileName(NUMBER, PAST_MIDNIGHT_GIG, INVENTED_PERFORMER)

        // Assert
        assertEquals("DJ-Example_2026-003_Club-Example.pdf", name)
    }

    /** [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020) */
    @Test
    fun `the stage-name preset uses the legal name where no stage name is set`() {
        // Act
        val name = FileNameScheme.StageNameNumberAndVenue.fileName(NUMBER, PAST_MIDNIGHT_GIG, PERFORMER_WITHOUT_STAGE_NAME)

        // Assert
        assertEquals("Max-Mustermann_2026-003_Club-Example.pdf", name)
    }

    /** [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020) */
    @Test
    fun `an own pattern fills in its placeholders`() {
        // Arrange
        val scheme = FileNameScheme.Own("{Nummer}_{Datum}_{Veranstaltungsort}")

        // Act
        val name = scheme.fileName(NUMBER, PAST_MIDNIGHT_GIG, INVENTED_PERFORMER)

        // Assert
        assertEquals("2026-003_19.09.2026_Club-Example.pdf", name)
    }

    /** [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020) */
    @Test
    fun `an own pattern ending in pdf gets no second extension`() {
        // Arrange
        val scheme = FileNameScheme.Own("{Nummer}.pdf")

        // Act
        val name = scheme.fileName(NUMBER, PAST_MIDNIGHT_GIG, INVENTED_PERFORMER)

        // Assert
        assertEquals("2026-003.pdf", name)
    }

    /** [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020) */
    @Test
    fun `an own pattern without the number is refused`() {
        // Act
        val problem = FileNameScheme.Own.problemWith("{Datum}_{Veranstaltungsort}")

        // Assert
        assertEquals(PatternProblem.MissingNumber, problem)
    }

    /** [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020) */
    @Test
    fun `an own pattern with an unknown placeholder is refused`() {
        // Act
        val problem = FileNameScheme.Own.problemWith("{Nummer}_{venue}")

        // Assert
        assertEquals(PatternProblem.UnknownPlaceholders(listOf("{venue}")), problem)
    }

    /** [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020) */
    @Test
    fun `an own pattern with the number and known placeholders is accepted`() {
        // Act
        val problem = FileNameScheme.Own.problemWith("{Nummer}_{Datum}_{Veranstaltung}_{Veranstaltungsort}_{Stadt}")

        // Assert
        assertNull(problem)
    }

    /** [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020) */
    @Test
    fun `a refused own pattern cannot be made`() {
        // Act and assert
        assertThrows(IllegalArgumentException::class.java) { FileNameScheme.Own("{Datum}") }
    }

    /** [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020), example */
    @Test
    fun `umlauts and sharp s are spelt out and spaces become hyphens`() {
        // Act
        val name = FileNameScheme.NumberAndVenue.fileName(NUMBER, GIG_WITH_UMLAUTS, INVENTED_PERFORMER)

        // Assert
        assertEquals("Rechnung_2026-003_Grosser-Saal-Koeln.pdf", name)
    }

    /** [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020) */
    @Test
    fun `capital umlauts are spelt with a capital`() {
        // Act
        val safe = safeForFileNames("Äpfel Öl Übung")

        // Assert
        assertEquals("Aepfel-Oel-Uebung", safe)
    }

    /** [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020) */
    @Test
    fun `other accented letters lose their accent`() {
        // Act
        val safe = safeForFileNames("Café Señor")

        // Assert
        assertEquals("Cafe-Senor", safe)
    }

    /** [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020) */
    @Test
    fun `characters a file name cannot hold become hyphens`() {
        // Act
        val safe = safeForFileNames("A/B:C*D?E")

        // Assert
        assertEquals("A-B-C-D-E", safe)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `the file name of a corrected invoice ends in berichtigt`() {
        // Act
        val name = FileNameScheme.NumberAndVenue.fileName(NUMBER, PAST_MIDNIGHT_GIG, INVENTED_PERFORMER, isCorrected = true)

        // Assert
        assertEquals("Rechnung_2026-003_Club-Example_berichtigt.pdf", name)
    }

    /** [REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039) */
    @Test
    fun `an own pattern ending in pdf puts berichtigt before the extension`() {
        // Act
        val name = FileNameScheme.Own("{Nummer}.pdf").fileName(NUMBER, PAST_MIDNIGHT_GIG, INVENTED_PERFORMER, isCorrected = true)

        // Assert
        assertEquals("2026-003_berichtigt.pdf", name)
    }
}
