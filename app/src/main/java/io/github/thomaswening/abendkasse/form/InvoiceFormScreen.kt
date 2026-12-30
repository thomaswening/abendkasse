package io.github.thomaswening.abendkasse.form

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.database.FormPart
import io.github.thomaswening.abendkasse.database.KnownClient
import io.github.thomaswening.abendkasse.invoice.IssuedNumbers
import java.time.LocalDate

private val SCREEN_PADDING = 24.dp

/**
 * The invoice form: part 1 with the [gig data](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#gig-data),
 * a screen for the details of a new venue or client, and part 2 with the invoice, whichever [state] is at
 * ([REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)).
 * [remembered] holds what is offered to pick from and suggested; [issuedNumbers] propose and check the number. Every
 * change goes to [onChange]. Back leads to part 1, and from there calls [onBack] without a question, because every entry
 * is kept as a draft ([REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051)).
 * [onEditClient] opens the editor of the stored client ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)).
 * [title] names the screen, unless it is a correction, which names its invoice
 * ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)); [onDelete] deletes the draft, or is null while there is none
 * ([REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052)). The button of part 2 calls
 * [onGenerate] with the form once it passes its checks and the performer has confirmed its notes
 * ([REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016)). [today] decides which gig date lies
 * in the future. [isRefusedAsUnchanged] says that the correction would change nothing on its invoice.
 */
@Composable
internal fun InvoiceFormScreen(
    state: InvoiceFormState,
    remembered: Remembered,
    issuedNumbers: IssuedNumbers,
    today: LocalDate,
    currentDay: () -> LocalDate,
    onChange: (InvoiceFormState) -> Unit,
    onGenerate: (InvoiceFormState) -> Unit,
    onBack: () -> Unit,
    onEditClient: (KnownClient) -> Unit,
    modifier: Modifier = Modifier,
    @StringRes title: Int = R.string.form_title,
    onDelete: (() -> Unit)? = null,
    isRefusedAsUnchanged: Boolean = false,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    var isAskingAboutNotes by remember { mutableStateOf(false) }
    // The field to scroll to, perhaps on another part, which is only drawn after the change.
    var fieldToShow by remember { mutableStateOf<FormField?>(null) }
    val requesters = remember { FieldRequesters() }
    val fields = FieldContext(
        state = state,
        problems = state.shownProblems(issuedNumbers, today),
        notes = state.notes(today),
        needsDetails = state.needsDetails(issuedNumbers, today),
        issuedNumbers = issuedNumbers,
        requesters = requesters,
        onChange = onChange,
    )
    val goBack = { if (state.part == FormPart.GIG) onBack() else onChange(state.at(FormPart.GIG)) }
    val showStep = { next: InvoiceFormState ->
        if (next.part == state.part) fieldToShow = state.problemsBeforeNext(issuedNumbers, today).keys.firstOrNull()
        onChange(next)
    }
    val generate = { areNotesConfirmed: Boolean ->
        // The form may have been open since before midnight.
        val day = currentDay()
        val checked = state.datedOn(day).afterGenerateTapped()
        val problems = checked.problems(issuedNumbers, day)
        // A field in sight comes first, so that the performer is not sent to part 1 and back.
        val problem = problems.keys.firstOrNull { field -> state.partOf(field) == state.part } ?: problems.keys.firstOrNull()
        when {
            problem != null -> {
                fieldToShow = problem
                onChange(checked.at(state.partOf(problem)))
            }
            !areNotesConfirmed && checked.unconfirmedNotes(day).isNotEmpty() -> {
                onChange(checked)
                isAskingAboutNotes = true
            }
            else -> {
                val confirmed = checked.afterNotesConfirmed(day)
                onChange(confirmed)
                onGenerate(confirmed)
            }
        }
    }
    BackHandler(onBack = goBack)
    LaunchedEffect(fieldToShow, state.part) {
        val field = fieldToShow?.takeIf { shown -> state.partOf(shown) == state.part } ?: return@LaunchedEffect
        // A part just opened has no positions to scroll to before its first frame.
        withFrameNanos {}
        requesters.of(field).bringIntoView()
        fieldToShow = null
    }
    if (isAskingAboutNotes) {
        val asked = state.unconfirmedNotes(today)
        NotesQuestion(
            notes = asked.mapNotNull { field -> fields.questionFor(field) },
            onGenerate = {
                isAskingAboutNotes = false
                generate(true)
            },
            onCheck = {
                isAskingAboutNotes = false
                asked.firstOrNull()?.let { field ->
                    fieldToShow = field
                    onChange(state.at(state.partOf(field)))
                }
            },
        )
    }
    Scaffold(
        modifier = modifier.imePadding(),
        topBar = { FormBar(titleOf(state, usualTitle = title), goBack, onDelete) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { contentPadding ->
        // Each part starts at its top, wherever the one before was scrolled to.
        key(state.part) {
            Column(
                verticalArrangement = Arrangement.spacedBy(FIELD_SPACING),
                modifier = Modifier
                    .padding(contentPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(SCREEN_PADDING),
            ) {
                when (state.part) {
                    FormPart.GIG -> {
                        PartHeading(R.string.form_part_gig)
                        GigPart(
                            fields = fields,
                            remembered = remembered,
                            onOpenDetails = { onChange(state.afterDetailsOpened()) },
                            onEditClient = onEditClient,
                            onNext = { showStep(state.afterNextTapped(issuedNumbers, today)) },
                        )
                    }
                    FormPart.NEW_VENUE ->
                        DetailsPart(fields, remembered, onEditClient, onDone = { showStep(state.afterDetailsDone(issuedNumbers, today)) })
                    FormPart.INVOICE -> {
                        PartHeading(R.string.form_part_invoice)
                        InvoicePart(fields, isRefusedAsUnchanged, onGenerate = { generate(false) })
                    }
                }
            }
        }
    }
}

@Composable
private fun titleOf(state: InvoiceFormState, @StringRes usualTitle: Int): String {
    val correction = state.correction
    return when {
        state.part == FormPart.NEW_VENUE -> stringResource(detailsTitle(state.venue))
        correction != null -> stringResource(R.string.form_title_correction, correction.corrected.number.toString())
        else -> stringResource(usualTitle)
    }
}

@StringRes
private fun detailsTitle(venue: VenueChoice): Int =
    if (venue is VenueChoice.New) R.string.form_new_venue_title else R.string.form_new_client_title

/** `1 von 2: Auftritt`, so that the performer knows how much is left. */
@Composable
private fun PartHeading(@StringRes text: Int) {
    Text(
        text = stringResource(text),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.semantics { heading() },
    )
}

/** Android's usual top bar: the back arrow, the [title] and, while there is a draft, the bin that deletes it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormBar(title: String, onBack: () -> Unit, onDelete: (() -> Unit)?) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.form_back),
                )
            }
        },
        actions = {
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(imageVector = Icons.Filled.Delete, contentDescription = stringResource(R.string.form_delete_draft))
                }
            }
        },
    )
}

/**
 * Asks once before generating an invoice with [notes] not confirmed yet, and lists them all
 * ([REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016)).
 */
@Composable
private fun NotesQuestion(notes: List<String>, onGenerate: () -> Unit, onCheck: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCheck,
        title = { Text(stringResource(R.string.form_notes_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(FIELD_SPACING),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                notes.forEach { note -> Text(stringResource(R.string.form_notes_item, note)) }
            }
        },
        confirmButton = { TextButton(onClick = onGenerate) { Text(stringResource(R.string.form_notes_confirm)) } },
        dismissButton = { TextButton(onClick = onCheck) { Text(stringResource(R.string.form_notes_check)) } },
    )
}
