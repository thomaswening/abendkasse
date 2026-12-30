package io.github.thomaswening.abendkasse.saving

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import java.io.File

/** Android's share menu ([REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022)). */
internal fun interface ShareStep {
    /** Offers [pdf] under [name] to the apps on the phone. */
    fun open(pdf: File, name: String)
}

/** [ShareStep] on the phone, opened from [activity]. [uriOf] gives the chosen app access to a file, under the name it shows. */
internal class PhoneShareStep(
    private val activity: Activity,
    private val uriOf: (File, String) -> Uri = { file, name -> sharedUri(activity, file, name) },
) : ShareStep {

    override fun open(pdf: File, name: String) {
        val shared = uriOf(pdf, name)
        // No text: a message to someone the performer knows is written in the app they choose.
        val send = Intent(Intent.ACTION_SEND).apply {
            type = PDF_MIME_TYPE
            putExtra(Intent.EXTRA_STREAM, shared)
            // The right to read the PDF goes to the URIs of the clip data, not to those of the extras.
            clipData = ClipData.newRawUri(null, shared)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        // The chooser asks each time. Without it, "Always" would tie every later invoice to one app.
        activity.startActivity(Intent.createChooser(send, null))
    }
}
