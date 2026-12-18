package io.github.thomaswening.abendkasse.settings

import io.github.thomaswening.abendkasse.invoice.INVENTED_PROFILE
import io.github.thomaswening.abendkasse.profile.FileNameScheme
import io.github.thomaswening.abendkasse.profile.PatternProblem
import org.junit.Assert.assertEquals
import org.junit.Test

private val DEFAULT_DRAFT = SettingsDraft.of(INVENTED_PROFILE)

/** Tests of [SettingsDraft]: the settings as the performer edits them. */
class SettingsDraftTest {

    /** [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020) */
    @Test
    fun `an own file-name pattern without the number is refused`() {
        // Arrange
        val draft = DEFAULT_DRAFT.copy(fileNameChoice = FileNameChoice.OWN, fileNamePattern = "{Datum}_{Veranstaltungsort}")

        // Act
        val problems = draft.problems

        // Assert
        assertEquals(mapOf(SettingsField.FILE_NAME_PATTERN to PatternProblem.MissingNumber), problems)
    }

    /** [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020) */
    @Test
    fun `a pattern left behind while a preset is chosen is not checked`() {
        // Arrange
        val draft = DEFAULT_DRAFT.copy(fileNameChoice = FileNameChoice.NUMBER_AND_VENUE, fileNamePattern = "{Datum}")

        // Act
        val problems = draft.problems

        // Assert
        assertEquals(emptyMap<SettingsField, PatternProblem>(), problems)
    }

    /** [REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006) */
    @Test
    fun `a misspelt placeholder in the item line's template is refused`() {
        // Arrange
        val draft = DEFAULT_DRAFT.copy(itemLineTemplate = "DJ-Set am {Datun}")

        // Act
        val problems = draft.problems

        // Assert
        assertEquals(mapOf(SettingsField.ITEM_LINE_TEMPLATE to PatternProblem.UnknownPlaceholders(listOf("{Datun}"))), problems)
    }

    /** [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022) */
    @Test
    fun `the city is no placeholder of the email`() {
        // Arrange
        val draft = DEFAULT_DRAFT.copy(emailBody = "Gig in {Stadt}")

        // Act
        val problems = draft.problems

        // Assert
        assertEquals(mapOf(SettingsField.EMAIL_BODY to PatternProblem.UnknownPlaceholders(listOf("{Stadt}"))), problems)
    }

    /** [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020), [REQ-010](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-010) */
    @Test
    fun `saved settings change the profile but not the performer`() {
        // Arrange
        val draft = DEFAULT_DRAFT.copy(fileNameChoice = FileNameChoice.OWN, fileNamePattern = "{Nummer}_{Stadt}")

        // Act
        val profile = draft.appliedTo(INVENTED_PROFILE)

        // Assert
        assertEquals(INVENTED_PROFILE.copy(fileNameScheme = FileNameScheme.Own("{Nummer}_{Stadt}")), profile)
    }

    /** [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020) */
    @Test
    fun `the own pattern proposed first is the example of the requirement`() {
        // Act
        val pattern = DEFAULT_DRAFT.fileNamePattern

        // Assert
        assertEquals("{Nummer}_{Datum}_{Veranstaltungsort}", pattern)
    }
}
