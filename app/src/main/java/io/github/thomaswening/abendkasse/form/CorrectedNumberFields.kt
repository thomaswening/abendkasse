package io.github.thomaswening.abendkasse.form

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.components.CheckboxRow
import io.github.thomaswening.abendkasse.components.RadioRow
import io.github.thomaswening.abendkasse.invoice.InvoiceReference
import io.github.thomaswening.abendkasse.invoice.InvoiceTexts

/** Sets what belongs to a radio button off below its label. */
private val INDENT = 36.dp

/**
 * The number of a [correction]: the one the invoice has, or [nextNumber], the next free one. Below the first stands whether
 * the first version was sent already, which decides if the new one says what it replaces. A last line says that abendkasse
 * cannot replace the PDF the performer saved
 * ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)). Decided by Thomas, 26 December 2026.
 */
@Composable
internal fun CorrectedNumberFields(
    correction: Correction,
    nextNumber: String,
    onKeepNumber: (Boolean) -> Unit,
    onAlreadySent: (Boolean) -> Unit,
) {
    val number = correction.corrected.number.toString()
    Text(
        text = stringResource(R.string.form_number),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.semantics { heading() },
    )
    Column(modifier = Modifier.selectableGroup()) {
        RadioRow(
            label = stringResource(R.string.correction_keep_number, number),
            isChosen = correction.keepsNumber,
            onChoose = { onKeepNumber(true) },
        )
        if (correction.keepsNumber) {
            CheckboxRow(
                label = stringResource(R.string.correction_already_sent, number),
                detail = keptNumberDetail(correction),
                isChecked = correction.isAlreadySent,
                onToggle = onAlreadySent,
                modifier = Modifier.padding(start = INDENT),
            )
        }
        RadioRow(
            label = stringResource(R.string.correction_new_number, nextNumber),
            isChosen = !correction.keepsNumber,
            onChoose = { onKeepNumber(false) },
        )
        if (!correction.keepsNumber) {
            Detail(stringResource(R.string.correction_new_number_detail, number, replacesNote(correction.corrected)))
        }
    }
    if (correction.keepsNumber) {
        Text(text = stringResource(R.string.correction_saved_file, number), style = MaterialTheme.typography.bodyMedium)
    }
}

/** What the invoice will say under the number it keeps. */
@Composable
private fun keptNumberDetail(correction: Correction): String {
    val note = correction.note ?: return stringResource(R.string.correction_no_note)
    return stringResource(R.string.correction_note, replacesNote(note))
}

private fun replacesNote(replaced: InvoiceReference): String = InvoiceTexts.replacesNote(replaced)

@Composable
private fun Detail(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = INDENT),
    )
}
