package io.github.thomaswening.abendkasse.invoice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** The item line, built from a template and the gig data. */
class ItemLineTemplateTest {

    /** [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006), example */
    @Test
    fun `the default template gives the item line of the requirements' example`() {
        // Act
        val itemLine = ItemLineTemplate.DEFAULT.fill(PAST_MIDNIGHT_GIG)

        // Assert
        assertEquals(
            "DJ-Tätigkeit am 19.09.2026, von 23:00 Uhr bis 20.09.2026 um 01:00 Uhr, „Example Night“, Club Example, Hamburg",
            itemLine,
        )
    }

    /** [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006) */
    @Test
    fun `an evening gig's item line names its date once`() {
        // Act
        val itemLine = ItemLineTemplate.DEFAULT.fill(EVENING_GIG)

        // Assert
        assertEquals("DJ-Tätigkeit am 14.08.2026, von 20:00 Uhr bis 23:00 Uhr, „Example Lounge“, Bar Example, Köln", itemLine)
    }

    /** [REQ-007](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-007) */
    @Test
    fun `the end of a gig past midnight names the day it ends`() {
        // Arrange
        val template = ItemLineTemplate("bis {Ende}")

        // Act
        val itemLine = template.fill(PAST_MIDNIGHT_GIG)

        // Assert
        assertEquals("bis 20.09.2026 um 01:00", itemLine)
    }

    /** [REQ-003](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-003) */
    @Test
    fun `another performer's template gives their own wording`() {
        // Arrange
        val template = ItemLineTemplate("Livemusik am {Datum} ab {Beginn} Uhr im {Veranstaltungsort}, {Stadt}")

        // Act
        val itemLine = template.fill(EVENING_GIG)

        // Assert
        assertEquals("Livemusik am 14.08.2026 ab 20:00 Uhr im Bar Example, Köln", itemLine)
    }

    /** [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006) */
    @Test
    fun `a placeholder's value is not filled in again`() {
        // Arrange
        val gig = EVENING_GIG.copy(eventName = "Nacht in {Stadt}")

        // Act
        val itemLine = ItemLineTemplate("{Veranstaltung}").fill(gig)

        // Assert
        assertEquals("Nacht in {Stadt}", itemLine)
    }

    /** [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006) */
    @Test
    fun `a misspelt placeholder is refused`() {
        // Act and assert
        assertThrows(IllegalArgumentException::class.java) { ItemLineTemplate("DJ-Tätigkeit am {Dartum}") }
    }
}
