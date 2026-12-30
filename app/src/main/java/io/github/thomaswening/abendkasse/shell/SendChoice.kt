package io.github.thomaswening.abendkasse.shell

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.components.showClosable
import io.github.thomaswening.abendkasse.saving.InvoiceEmail
import io.github.thomaswening.abendkasse.sending.SendOccasion
import io.github.thomaswening.abendkasse.sending.SendSheet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The invoice [number] whose way out is still to be chosen: the [email] that would carry it, and its [pdf]. */
internal class InvoiceToSend(val number: String, val occasion: SendOccasion, val email: InvoiceEmail, val pdf: ByteArray)

/** The [SendChoice] for the files of [files]. [scope] must outlive the screens. */
@Composable
internal fun rememberSendChoice(files: InvoiceFiles, snackbarHostState: SnackbarHostState, scope: CoroutineScope): SendChoice {
    val noEmailApp = stringResource(R.string.send_no_email_app)
    val noFile = stringResource(R.string.send_no_file)
    return remember(files, snackbarHostState, scope, noEmailApp, noFile) {
        SendChoice(files, snackbarHostState, scope, noEmailApp, noFile)
    }
}

/** Shows [choice] while an invoice waits for it. */
@Composable
internal fun SendChoiceSheet(choice: SendChoice) {
    val waiting = choice.waiting ?: return
    SendSheet(
        number = waiting.number,
        occasion = waiting.occasion,
        recipient = waiting.email.recipient,
        onEmail = choice::sendByEmail,
        onShare = choice::share,
        onClose = choice::close,
    )
}

/**
 * Asks how an invoice goes out and hands it to the app the performer chooses. [noEmailApp] and [noFile] are the messages when
 * that does not work ([REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022)).
 */
internal class SendChoice(
    private val files: InvoiceFiles,
    private val snackbarHostState: SnackbarHostState,
    private val scope: CoroutineScope,
    private val noEmailApp: String,
    private val noFile: String,
) {
    /** The invoice the performer is asked about, or null if none is. */
    var waiting by mutableStateOf<InvoiceToSend?>(null)
        private set

    fun ask(invoice: InvoiceToSend) {
        waiting = invoice
    }

    fun close() {
        waiting = null
    }

    fun sendByEmail() = handOver { invoice ->
        if (!files.emailStep.open(invoice.email)) snackbarHostState.showClosable(noEmailApp)
    }

    fun share() = handOver { invoice -> files.shareStep.open(invoice.email.pdf, invoice.email.attachmentName) }

    private fun handOver(open: suspend (InvoiceToSend) -> Unit) {
        val invoice = waiting ?: return
        close()
        scope.launch {
            if (isCopyReady(invoice)) open(invoice) else snackbarHostState.showClosable(noFile)
        }
    }

    /** The other app reads abendkasse's own copy. A redrawn one may not have been kept, on a phone without free space. */
    private suspend fun isCopyReady(invoice: InvoiceToSend): Boolean =
        files.ownCopies.fileOf(invoice.number).exists() || files.ownCopies.keep(invoice.number, invoice.pdf)
}
