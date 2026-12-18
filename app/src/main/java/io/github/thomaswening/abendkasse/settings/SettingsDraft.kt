package io.github.thomaswening.abendkasse.settings

import io.github.thomaswening.abendkasse.invoice.ItemLineTemplate
import io.github.thomaswening.abendkasse.invoice.unknownPlaceholderTokens
import io.github.thomaswening.abendkasse.profile.EmailTemplates
import io.github.thomaswening.abendkasse.profile.FileNameScheme
import io.github.thomaswening.abendkasse.profile.PatternProblem
import io.github.thomaswening.abendkasse.profile.Profile
import io.github.thomaswening.abendkasse.profile.ProfileSwitches

/** The three presets of [REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020). */
internal enum class FileNameChoice {
    NUMBER_AND_VENUE,
    STAGE_NAME_NUMBER_AND_VENUE,
    OWN,
}

/** A text field of the settings that abendkasse checks while the performer types. */
internal enum class SettingsField {
    ITEM_LINE_TEMPLATE,
    EMAIL_SUBJECT,
    EMAIL_BODY,
    FILE_NAME_PATTERN,
}

/**
 * The settings as the performer is editing them: the item line's template
 * ([REQ-006](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-006)), the email
 * templates ([REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022)),
 * the file-name scheme ([REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020))
 * and the switches ([REQ-015](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-015),
 * [REQ-047](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-047)).
 * The own pattern is kept while another preset is chosen, so switching back does not lose it.
 */
internal data class SettingsDraft(
    val itemLineTemplate: String,
    val emailSubject: String,
    val emailBody: String,
    val fileNameChoice: FileNameChoice,
    val fileNamePattern: String,
    val switches: ProfileSwitches,
) {
    /** What is wrong with the checked fields, by field; empty if the settings can be saved. */
    val problems: Map<SettingsField, PatternProblem>
        get() = listOfNotNull(
            itemLineProblem()?.let { problem -> SettingsField.ITEM_LINE_TEMPLATE to problem },
            EmailTemplates.problemWith(emailSubject)?.let { problem -> SettingsField.EMAIL_SUBJECT to problem },
            EmailTemplates.problemWith(emailBody)?.let { problem -> SettingsField.EMAIL_BODY to problem },
            fileNamePatternProblem()?.let { problem -> SettingsField.FILE_NAME_PATTERN to problem },
        ).toMap()

    /** The file-name scheme these settings choose. Throws [IllegalArgumentException] for a refused own pattern. */
    val fileNameScheme: FileNameScheme
        get() = when (fileNameChoice) {
            FileNameChoice.NUMBER_AND_VENUE -> FileNameScheme.NumberAndVenue
            FileNameChoice.STAGE_NAME_NUMBER_AND_VENUE -> FileNameScheme.StageNameNumberAndVenue
            FileNameChoice.OWN -> FileNameScheme.Own(fileNamePattern)
        }

    /**
     * [profile] with these settings and its performer unchanged. Throws [IllegalArgumentException] while
     * [problems] is not empty.
     */
    fun appliedTo(profile: Profile): Profile = profile.copy(
        itemLineTemplate = ItemLineTemplate(itemLineTemplate),
        emailTemplates = EmailTemplates(subject = emailSubject, body = emailBody),
        fileNameScheme = fileNameScheme,
        switches = switches,
    )

    private fun itemLineProblem(): PatternProblem? =
        unknownPlaceholderTokens(itemLineTemplate, ItemLineTemplate.KNOWN_TOKENS)
            .takeIf { tokens -> tokens.isNotEmpty() }
            ?.let { tokens -> PatternProblem.UnknownPlaceholders(tokens) }

    /** Only the chosen own pattern is checked: a preset is always valid. */
    private fun fileNamePatternProblem(): PatternProblem? =
        if (fileNameChoice == FileNameChoice.OWN) FileNameScheme.Own.problemWith(fileNamePattern) else null

    companion object {
        /** The own pattern proposed until the performer writes one, the example of REQ-020. */
        const val PROPOSED_PATTERN = "{Nummer}_{Datum}_{Veranstaltungsort}"

        /** The settings of [profile], for editing. */
        fun of(profile: Profile): SettingsDraft {
            val scheme = profile.fileNameScheme
            return SettingsDraft(
                itemLineTemplate = profile.itemLineTemplate.text,
                emailSubject = profile.emailTemplates.subject,
                emailBody = profile.emailTemplates.body,
                fileNameChoice = when (scheme) {
                    FileNameScheme.NumberAndVenue -> FileNameChoice.NUMBER_AND_VENUE
                    FileNameScheme.StageNameNumberAndVenue -> FileNameChoice.STAGE_NAME_NUMBER_AND_VENUE
                    is FileNameScheme.Own -> FileNameChoice.OWN
                },
                fileNamePattern = (scheme as? FileNameScheme.Own)?.pattern ?: PROPOSED_PATTERN,
                switches = profile.switches,
            )
        }
    }
}
