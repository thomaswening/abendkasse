package io.github.thomaswening.abendkasse.setup

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.invoice.Performer
import io.github.thomaswening.abendkasse.invoice.AccountHolderLabel
import io.github.thomaswening.abendkasse.invoice.TaxIdentifierKind

private val SCREEN_PADDING = 24.dp
private val FIELD_SPACING = 12.dp
private val BUTTON_BAR_PADDING = 16.dp

/** The label of each text field. */
@StringRes
private fun labelOf(field: PerformerField): Int = when (field) {
    PerformerField.NAME -> R.string.setup_field_name
    PerformerField.STAGE_NAME -> R.string.setup_field_stage_name
    PerformerField.STREET -> R.string.setup_field_street
    PerformerField.POSTAL_CODE -> R.string.setup_field_postal_code
    PerformerField.CITY -> R.string.setup_field_city
    PerformerField.EMAIL -> R.string.setup_field_email
    PerformerField.PHONE -> R.string.setup_field_phone
    PerformerField.TAX_NUMBER -> R.string.setup_field_tax_number
    PerformerField.ACCOUNT_HOLDER -> R.string.setup_field_account_holder
    PerformerField.IBAN -> R.string.setup_field_iban
    PerformerField.BIC -> R.string.setup_field_bic
    PerformerField.BANK_NAME -> R.string.setup_field_bank_name
}

/** The message below a refused field, which names what is missing or wrong. */
@StringRes
private fun messageOf(field: PerformerField, problem: FieldProblem, kind: TaxIdentifierKind): Int = when (problem) {
    FieldProblem.INVALID_IBAN -> R.string.setup_invalid_iban
    FieldProblem.MALFORMED -> when (field) {
        PerformerField.POSTAL_CODE -> R.string.setup_malformed_postal_code
        PerformerField.TAX_NUMBER -> malformedMessageOf(kind)
        else -> error("$field has no form check.")
    }
    FieldProblem.MISSING -> when (field) {
        PerformerField.NAME -> R.string.setup_missing_name
        PerformerField.STREET -> R.string.setup_missing_street
        PerformerField.POSTAL_CODE -> R.string.setup_missing_postal_code
        PerformerField.CITY -> R.string.setup_missing_city
        PerformerField.TAX_NUMBER -> R.string.setup_missing_tax_number
        PerformerField.ACCOUNT_HOLDER -> R.string.setup_missing_account_holder
        PerformerField.IBAN -> R.string.setup_missing_iban
        PerformerField.STAGE_NAME, PerformerField.EMAIL, PerformerField.PHONE, PerformerField.BIC, PerformerField.BANK_NAME ->
            error("$field is optional, so it cannot be missing.")
    }
}

/** The expected form of a number of [kind], shown below a refused one. */
@StringRes
private fun malformedMessageOf(kind: TaxIdentifierKind): Int = when (kind) {
    TaxIdentifierKind.TAX_NUMBER -> R.string.setup_malformed_tax_number
    TaxIdentifierKind.VAT_ID -> R.string.setup_malformed_vat_id
    TaxIdentifierKind.SMALL_BUSINESS_ID -> R.string.setup_malformed_small_business_id
}

@StringRes
private fun labelOf(label: AccountHolderLabel): Int = when (label) {
    AccountHolderLabel.NEUTRAL -> R.string.setup_holder_label_neutral
    AccountHolderLabel.FEMININE -> R.string.setup_holder_label_feminine
    AccountHolderLabel.MASCULINE -> R.string.setup_holder_label_masculine
}

@StringRes
private fun titleOf(step: SetupStep): Int = when (step) {
    SetupStep.NAME_AND_ADDRESS -> R.string.setup_step_name_and_address
    SetupStep.CONTACT -> R.string.setup_step_contact
    SetupStep.TAX_NUMBER -> R.string.setup_step_tax_number
    SetupStep.BANK_ACCOUNT -> R.string.setup_step_bank_account
}

@StringRes
private fun introOf(step: SetupStep): Int = when (step) {
    SetupStep.NAME_AND_ADDRESS -> R.string.setup_step_name_and_address_intro
    SetupStep.CONTACT -> R.string.setup_step_contact_intro
    SetupStep.TAX_NUMBER -> R.string.setup_step_tax_number_intro
    SetupStep.BANK_ACCOUNT -> R.string.setup_step_bank_account_intro
}

@StringRes
private fun labelOf(kind: TaxIdentifierKind): Int = when (kind) {
    TaxIdentifierKind.TAX_NUMBER -> R.string.setup_tax_kind_tax_number
    TaxIdentifierKind.VAT_ID -> R.string.setup_tax_kind_vat_id
    TaxIdentifierKind.SMALL_BUSINESS_ID -> R.string.setup_tax_kind_small_business_id
}

private fun keyboardOf(field: PerformerField, kind: TaxIdentifierKind): KeyboardOptions = when (field) {
    PerformerField.POSTAL_CODE -> KeyboardOptions(keyboardType = KeyboardType.Number)
    PerformerField.TAX_NUMBER -> when (kind) {
        TaxIdentifierKind.TAX_NUMBER -> KeyboardOptions.Default
        TaxIdentifierKind.VAT_ID, TaxIdentifierKind.SMALL_BUSINESS_ID ->
            KeyboardOptions(capitalization = KeyboardCapitalization.Characters)
    }
    PerformerField.EMAIL -> KeyboardOptions(keyboardType = KeyboardType.Email)
    PerformerField.PHONE -> KeyboardOptions(keyboardType = KeyboardType.Phone)
    PerformerField.IBAN, PerformerField.BIC -> KeyboardOptions(capitalization = KeyboardCapitalization.Characters)
    else -> KeyboardOptions(capitalization = KeyboardCapitalization.Words)
}

