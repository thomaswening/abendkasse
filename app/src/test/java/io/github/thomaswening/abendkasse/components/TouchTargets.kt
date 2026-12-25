package io.github.thomaswening.abendkasse.components

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.unit.dp

/** Android's smallest touch target. */
private val MIN_TOUCH_TARGET = 48.dp

/** Matches a node laid out at least as tall as a fingertip needs, also where it is scrolled out of sight. */
internal fun isTallEnoughToTap(): SemanticsMatcher = SemanticsMatcher("is at least $MIN_TOUCH_TARGET tall") { node ->
    with(node.layoutInfo.density) { node.size.height.toDp() } >= MIN_TOUCH_TARGET
}
