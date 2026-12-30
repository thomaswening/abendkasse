package io.github.thomaswening.abendkasse.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** Android's smallest touch target. The whole row is tapped, so it is the row that needs this height. */
private val MIN_ROW_HEIGHT = 48.dp

/** Above and below a row's content, so that labels of two lines stay apart from the next row's. */
private val ROW_PADDING = 8.dp
private val LABEL_SPACING = 12.dp

/** One of [options], each a radio button with its label. */
@Composable
internal fun <Option> RadioChoice(
    options: List<Option>,
    chosen: Option,
    labelOf: (Option) -> Int,
    onChoose: (Option) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.selectableGroup()) {
        options.forEach { option ->
            RadioRow(label = stringResource(labelOf(option)), isChosen = option == chosen, onChoose = { onChoose(option) })
        }
    }
}

/** A radio button with its [label]. Rows that exclude each other stand together in a `selectableGroup`. */
@Composable
internal fun RadioRow(label: String, isChosen: Boolean, onChoose: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = isChosen, onClick = onChoose, role = Role.RadioButton)
            .tappableHeight(),
    ) {
        RadioButton(selected = isChosen, onClick = null)
        Text(text = label, modifier = Modifier.padding(start = LABEL_SPACING))
    }
}

/** A tick box with its [label] and below it what the tick means now, [detail]; a tap anywhere on the row calls [onToggle]. */
@Composable
internal fun CheckboxRow(label: String, detail: String, isChecked: Boolean, onToggle: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .toggleable(value = isChecked, onValueChange = onToggle, role = Role.Checkbox)
            .tappableHeight(),
    ) {
        Checkbox(checked = isChecked, onCheckedChange = null)
        Column(modifier = Modifier.padding(start = LABEL_SPACING)) {
            Text(text = label)
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A [label] with a switch at the right edge; a tap anywhere on the row calls [onToggle]. */
@Composable
internal fun SwitchRow(@StringRes label: Int, isOn: Boolean, modifier: Modifier = Modifier, onToggle: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .toggleable(value = isOn, onValueChange = onToggle, role = Role.Switch)
            .tappableHeight(),
    ) {
        Text(text = stringResource(label), modifier = Modifier.weight(1f))
        Switch(checked = isOn, onCheckedChange = null)
    }
}

/** Follows the modifier that takes the tap, so that the padding can be tapped too. */
private fun Modifier.tappableHeight(): Modifier = heightIn(min = MIN_ROW_HEIGHT).padding(vertical = ROW_PADDING)