/**
 * The setup of the profile, one [SetupStep] per screen
 * ([REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046)).
 * "Weiter" goes on only when the step is complete; otherwise each refused field says what is missing.
 * The last step's button, labelled [doneLabel], calls [onDone] with the finished performer.
 * Editing the profile in the settings uses the same steps, from [initialState].
 * On first start, [onImport] is given: the first step then offers to take over an export file instead
 * ([REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041)), with its messages in [snackbarHostState].
 */
@Composable
internal fun SetupScreen(
    onDone: (Performer) -> Unit,
    modifier: Modifier = Modifier,
    initialState: SetupState = SetupState(),
    @StringRes doneLabel: Int = R.string.setup_finish,
    onImport: (() -> Unit)? = null,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    var state by remember { mutableStateOf(initialState) }
    Scaffold(
        modifier = modifier.imePadding(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            SetupButtons(
                state = state,
                doneLabel = doneLabel,
                onBack = { state = state.afterBack() },
                onNext = {
                    when (val progress = state.afterNext()) {
                        is SetupProgress.Editing -> state = progress.state
                        is SetupProgress.Done -> onDone(progress.performer)
                    }
                },
            )
        },
    ) { contentPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(FIELD_SPACING),
            modifier = Modifier
                .padding(contentPadding)
                .verticalScroll(rememberScrollState())
                .padding(SCREEN_PADDING),
        ) {
            SetupHeading(state.step)
            if (onImport != null && state.isFirstStep) {
                TextButton(onClick = onImport) { Text(stringResource(R.string.data_import)) }
            }
            if (state.step == SetupStep.TAX_NUMBER) {
                TaxIdentifierKindChoice(
                    chosen = state.draft.taxIdentifierKind,
                    onChoose = { kind -> state = state.afterTaxIdentifierKindChosen(kind) },
                )
            }
            PerformerField.entries.filter { field -> field.step == state.step }.forEach { field ->
                PerformerTextField(
                    field = field,
                    text = state.draft.textOf(field),
                    problem = state.problems[field],
                    taxIdentifierKind = state.draft.taxIdentifierKind,
                    onEdit = { text -> state = state.afterEdited(field, text) },
                )
                if (field == PerformerField.ACCOUNT_HOLDER) {
                    AccountHolderLabelChoice(
                        chosen = state.draft.accountHolderLabel,
                        onChoose = { label -> state = state.afterAccountHolderLabelChosen(label) },
                    )
                }
            }
        }
    }
}

/** "Schritt 3 von 4", the step's title and what its details are for. */
@Composable
private fun SetupHeading(step: SetupStep) {
    Text(
        text = stringResource(R.string.setup_step_counter, step.ordinal + 1, SetupStep.entries.size),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(text = stringResource(titleOf(step)), style = MaterialTheme.typography.headlineMedium)
    Text(text = stringResource(introOf(step)), style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun PerformerTextField(
    field: PerformerField,
    text: String,
    problem: FieldProblem?,
    taxIdentifierKind: TaxIdentifierKind,
    onEdit: (String) -> Unit,
) {
    OutlinedTextField(
        value = text,
        onValueChange = onEdit,
        label = { Text(stringResource(labelOf(field))) },
        isError = problem != null,
        supportingText = problem?.let { { Text(stringResource(messageOf(field, problem, taxIdentifierKind))) } },
        keyboardOptions = keyboardOf(field, taxIdentifierKind),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** The three kinds of number of [REQ-005](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-005) (i). */
@Composable
private fun TaxIdentifierKindChoice(chosen: TaxIdentifierKind, onChoose: (TaxIdentifierKind) -> Unit) {
    RadioChoice(options = TaxIdentifierKind.entries, chosen = chosen, labelOf = ::labelOf, onChoose = onChoose)
}

/**
 * The word the invoice puts before the account holder
 * ([REQ-018](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-018)).
 */
@Composable
private fun AccountHolderLabelChoice(chosen: AccountHolderLabel, onChoose: (AccountHolderLabel) -> Unit) {
    Text(text = stringResource(R.string.setup_holder_label_intro), style = MaterialTheme.typography.bodyMedium)
    RadioChoice(options = AccountHolderLabel.entries, chosen = chosen, labelOf = ::labelOf, onChoose = onChoose)
}

/** One of [options], each a radio button with its label. */
@Composable
private fun <Option> RadioChoice(
    options: List<Option>,
    chosen: Option,
    labelOf: (Option) -> Int,
    onChoose: (Option) -> Unit,
) {
    Column(modifier = Modifier.selectableGroup()) {
        options.forEach { option ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = option == chosen, onClick = { onChoose(option) }, role = Role.RadioButton),
            ) {
                RadioButton(selected = option == chosen, onClick = null)
                Text(text = stringResource(labelOf(option)), modifier = Modifier.padding(start = FIELD_SPACING))
            }
        }
    }
}

@Composable
private fun SetupButtons(state: SetupState, @StringRes doneLabel: Int, onBack: () -> Unit, onNext: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(BUTTON_BAR_PADDING),
    ) {
        if (!state.isFirstStep) {
            TextButton(onClick = onBack) { Text(stringResource(R.string.setup_back)) }
        }
        Spacer(modifier = Modifier.weight(1f))
        Button(onClick = onNext) {
            Text(stringResource(if (state.isLastStep) doneLabel else R.string.setup_next))
        }
    }
}
