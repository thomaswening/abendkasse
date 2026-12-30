package io.github.thomaswening.abendkasse.shell

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.components.showClosable
import io.github.thomaswening.abendkasse.database.KnownVenues
import io.github.thomaswening.abendkasse.profile.Profile
import io.github.thomaswening.abendkasse.saving.InvoiceEmail
import io.github.thomaswening.abendkasse.saving.OpenedInvoice
import io.github.thomaswening.abendkasse.saving.PDF_MIME_TYPE
import io.github.thomaswening.abendkasse.sending.SendOccasion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The texts that follow saving an invoice again. [saved] takes its number. */
internal data class OpenedInvoiceTexts(
    val saved: String,
    val notWritten: String,
)

/**
 * The [OpenedInvoiceActions] with the templates and the file names of [profile]. Remembered outside the opened invoice's
 * screen, because the save dialog runs in another app. [sendChoice] asks how to send. [scope] must outlive the screens.
 */
@Composable
internal fun rememberOpenedInvoiceActions(
    files: InvoiceFiles,
    knownVenues: KnownVenues,
    profile: Profile,
    sendChoice: SendChoice,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope,
): OpenedInvoiceActions {
    val texts = OpenedInvoiceTexts(
        saved = stringResource(R.string.save_done),
        notWritten = stringResource(R.string.opened_not_written),
    )
    var waitingForDialog by remember { mutableStateOf<OpenedInvoice?>(null) }
    val outcomes = remember(files, knownVenues, profile, sendChoice, snackbarHostState, scope, texts) {
        SendingAndSavingAgain(files, knownVenues, profile, sendChoice, snackbarHostState, scope, texts)
    }
    val saveDialog = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(PDF_MIME_TYPE)) { uri ->
        val opened = waitingForDialog
        waitingForDialog = null
        // A cancelled dialog changes nothing: the invoice stays open.
        if (opened != null && uri != null) outcomes.write(opened, uri)
    }
    return OpenedInvoiceActions(
        isWaitingForDialog = waitingForDialog != null,
        onSend = outcomes::send,
        onSaveAgain = { opened ->
            if (waitingForDialog == null) {
                waitingForDialog = opened
                saveDialog.launch(outcomes.fileNameOf(opened))
            }
        },
    )
}

/**
 * What the performer can do with an opened invoice
 * ([REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033)). [isWaitingForDialog] is true
 * while the save dialog is open.
 */
internal class OpenedInvoiceActions(
    val isWaitingForDialog: Boolean,
    val onSend: (OpenedInvoice) -> Unit,
    val onSaveAgain: (OpenedInvoice) -> Unit,
)

/** Sends an issued invoice or writes it to another place. Neither changes the invoice or its number. */
private class SendingAndSavingAgain(
    private val files: InvoiceFiles,
    private val knownVenues: KnownVenues,
    private val profile: Profile,
    private val sendChoice: SendChoice,
    private val snackbarHostState: SnackbarHostState,
    private val scope: CoroutineScope,
    private val texts: OpenedInvoiceTexts,
) {
    /** The name the profile's scheme gives the file, with the performer as on the invoice. */
    fun fileNameOf(opened: OpenedInvoice): String = with(opened.stored) {
        profile.fileNameScheme.fileName(invoice.number, gig, invoice.performer, isCorrected = invoice.replaces != null)
    }

    /** Asks how to send. The email has the profile's templates and the address the client has now, or none once it is deleted. */
    fun send(opened: OpenedInvoice) {
        scope.launch {
            val email = InvoiceEmail(
                recipient = recipientOf(opened),
                text = profile.emailTemplates.textFor(opened.number, opened.stored.gig),
                pdf = files.ownCopies.fileOf(opened.number),
                attachmentName = fileNameOf(opened),
            )
            sendChoice.ask(InvoiceToSend(opened.number, SendOccasion.OPENED, email, opened.pdf))
        }
    }

    /** Writes the PDF to [uri], the place chosen in the save dialog, and says whether that worked. */
    fun write(opened: OpenedInvoice, uri: Uri) {
        scope.launch {
            val isWritten = files.documents.writeTo(uri, opened.pdf)
            snackbarHostState.showClosable(if (isWritten) texts.saved.format(opened.number) else texts.notWritten)
        }
    }

    private suspend fun recipientOf(opened: OpenedInvoice): String =
        knownVenues.clients().firstOrNull { client -> client.id == opened.stored.clientId }?.email.orEmpty()
}
