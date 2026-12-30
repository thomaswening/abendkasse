package io.github.thomaswening.abendkasse.components

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable

/** Android's back button or gesture, as a test presses it. [Connect] goes around the content under test. */
internal class SystemBack {
    private var dispatcher: OnBackPressedDispatcher? = null

    /** Whether the content handles back itself. Otherwise Android would leave the app. */
    val isHandled: Boolean
        get() = requireNotNull(dispatcher).hasEnabledCallbacks()

    @Composable
    fun Connect(content: @Composable () -> Unit) {
        dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
        content()
    }

    fun press() = requireNotNull(dispatcher).onBackPressed()
}
