package io.github.thomaswening.abendkasse.saving

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import io.github.thomaswening.abendkasse.profile.EmailText
import java.io.File

/** What the authority of the app's FileProvider adds to the application's ID, as in AndroidManifest.xml. */
private const val FILE_PROVIDER_SUFFIX = ".files"

/** Matches every email app and nothing else: they all offer to write to a `mailto:` address. */
private const val ANY_EMAIL_ADDRESS = "mailto:"

/**
 * The email that carries a saved invoice: whom it goes to, or empty
 * ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)), its text, and the PDF, which
 * the email shows as [attachmentName] ([REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022)).
 */
internal data class InvoiceEmail(
    val recipient: String,
    val text: EmailText,
    val pdf: File,
    val attachmentName: String,
)

/** Android's email step ([REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022)). */
internal fun interface EmailStep {
    /** Opens [email] in the performer's email app, where they review and send it; false if the phone has none. */
    fun open(email: InvoiceEmail): Boolean
}

/**
 * [EmailStep] on the phone, opened from [activity]. Android asks which email app to use, with "Always" to stop asking.
 * [uriOf] gives the email app access to a file, under the name it shows.
 */
internal class PhoneEmailStep(
    private val activity: Activity,
    private val uriOf: (File, String) -> Uri = { file, name -> sharedUri(activity, file, name) },
) : EmailStep {

    override fun open(email: InvoiceEmail): Boolean = try {
        activity.startActivity(intentFor(email))
        true
    } catch (problem: ActivityNotFoundException) {
        false
    }

    private fun intentFor(email: InvoiceEmail): Intent {
        val attachment = uriOf(email.pdf, email.attachmentName)
        return Intent(Intent.ACTION_SEND).apply {
            putExtra(Intent.EXTRA_SUBJECT, email.text.subject)
            putExtra(Intent.EXTRA_TEXT, email.text.body)
            putExtra(Intent.EXTRA_STREAM, attachment)
            if (email.recipient.isNotEmpty()) putExtra(Intent.EXTRA_EMAIL, arrayOf(email.recipient))
            // The right to read the attachment goes to the URIs of the clip data, not to those of the extras.
            clipData = ClipData.newRawUri(null, attachment)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            // ACTION_SEND alone also offers messengers and cloud drives. Not Intent.createChooser, which has no "Always".
            // The intent sets no type: Android would look for an email app that declares it for `mailto:`, and none does.
            selector = Intent(Intent.ACTION_SENDTO, Uri.parse(ANY_EMAIL_ADDRESS))
        }
    }
}

/** The address under which another app may read [file] of [context]'s own files, called [name] there. */
internal fun sharedUri(context: Context, file: File, name: String): Uri =
    FileProvider.getUriForFile(context, context.packageName + FILE_PROVIDER_SUFFIX, file, name)
