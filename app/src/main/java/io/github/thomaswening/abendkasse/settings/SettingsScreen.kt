package io.github.thomaswening.abendkasse.settings

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.components.DiscardDialog
import io.github.thomaswening.abendkasse.components.RadioChoice
import io.github.thomaswening.abendkasse.components.ScreenBar
import io.github.thomaswening.abendkasse.components.SwitchRow
import io.github.thomaswening.abendkasse.invoice.Gig
import io.github.thomaswening.abendkasse.invoice.ItemLineTemplate
import io.github.thomaswening.abendkasse.invoice.Performer
import io.github.thomaswening.abendkasse.profile.EmailTemplates
import io.github.thomaswening.abendkasse.profile.FileNameScheme
import io.github.thomaswening.abendkasse.profile.PatternProblem
import io.github.thomaswening.abendkasse.profile.ProfileSwitches
import java.time.LocalDate
import java.time.LocalTime

private val SCREEN_PADDING = 24.dp
private val ITEM_SPACING = 12.dp

/** Added to [ITEM_SPACING] around a divider and between two fields, so that a field's hint stays with its field. */
private val EXTRA_SPACING = 12.dp
private const val MULTI_LINE_FIELD_LINES = 4

/** Separates the placeholders listed below a field. */
private const val PLACEHOLDER_SEPARATOR = " "

/** The invented gig and number of the example file name, those of the examples in REQ-006 and REQ-020. */
private const val EXAMPLE_INVOICE_NUMBER = "2026-003"
private val EXAMPLE_GIG = Gig(
    eventName = "Example Night",
    venueName = "Club Example",
    city = "Hamburg",
    date = LocalDate.of(2026, 9, 19),
    start = LocalTime.of(23, 0),
    end = LocalTime.of(1, 0),
)

@StringRes
private fun labelOf(choice: FileNameChoice): Int = when (choice) {
    FileNameChoice.NUMBER_AND_VENUE -> R.string.settings_file_name_number_and_venue
    FileNameChoice.STAGE_NAME_NUMBER_AND_VENUE -> R.string.settings_file_name_stage_name_number_and_venue
    FileNameChoice.OWN -> R.string.settings_file_name_own
}

/** What the settings' data section does with everything stored, apart from the draft. */
internal class DataActions(
    /** Saves the export file through Android's save dialog ([REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025)). */
    val onExport: () -> Unit,
    /** Takes over an export file ([REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041)). */
    val onImport: () -> Unit,
    /** Deletes all data, the record of issued numbers included ([REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042)). */
    val onDeleteAll: () -> Unit,
) {
    companion object {
        /** Actions that do nothing, for a screen drawn on its own. */
        val NONE = DataActions(onExport = {}, onImport = {}, onDeleteAll = {})
    }
}

/**
 * The settings: a way into the profile's details and to the stored venues and clients, the switches, the item line's template, the email templates,
 * the file-name scheme, the stored data and the note that abendkasse is no tax advice. The [draft] is checked while the performer types; "Speichern" calls
 * [onSave] only when it has no problems. Leaving by the back arrow or Android's back calls [onBack], after asking
 * first when [hasUnsavedChanges]. Every change goes to [onChange]. [performer] gives the example file name its
 * stage name. [dataActions] export, import and delete the stored data; their messages appear in [snackbarHostState].
 */
