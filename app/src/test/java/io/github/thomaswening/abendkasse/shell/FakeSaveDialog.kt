package io.github.thomaswening.abendkasse.shell

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.core.app.ActivityOptionsCompat

/**
 * Android's save dialog as a test plays it: each dialog answers at once with [answer], the place the performer
 * chose, or cancels while [answer] is null. [proposedNames] are the file names the dialogs proposed.
 */
internal class FakeSaveDialog(var answer: Uri?) : ActivityResultRegistryOwner {
    val proposedNames = mutableListOf<String>()

    override val activityResultRegistry: ActivityResultRegistry = object : ActivityResultRegistry() {
        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?,
        ) {
            proposedNames += input.toString()
            val chosen = answer
            if (chosen == null) {
                dispatchResult(requestCode, Activity.RESULT_CANCELED, null)
            } else {
                dispatchResult(requestCode, Activity.RESULT_OK, Intent().setData(chosen))
            }
        }
    }
}
