package io.github.thomaswening.abendkasse.settings

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.thomaswening.abendkasse.R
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
private val SECTION_SPACING = 12.dp
private const val MULTI_LINE_FIELD_LINES = 4
private val DIALOG_TEXT_SPACING = 16.dp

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
    /** Deletes all data, the record of issued numbers too unless it is kept ([REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042)). */
    val onDeleteAll: (keepsNumbers: Boolean) -> Unit,
) {
    companion object {
        /** Actions that do nothing, for a screen drawn on its own. */
        val NONE = DataActions(onExport = {}, onImport = {}, onDeleteAll = {})
    }
}

/**
 * The settings: a way into the profile's details, the switches, the item line's template, the email templates,
 * the file-name scheme and the stored data. The [draft] is checked while the performer types; "Speichern" calls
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
        DiscardDialog(onDiscard = onBack, onKeep = { isAskingToDiscard = false })
    }
    if (isAskingToDeleteAll) {
        DeleteAllDialog(
            onDelete = { keepsNumbers ->
                isAskingToDeleteAll = false
                dataActions.onDeleteAll(keepsNumbers)
            },
            onCancel = { isAskingToDeleteAll = false },
        )
    }
    Scaffold(
        modifier = modifier.imePadding(),
        topBar = { SettingsBar(canSave = problems.isEmpty(), onSave = onSave, onBack = leave) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { contentPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(SECTION_SPACING),
            modifier = Modifier
                .padding(contentPadding)
                .verticalScroll(rememberScrollState())
                .padding(SCREEN_PADDING),
        ) {
            SectionHeading(R.string.settings_profile_heading)
            TextButton(onClick = onEditProfile) { Text(stringResource(R.string.settings_edit_profile)) }
            HorizontalDivider()
            SwitchesSection(draft.switches, onChange = { switches -> onChange(draft.copy(switches = switches)) })
            HorizontalDivider()
            SectionHeading(R.string.settings_item_line_heading)
            TemplateField(
                label = R.string.settings_item_line_template,
                text = draft.itemLineTemplate,
                knownTokens = ItemLineTemplate.KNOWN_TOKENS,
                problem = problems[SettingsField.ITEM_LINE_TEMPLATE],
                onEdit = { text -> onChange(draft.copy(itemLineTemplate = text)) },
                isMultiLine = true,
            )
            HorizontalDivider()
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
                isMultiLine = true,
            )
            HorizontalDivider()
            FileNameSection(draft, performer, problems[SettingsField.FILE_NAME_PATTERN], onChange)
            HorizontalDivider()
            DataSection(dataActions, onDeleteAll = { isAskingToDeleteAll = true })
        }
    }
}

/** Android's usual top bar: the back arrow, the title and "Speichern" at the right edge. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsBar(canSave: Boolean, onSave: () -> Unit, onBack: () -> Unit) {
    TopAppBar(
        title = { Text(stringResource(R.string.settings_title)) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.settings_back),
                )
            }
        },
        actions = {
            TextButton(onClick = onSave, enabled = canSave) { Text(stringResource(R.string.settings_save)) }
        },
    )
}

/** Asks before leaving the settings with changes that were not saved. */
@Composable
private fun DiscardDialog(onDiscard: () -> Unit, onKeep: () -> Unit) {
    AlertDialog(
        onDismissRequest = onKeep,
        title = { Text(stringResource(R.string.settings_discard_title)) },
        text = { Text(stringResource(R.string.settings_discard_text)) },
        confirmButton = { TextButton(onClick = onDiscard) { Text(stringResource(R.string.settings_discard_confirm)) } },
        dismissButton = { TextButton(onClick = onKeep) { Text(stringResource(R.string.settings_discard_cancel)) } },
    )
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

@Composable
private fun SwitchRow(@StringRes label: Int, isOn: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = isOn, onValueChange = onToggle, role = Role.Switch),
    ) {
        Text(text = stringResource(label), modifier = Modifier.weight(1f))
        Switch(checked = isOn, onCheckedChange = null)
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
        modifier = Modifier.fillMaxWidth(),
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
    Column(modifier = Modifier.selectableGroup()) {
        FileNameChoice.entries.forEach { choice ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(
                        selected = choice == draft.fileNameChoice,
                        onClick = { onChange(draft.copy(fileNameChoice = choice)) },
                        role = Role.RadioButton,
                    ),
            ) {
                RadioButton(selected = choice == draft.fileNameChoice, onClick = null)
                Text(text = stringResource(labelOf(choice)), modifier = Modifier.padding(start = SECTION_SPACING))
            }
        }
    }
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
    Spacer(modifier = Modifier.padding(SECTION_SPACING))
}

/**
 * Asks before deleting all data, and whether the record of issued numbers goes too. It names the consequence for
 * the counter; keeping the numbers is the highlighted answer
 * ([REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042)). Its three answers are stacked, as Material does for
 * long button labels.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeleteAllDialog(onDelete: (keepsNumbers: Boolean) -> Unit, onCancel: () -> Unit) {
    BasicAlertDialog(onDismissRequest = onCancel) {
        Surface(
            shape = AlertDialogDefaults.shape,
            color = AlertDialogDefaults.containerColor,
            tonalElevation = AlertDialogDefaults.TonalElevation,
        ) {
            Column(modifier = Modifier.padding(SCREEN_PADDING), horizontalAlignment = Alignment.End) {
                Text(
                    text = stringResource(R.string.data_delete_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(DIALOG_TEXT_SPACING))
                Text(
                    text = stringResource(R.string.data_delete_text),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(SCREEN_PADDING))
                Button(onClick = { onDelete(true) }) { Text(stringResource(R.string.data_delete_keep_numbers)) }
                TextButton(onClick = { onDelete(false) }) { Text(stringResource(R.string.data_delete_with_numbers)) }
                TextButton(onClick = onCancel) { Text(stringResource(R.string.data_delete_cancel)) }
            }
        }
    }
}