@Composable
internal fun SettingsScreen(
    draft: SettingsDraft,
    performer: Performer,
    onChange: (SettingsDraft) -> Unit,
    onSave: () -> Unit,
    onEditProfile: () -> Unit,
    onOpenVenues: () -> Unit,
    onOpenClients: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    hasUnsavedChanges: Boolean = false,
    dataActions: DataActions = DataActions.NONE,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val problems = draft.problems
    var isAskingToDiscard by remember { mutableStateOf(false) }
    var isAskingToDeleteAll by remember { mutableStateOf(false) }
    val leave = { if (hasUnsavedChanges) isAskingToDiscard = true else onBack() }
    BackHandler(onBack = leave)
    if (isAskingToDiscard) {
        DiscardDialog(R.string.settings_discard_text, onDiscard = onBack, onKeep = { isAskingToDiscard = false })
    }
    if (isAskingToDeleteAll) {
        DeleteAllDialog(
            onDelete = {
                isAskingToDeleteAll = false
                dataActions.onDeleteAll()
            },
            onCancel = { isAskingToDeleteAll = false },
        )
    }
    Scaffold(
        modifier = modifier.imePadding(),
        topBar = {
            ScreenBar(R.string.settings_title, leave) {
                TextButton(onClick = onSave, enabled = problems.isEmpty()) { Text(stringResource(R.string.settings_save)) }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { contentPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(ITEM_SPACING),
            modifier = Modifier
                .padding(contentPadding)
                .verticalScroll(rememberScrollState())
                .padding(SCREEN_PADDING),
        ) {
            SectionHeading(R.string.settings_profile_heading)
            TextButton(onClick = onEditProfile) { Text(stringResource(R.string.settings_edit_profile)) }
            SectionDivider()
            SectionHeading(R.string.settings_stored_heading)
            TextButton(onClick = onOpenVenues) { Text(stringResource(R.string.venues_title)) }
            TextButton(onClick = onOpenClients) { Text(stringResource(R.string.clients_title)) }
            SectionDivider()
            SwitchesSection(draft.switches, onChange = { switches -> onChange(draft.copy(switches = switches)) })
            SectionDivider()
            SectionHeading(R.string.settings_item_line_heading)
            TemplateField(
                label = R.string.settings_item_line_template,
                text = draft.itemLineTemplate,
                knownTokens = ItemLineTemplate.KNOWN_TOKENS,
                problem = problems[SettingsField.ITEM_LINE_TEMPLATE],
                onEdit = { text -> onChange(draft.copy(itemLineTemplate = text)) },
                isMultiLine = true,
            )
            SectionDivider()
            SectionHeading(R.string.settings_email_heading)
            TemplateField(
                label = R.string.settings_email_subject,
                text = draft.emailSubject,
                knownTokens = EmailTemplates.KNOWN_TOKENS,
                problem = problems[SettingsField.EMAIL_SUBJECT],
                onEdit = { text -> onChange(draft.copy(emailSubject = text)) },
            )
            TemplateField(
                label = R.string.settings_email_body,
                text = draft.emailBody,
                knownTokens = EmailTemplates.KNOWN_TOKENS,
                problem = problems[SettingsField.EMAIL_BODY],
                onEdit = { text -> onChange(draft.copy(emailBody = text)) },
                modifier = Modifier.padding(top = EXTRA_SPACING),
                isMultiLine = true,
            )
            SectionDivider()
            FileNameSection(draft, performer, problems[SettingsField.FILE_NAME_PATTERN], onChange)
            SectionDivider()
            DataSection(dataActions, onDeleteAll = { isAskingToDeleteAll = true })
            SectionDivider()
            AboutSection()
        }
    }
}

/** A line between two sections, with more space around it than there is between the items of a section. */
@Composable
private fun SectionDivider() {
    HorizontalDivider(modifier = Modifier.padding(vertical = EXTRA_SPACING))
}

@Composable
private fun SectionHeading(@StringRes heading: Int) {
    Text(text = stringResource(heading), style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun SwitchesSection(switches: ProfileSwitches, onChange: (ProfileSwitches) -> Unit) {
    SectionHeading(R.string.settings_switches_heading)
    SwitchRow(R.string.settings_switch_preview, switches.isPreviewOn) { isOn -> onChange(switches.copy(isPreviewOn = isOn)) }
    Text(text = stringResource(R.string.settings_prefill_intro), style = MaterialTheme.typography.bodyMedium)
    SwitchRow(R.string.settings_switch_prefill_fee, switches.prefillsFee) { isOn -> onChange(switches.copy(prefillsFee = isOn)) }
    SwitchRow(R.string.settings_switch_prefill_times, switches.prefillsTimes) { isOn -> onChange(switches.copy(prefillsTimes = isOn)) }
    SwitchRow(R.string.settings_switch_prefill_event_name, switches.prefillsEventName) { isOn ->
        onChange(switches.copy(prefillsEventName = isOn))
    }
}

/** A template or pattern with the placeholders it may use listed below it, or its problem while it has one. */
@Composable
private fun TemplateField(
    @StringRes label: Int,
    text: String,
    knownTokens: List<String>,
    problem: PatternProblem?,
    onEdit: (String) -> Unit,
    modifier: Modifier = Modifier,
    isMultiLine: Boolean = false,
) {
    val hint = problem?.let { problemMessage(it, knownTokens) }
        ?: stringResource(R.string.settings_placeholders, knownTokens.joinToString(PLACEHOLDER_SEPARATOR))
    OutlinedTextField(
        value = text,
        onValueChange = onEdit,
        label = { Text(stringResource(label)) },
        isError = problem != null,
        supportingText = { Text(hint) },
        singleLine = !isMultiLine,
        minLines = if (isMultiLine) MULTI_LINE_FIELD_LINES else 1,
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun problemMessage(problem: PatternProblem, knownTokens: List<String>): String = when (problem) {
    is PatternProblem.UnknownPlaceholders -> stringResource(
        R.string.settings_unknown_placeholders,
        problem.tokens.joinToString(PLACEHOLDER_SEPARATOR),
        knownTokens.joinToString(PLACEHOLDER_SEPARATOR),
    )
    PatternProblem.MissingNumber -> stringResource(R.string.settings_missing_number)
}

@Composable
private fun FileNameSection(
    draft: SettingsDraft,
    performer: Performer,
    patternProblem: PatternProblem?,
    onChange: (SettingsDraft) -> Unit,
) {
    SectionHeading(R.string.settings_file_name_heading)
    RadioChoice(
        options = FileNameChoice.entries,
        chosen = draft.fileNameChoice,
        labelOf = ::labelOf,
        onChoose = { choice -> onChange(draft.copy(fileNameChoice = choice)) },
    )
    if (draft.fileNameChoice == FileNameChoice.OWN) {
        TemplateField(
            label = R.string.settings_file_name_pattern,
            text = draft.fileNamePattern,
            knownTokens = FileNameScheme.Own.KNOWN_TOKENS,
            problem = patternProblem,
            onEdit = { text -> onChange(draft.copy(fileNamePattern = text)) },
        )
    }
    if (patternProblem == null) {
        val example = draft.fileNameScheme.fileName(EXAMPLE_INVOICE_NUMBER, EXAMPLE_GIG, performer)
        Text(text = stringResource(R.string.settings_file_name_example, example), style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * Export, import and deleting all data. They act on what is stored, not on the draft
 * ([REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025), [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041),
 * [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042)).
 */
@Composable
private fun DataSection(actions: DataActions, onDeleteAll: () -> Unit) {
    SectionHeading(R.string.settings_data_heading)
    Text(text = stringResource(R.string.settings_data_intro), style = MaterialTheme.typography.bodyMedium)
    TextButton(onClick = actions.onExport) { Text(stringResource(R.string.settings_export)) }
    TextButton(onClick = actions.onImport) { Text(stringResource(R.string.data_import)) }
    TextButton(
        onClick = onDeleteAll,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
    ) { Text(stringResource(R.string.settings_delete_all)) }
}

/** What abendkasse is not: tax advice ([REQ-032](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-032)). */
@Composable
private fun AboutSection() {
    SectionHeading(R.string.settings_about_heading)
    Text(text = stringResource(R.string.settings_about_no_tax_advice), style = MaterialTheme.typography.bodyMedium)
    Spacer(modifier = Modifier.padding(ITEM_SPACING))
}

/** Asks before deleting all data and names the consequence for the counter ([REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042)). */
@Composable
private fun DeleteAllDialog(onDelete: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.data_delete_title)) },
        text = { Text(stringResource(R.string.data_delete_text)) },
        confirmButton = { TextButton(onClick = onDelete) { Text(stringResource(R.string.data_delete_confirm)) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.data_delete_cancel)) } },
    )
}
