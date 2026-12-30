package io.github.thomaswening.abendkasse.shell

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.addressbook.ClientEdit
import io.github.thomaswening.abendkasse.addressbook.ClientEditorScreen
import io.github.thomaswening.abendkasse.addressbook.ClientsScreen
import io.github.thomaswening.abendkasse.addressbook.VenueEdit
import io.github.thomaswening.abendkasse.addressbook.VenueEditorScreen
import io.github.thomaswening.abendkasse.addressbook.VenuesScreen
import io.github.thomaswening.abendkasse.backup.StoredData
import io.github.thomaswening.abendkasse.components.showClosable
import io.github.thomaswening.abendkasse.database.Drafts
import io.github.thomaswening.abendkasse.database.InvoiceArchive
import io.github.thomaswening.abendkasse.database.InvoiceToIssue
import io.github.thomaswening.abendkasse.database.KnownVenues
import io.github.thomaswening.abendkasse.database.ListedInvoice
import io.github.thomaswening.abendkasse.database.StoredInvoice
import io.github.thomaswening.abendkasse.form.InvoiceFormScreen
import io.github.thomaswening.abendkasse.form.InvoiceFormState
import io.github.thomaswening.abendkasse.form.OpenDraft
import io.github.thomaswening.abendkasse.form.Remembered
import io.github.thomaswening.abendkasse.form.changesNothing
import io.github.thomaswening.abendkasse.form.toCorrectionForm
import io.github.thomaswening.abendkasse.form.toForm
import io.github.thomaswening.abendkasse.form.toInvoiceToIssue
import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import io.github.thomaswening.abendkasse.invoice.IssuedNumbers
import io.github.thomaswening.abendkasse.invoice.ItemLineTemplate
import io.github.thomaswening.abendkasse.opened.OpenedInvoiceScreen
import io.github.thomaswening.abendkasse.preview.PreviewScreen
import io.github.thomaswening.abendkasse.profile.Profile
import io.github.thomaswening.abendkasse.profile.ProfileStore
import io.github.thomaswening.abendkasse.saving.EmailStep
import io.github.thomaswening.abendkasse.saving.InvoiceDocuments
import io.github.thomaswening.abendkasse.saving.InvoiceEmail
import io.github.thomaswening.abendkasse.saving.InvoiceOpening
import io.github.thomaswening.abendkasse.saving.InvoiceSaving
import io.github.thomaswening.abendkasse.saving.OpenedInvoice
import io.github.thomaswening.abendkasse.saving.OwnCopies
import io.github.thomaswening.abendkasse.saving.PDF_MIME_TYPE
import io.github.thomaswening.abendkasse.saving.SaveResult
import io.github.thomaswening.abendkasse.settings.SettingsDraft
import io.github.thomaswening.abendkasse.settings.SettingsScreen
import io.github.thomaswening.abendkasse.setup.SetupScreen
import io.github.thomaswening.abendkasse.setup.SetupState
import io.github.thomaswening.abendkasse.start.StartScreen
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** What the store holds: nothing read yet, no profile (first start), or the profile. */
private sealed interface StoredProfile {
    data object Loading : StoredProfile
    data object Missing : StoredProfile
    data class Present(val profile: Profile) : StoredProfile
}

/** Which screen is shown once a profile exists. */
private sealed interface Destination {
    data object Start : Destination

    /** The settings, with the changes not yet saved. */
    data class Settings(val draft: SettingsDraft) : Destination

    /** The profile's details, opened from the settings, which keep their unsaved [settings]. */
    data class EditProfile(val settings: Settings) : Destination

    /** The stored venues, opened from the settings, which keep their unsaved [settings] ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)). */
    data class Venues(val settings: Settings) : Destination

    /** The stored clients, as [Venues]. */
    data class Clients(val settings: Settings) : Destination

    /** The editor of one venue from the list [venues]. */
    data class EditVenue(val edit: VenueEdit, val venues: Venues) : Destination

    /** The editor of one client, opened from [origin]: the list of clients or an invoice. */
    data class EditClient(val edit: ClientEdit, val origin: Destination) : Destination

    /**
     * The invoice form, as the performer filled it in so far, and the [draft] that keeps it. [isReopened] tells a
     * draft from the start screen from a new invoice. [isRefusedAsUnchanged] is true from the tap that would have corrected
     * nothing until the next change.
     */
    data class NewInvoice(
        val form: InvoiceFormState,
        val draft: OpenDraft,
        val isReopened: Boolean,
        val isRefusedAsUnchanged: Boolean = false,
    ) : Destination

    /** The preview of the invoice [save] is about to save, with its first [page] as a picture. */
    class Preview(val save: PendingSave, val page: ImageBitmap) : Destination

    /** An issued invoice, [opened] from the list ([REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033)). */
    class IssuedInvoice(val opened: OpenedInvoice) : Destination

    /** Whether leaving this screen would lose a change to [profile], a venue or a client. */
    fun hasUnsavedChanges(profile: Profile): Boolean = when (this) {
        // An invoice being written is always kept as a draft.
        Start, is NewInvoice, is Preview, is IssuedInvoice -> false
        is Settings -> draft != SettingsDraft.of(profile)
        is EditProfile -> true
        is Venues -> settings.hasUnsavedChanges(profile)
        is Clients -> settings.hasUnsavedChanges(profile)
        is EditVenue -> edit.isChanged || venues.hasUnsavedChanges(profile)
        is EditClient -> edit.isChanged || origin.hasUnsavedChanges(profile)
    }

    /** The draft of the invoice being written, or null if none is. */
    fun openDraft(): OpenDraft? = when (this) {
        is NewInvoice -> draft
        is Preview -> save.form.draft
        is EditClient -> origin.openDraft()
        Start, is Settings, is EditProfile, is Venues, is Clients, is EditVenue, is IssuedInvoice -> null
    }
}

/**
 * An invoice on its way to the save dialog: the form it came from, to return to, the invoice, its PDF, the file name
 * the dialog proposes ([REQ-020](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-020)) and the
 * [email] that follows ([REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022)).
 */
private class PendingSave(
    val form: Destination.NewInvoice,
    val toIssue: InvoiceToIssue,
    val pdf: ByteArray,
    val fileName: String,
    val email: InvoiceEmail,
)

/**
 * What the app needs to save and send an invoice: the [archive], the files
 * ([REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019)) and the email
 * ([REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022)).
 */
internal class InvoiceFiles(
    val archive: InvoiceArchive,
    val documents: InvoiceDocuments,
    val ownCopies: OwnCopies,
    val emailStep: EmailStep,
)

/** What the invoice form offers and suggests, and the numbers it checks against. */
private data class FormData(val remembered: Remembered, val issuedNumbers: IssuedNumbers)

/**
 * The app's screens. On first start, while [store] has no profile, the setup is shown; once it has saved one,
 * the start screen ([REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046)).
 * The setup and the settings export, import and delete [storedData]. The invoice form offers [knownVenues] and
 * proposes the next number of the archive in [files], which also save the invoice. "Neue Rechnung" opens the form
 * [newInvoiceForm] gives for the profile's item line template. Every entry goes into [drafts], which the start screen
 * lists ([REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051)).
 * [currentDay] says which day it is, read again when the performer returns to the app. [isNewInvoiceRequested] turns true
 * when the performer taps the shortcut "Neue Rechnung"; the app calls [onNewInvoiceOpened] once it shows the form.
 */
@Composable
internal fun AbendkasseApp(
    store: ProfileStore,
    storedData: StoredData,
    knownVenues: KnownVenues,
    drafts: Drafts,
    files: InvoiceFiles,
    modifier: Modifier = Modifier,
    currentDay: () -> LocalDate = LocalDate::now,
    newInvoiceForm: (ItemLineTemplate) -> InvoiceFormState = { template -> InvoiceFormState.startingAt(LocalDateTime.now(), template) },
    isNewInvoiceRequested: Boolean = false,
    onNewInvoiceOpened: () -> Unit = {},
) {
    val storedProfiles = remember(store) {
        store.profile.map { profile -> profile?.let(StoredProfile::Present) ?: StoredProfile.Missing }
    }
    val storedProfile by storedProfiles.collectAsState(initial = StoredProfile.Loading)
    // Lives as long as the app's window, so that an import or a deletion that changes the screen still finishes.
    val scope = rememberCoroutineScope()
    // One for all screens, so that the message after deleting all data still shows on the setup.
    val snackbarHostState = remember { SnackbarHostState() }
    val onExport = rememberExport(storedData, snackbarHostState, scope)
    when (val stored = storedProfile) {
        StoredProfile.Loading -> Unit
        StoredProfile.Missing -> DataTransfer(storedData, snackbarHostState, scope, onExport) { dataActions ->
            SetupScreen(
                onDone = { performer -> scope.launch { store.save(Profile.withDefaults(performer)) } },
                modifier = modifier,
                onImport = dataActions.onImport,
                snackbarHostState = snackbarHostState,
            )
        }
        is StoredProfile.Present -> ProfileScreens(
            profile = stored.profile,
            onSave = { profile -> scope.launch { store.save(profile) } },
            transfer = Transfer(storedData, snackbarHostState, scope, onExport),
            knownVenues = knownVenues,
            drafts = drafts,
            files = files,
            currentDay = currentDay,
            newInvoiceForm = newInvoiceForm,
            isNewInvoiceRequested = isNewInvoiceRequested,
            onNewInvoiceOpened = onNewInvoiceOpened,
            modifier = modifier,
        )
    }
}

/** What the settings need to export, import and delete the stored data. */
private class Transfer(
    val storedData: StoredData,
    val snackbarHostState: SnackbarHostState,
    val scope: CoroutineScope,
    val onExport: () -> Unit,
)

/** The screens once [profile] exists. [onSave] stores a changed profile. */
@Composable
private fun ProfileScreens(
    profile: Profile,
    onSave: (Profile) -> Unit,
    transfer: Transfer,
    knownVenues: KnownVenues,
    drafts: Drafts,
    files: InvoiceFiles,
    currentDay: () -> LocalDate,
    newInvoiceForm: (ItemLineTemplate) -> InvoiceFormState,
    isNewInvoiceRequested: Boolean,
    onNewInvoiceOpened: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val archive = files.archive
    var destination by remember { mutableStateOf<Destination>(Destination.Start) }
    // Saved, because the email app opens on top of it and Android may close abendkasse meanwhile.
    var isShowingRetentionNotice by rememberSaveable { mutableStateOf(false) }
    val saving = remember(files) { InvoiceSaving(archive, files.documents, files.ownCopies) }
    val opening = remember(files) { InvoiceOpening(archive, files.documents, files.ownCopies) }
    val openedActions = rememberOpenedInvoiceActions(files, knownVenues, profile, transfer.snackbarHostState, transfer.scope)
    // Back from an opened invoice, the list is where the performer left it. After any other screen it starts at the top.
    val isListInUse = destination is Destination.Start || destination is Destination.IssuedInvoice
    val listState = remember(isListInUse) { LazyListState() }
    val messages = SaveMessages(
        saved = stringResource(R.string.save_done),
        savedWithoutEmail = stringResource(R.string.save_done_no_email_app),
        notWritten = stringResource(R.string.save_not_written),
        numberIssued = stringResource(R.string.save_number_issued),
        corrected = stringResource(R.string.correction_done),
        correctedWithoutEmail = stringResource(R.string.correction_done_no_email_app),
        correctionNotWritten = stringResource(R.string.correction_not_written),
    )
    val interruptedMessage = stringResource(R.string.save_interrupted)
    val show = { message: String -> transfer.scope.launch { transfer.snackbarHostState.showClosable(message) } }
    val listedDrafts by remember(drafts) { drafts.listed }.collectAsState(initial = null)
    val undoLabel = stringResource(R.string.undo)
    val undoOffers = remember(transfer.snackbarHostState, transfer.scope, undoLabel) {
        UndoOffers(transfer.snackbarHostState, transfer.scope, undoLabel)
    }
    val draftActions = rememberDraftActions(drafts, transfer.snackbarHostState, transfer.scope, undoOffers)
    val deletedMessage = stringResource(R.string.stored_deleted)
    val deletedVenuesMessage = stringResource(R.string.venues_deleted_several)
    val deletedClientsMessage = stringResource(R.string.clients_deleted_several)
    val savedMessage = stringResource(R.string.editor_saved)
    val listedVenues by remember(knownVenues) { knownVenues.listedVenues }.collectAsState(initial = null)
    val listedClients by remember(knownVenues) { knownVenues.listedClients }.collectAsState(initial = null)
    var today by remember { mutableStateOf(currentDay()) }
    // The app may have waited in the background for days: a draft's invoice date is the day the performer returns.
    LifecycleResumeEffect(currentDay) {
        today = currentDay()
        onPauseOrDispose {}
    }
    // Remembered outside the save dialog, which runs in another app while this one may be paused.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var waitingForDialog by remember { mutableStateOf<PendingSave?>(null) }
    val saveDialog = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(PDF_MIME_TYPE)) { uri ->
        val pending = waitingForDialog
        if (pending == null) {
            // Android closed abendkasse while the dialog was open. The dialog left an empty file, the form its draft.
            if (uri != null) {
                transfer.scope.launch { files.documents.deleteEmptyAt(uri) }
                show(interruptedMessage)
            }
            return@rememberLauncherForActivityResult
        }
        // A cancelled save returns to the form and uses no number ([REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019)).
        if (uri == null) {
            waitingForDialog = null
            destination = pending.form
            return@rememberLauncherForActivityResult
        }
        transfer.scope.launch {
            val result = saving.save(pending.toIssue, pending.pdf, uri)
            waitingForDialog = null
            when (result) {
                is SaveResult.Saved -> {
                    destination = Destination.Start
                    isShowingRetentionNotice = result.isFirstInvoice
                    // Android lets an app open another one only while it is in front, which it may not be again yet.
                    val isEmailOpen = lifecycle.withResumed { files.emailStep.open(pending.email) }
                    show(messages.after(result, isEmailOpen))
                }
                is SaveResult.NotWritten -> show(messages.after(result))
                is SaveResult.NotIssued -> {
                    destination = pending.form
                    show(messages.numberIssued.format(result.number))
                }
            }
        }
    }
    val openSaveDialog = { pending: PendingSave ->
        // A second tap, before the dialog covers the button, opens no second one.
        if (waitingForDialog == null) {
            waitingForDialog = pending
            saveDialog.launch(pending.fileName)
        }
    }
    val openNewInvoice = {
        destination = Destination.NewInvoice(newInvoiceForm(profile.itemLineTemplate), OpenDraft(drafts), isReopened = false)
    }
    val readRemembered = suspend {
        Remembered(knownVenues.mostRecentFirst(), knownVenues.clients(), knownVenues.pastInvoices(), profile.switches)
    }
    val openInvoice: suspend (InvoiceNumber) -> Unit = { number ->
        val openedFrom = destination
        val opened = opening.open(number)
        // The performer may have tapped something else while the PDF was read.
        if (opened != null && destination == openedFrom) destination = Destination.IssuedInvoice(opened)
    }
    val alreadyReplaced = stringResource(R.string.correction_already_replaced)
    // The shortcut waits for the save dialog to close, and for changes to the settings, the profile, a venue or a
    // client to be saved or discarded. An invoice being written stays behind as a draft.
    val canOpenNewInvoice = waitingForDialog == null && !openedActions.isWaitingForDialog && !destination.hasUnsavedChanges(profile)
    LaunchedEffect(isNewInvoiceRequested, canOpenNewInvoice) {
        if (!isNewInvoiceRequested || !canOpenNewInvoice) return@LaunchedEffect
        destination.openDraft()?.let(draftActions::leave)
        openNewInvoice()
        onNewInvoiceOpened()
    }
    if (isShowingRetentionNotice) {
        RetentionNotice(onDismiss = { isShowingRetentionNotice = false })
    }
    when (val shown = destination) {
        Destination.Start -> StartScreen(
            invoices = produceState<List<ListedInvoice>?>(null, archive) { value = archive.listed() }.value,
            onNewInvoice = openNewInvoice,
            drafts = listedDrafts,
            onOpenDraft = { listed ->
                transfer.scope.launch {
                    val content = drafts.content(listed.id) ?: return@launch
                    val correctedNumber = content.correction?.let { correction -> InvoiceNumber(correction.year, correction.sequence) }
                    val replacement = correctedNumber?.let { number -> archive.replacementOf(number) }
                    if (correctedNumber != null && replacement != null) {
                        openInvoice(correctedNumber)
                        show(alreadyReplaced.format(correctedNumber, replacement.number))
                        return@launch
                    }
                    val corrected = correctedNumber?.let { number -> archive.invoice(number) }
                    val form = content.toForm(profile.itemLineTemplate, readRemembered(), currentDay(), corrected)
                    destination = Destination.NewInvoice(form, OpenDraft(drafts, listed.id, opened = form), isReopened = true)
                }
            },
            onDeleteDraft = { listed -> draftActions.delete(listed.id) },
            onOpenInvoice = { listed -> transfer.scope.launch { openInvoice(listed.number) } },
            listState = listState,
            onOpenSettings = { destination = Destination.Settings(SettingsDraft.of(profile)) },
            modifier = modifier,
            snackbarHostState = transfer.snackbarHostState,
        )
        is Destination.Settings -> DataTransfer(
            storedData = transfer.storedData,
            snackbarHostState = transfer.snackbarHostState,
            scope = transfer.scope,
            onExport = transfer.onExport,
            onImported = { destination = Destination.Start },
            onReplacingData = undoOffers::withdraw,
        ) { dataActions ->
            SettingsScreen(
                draft = shown.draft,
                performer = profile.performer,
                onChange = { draft -> destination = Destination.Settings(draft) },
                onSave = {
                    onSave(shown.draft.appliedTo(profile))
                    destination = Destination.Start
                },
                onEditProfile = { destination = Destination.EditProfile(shown) },
                onOpenVenues = { destination = Destination.Venues(shown) },
                onOpenClients = { destination = Destination.Clients(shown) },
                onBack = { destination = Destination.Start },
                modifier = modifier,
                hasUnsavedChanges = shown.hasUnsavedChanges(profile),
                dataActions = dataActions,
                snackbarHostState = transfer.snackbarHostState,
            )
        }
        is Destination.EditProfile -> {
            SetupScreen(
                onDone = { performer ->
                    onSave(profile.copy(performer = performer))
                    destination = shown.settings
                },
                initialState = SetupState.editing(profile.performer),
                doneLabel = R.string.setup_save,
                onLeave = { destination = shown.settings },
                modifier = modifier,
            )
        }
        is Destination.Venues -> VenuesScreen(
            venues = listedVenues,
            onOpen = { venue -> destination = Destination.EditVenue(VenueEdit(venue), shown) },
            onDelete = { venue ->
                undoOffers.offer(
                    delete = { knownVenues.delete(venue) },
                    message = { deleted -> deletedMessage.format(deleted.venue.name) },
                    severalMessage = deletedVenuesMessage,
                    restore = { deleted -> knownVenues.restore(deleted) },
                )
            },
            onBack = { destination = shown.settings },
            modifier = modifier,
            snackbarHostState = transfer.snackbarHostState,
        )
        is Destination.Clients -> ClientsScreen(
            clients = listedClients,
            onOpen = { client -> destination = Destination.EditClient(ClientEdit(client), shown) },
            onDelete = { client ->
                undoOffers.offer(
                    delete = { knownVenues.delete(client) },
                    message = { deleted -> deletedMessage.format(deleted.client.name) },
                    severalMessage = deletedClientsMessage,
                    restore = { deleted -> knownVenues.restore(deleted) },
                )
            },
            onBack = { destination = shown.settings },
            modifier = modifier,
            snackbarHostState = transfer.snackbarHostState,
        )
        is Destination.EditVenue -> VenueEditorScreen(
            edit = shown.edit,
            stored = listedVenues.orEmpty(),
            onChange = { changed -> destination = shown.copy(edit = changed) },
            onSave = { venue ->
                transfer.scope.launch {
                    knownVenues.update(venue)
                    destination = shown.venues
                    show(savedMessage)
                }
            },
            onBack = { destination = shown.venues },
            modifier = modifier,
            snackbarHostState = transfer.snackbarHostState,
        )
        is Destination.EditClient -> ClientEditorScreen(
            edit = shown.edit,
            isFromInvoice = shown.origin is Destination.NewInvoice,
            onChange = { changed -> destination = shown.copy(edit = changed) },
            onSave = { saved ->
                transfer.scope.launch {
                    knownVenues.update(saved)
                    val origin = shown.origin
                    destination = if (origin is Destination.NewInvoice) {
                        origin.copy(form = origin.form.afterClientEdited(saved))
                    } else {
                        origin
                    }
                    show(savedMessage)
                }
            },
            onBack = { destination = shown.origin },
            modifier = modifier,
            snackbarHostState = transfer.snackbarHostState,
        )
        is Destination.NewInvoice -> {
            // The app may have stayed in front since before midnight.
            LaunchedEffect(shown.draft) { today = currentDay() }
            val formData by produceState<FormData?>(null, knownVenues, archive) {
                value = FormData(readRemembered(), archive.issuedNumbers())
            }
            // Shown once the numbers are read, so that the proposed number is never one already issued.
            val data = formData ?: return
            val form = shown.form.datedOn(today)
            // The shortcut can replace the form while its question about the notes is open.
            key(shown.draft) {
                InvoiceFormScreen(
                    state = form,
                    remembered = data.remembered,
                    issuedNumbers = data.issuedNumbers,
                    today = today,
                    currentDay = currentDay,
                    onChange = { changed ->
                        today = currentDay()
                        destination = shown.copy(form = changed, isRefusedAsUnchanged = false)
                        transfer.scope.launch { shown.draft.keep(changed) }
                    },
                    onGenerate = { checked ->
                        transfer.scope.launch {
                            val toSave = shown.copy(form = checked, isRefusedAsUnchanged = false)
                            if (toSave.correctsNothing(profile, data.issuedNumbers, archive)) {
                                destination = toSave.copy(isRefusedAsUnchanged = true)
                                return@launch
                            }
                            val pending = pendingSaveOf(toSave, profile, data.issuedNumbers, files)
                            // Without the preview, the save dialog follows the button at once ([REQ-047](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-047)).
                            if (profile.switches.isPreviewOn) {
                                destination = Destination.Preview(pending, files.documents.pageOf(pending.pdf))
                            } else {
                                openSaveDialog(pending)
                            }
                        }
                    },
                    onBack = {
                        destination = Destination.Start
                        draftActions.leave(shown.draft)
                    },
                    onEditClient = { client -> destination = Destination.EditClient(ClientEdit(client), shown.copy(isRefusedAsUnchanged = false)) },
                    modifier = modifier,
                    isRefusedAsUnchanged = shown.isRefusedAsUnchanged,
                    title = if (shown.isReopened) R.string.form_title_draft else R.string.form_title,
                    onDelete = {
                        destination = Destination.Start
                        draftActions.delete(shown.draft)
                    }.takeIf { form.hasEntries },
                    snackbarHostState = transfer.snackbarHostState,
                )
            }
        }
        is Destination.IssuedInvoice -> OpenedInvoiceScreen(
            opened = shown.opened,
            onSend = { openedActions.onSend(shown.opened) },
            onCorrect = {
                transfer.scope.launch {
                    val correction = openedCorrection(shown.opened.stored, drafts, profile.itemLineTemplate, readRemembered(), currentDay())
                    // The performer may have left the invoice while its draft was read.
                    if (destination == shown) {
                        // A deleted correction brought back now would be a second one of the same invoice.
                        undoOffers.withdraw()
                        destination = correction
                    }
                }
            },
            onOpenNewest = { number -> transfer.scope.launch { openInvoice(number) } },
            onSaveAgain = { openedActions.onSaveAgain(shown.opened) },
            onBack = { destination = Destination.Start },
            modifier = modifier,
            snackbarHostState = transfer.snackbarHostState,
        )
        is Destination.Preview -> PreviewScreen(
            page = shown.page,
            number = shown.save.toIssue.invoice.number,
            onSave = { openSaveDialog(shown.save) },
            onBack = { destination = shown.save.form },
            modifier = modifier,
            snackbarHostState = transfer.snackbarHostState,
        )
    }
}

/**
 * The form that corrects [stored]: its draft as the performer left it, or a new one with everything the invoice holds. There
 * is never a second draft for the same invoice ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)).
 * Decided by Thomas, 26 December 2026.
 */
private suspend fun openedCorrection(
    stored: StoredInvoice,
    drafts: Drafts,
    template: ItemLineTemplate,
    remembered: Remembered,
    today: LocalDate,
): Destination.NewInvoice {
    val draft = InvoiceNumber.parse(stored.invoice.number)?.let { number -> drafts.correctionOf(number) }
    if (draft == null) {
        return Destination.NewInvoice(stored.toCorrectionForm(template, remembered, today), OpenDraft(drafts), isReopened = false)
    }
    val form = draft.content.toForm(template, remembered, today, corrected = stored)
    return Destination.NewInvoice(form, OpenDraft(drafts, draft.id, opened = form), isReopened = true)
}

/** Whether this form is a correction that would leave its invoice as it is ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)). */
private suspend fun Destination.NewInvoice.correctsNothing(profile: Profile, issuedNumbers: IssuedNumbers, archive: InvoiceArchive): Boolean {
    val corrected = form.correction?.corrected?.number ?: return false
    val stored = archive.invoice(corrected) ?: return false
    return form.changesNothing(form.toInvoiceToIssue(profile.performer, issuedNumbers), stored)
}

/** The PDF of the invoice [form] describes, with the file name and the email the profile's templates give it. */
private suspend fun pendingSaveOf(
    form: Destination.NewInvoice,
    profile: Profile,
    issuedNumbers: IssuedNumbers,
    files: InvoiceFiles,
): PendingSave {
    val toIssue = form.form.toInvoiceToIssue(profile.performer, issuedNumbers).copy(draftId = form.draft.storedId())
    val fileName = profile.fileNameScheme.fileName(
        number = toIssue.invoice.number,
        gig = toIssue.gig,
        performer = profile.performer,
        isCorrected = toIssue.invoice.replaces != null,
    )
    val email = InvoiceEmail(
        recipient = form.form.recipient,
        text = profile.emailTemplates.textFor(toIssue.invoice.number, toIssue.gig),
        pdf = files.ownCopies.fileOf(toIssue.invoice.number),
        attachmentName = fileName,
    )
    return PendingSave(form, toIssue, files.documents.pdfOf(toIssue.invoice), fileName, email)
}

/**
 * The texts that follow a save, read while composing because the save runs outside it. Each takes the number. A correction
 * that keeps its number has its own ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)).
 */
private class SaveMessages(
    val saved: String,
    val savedWithoutEmail: String,
    val notWritten: String,
    val numberIssued: String,
    val corrected: String,
    val correctedWithoutEmail: String,
    val correctionNotWritten: String,
) {
    fun after(result: SaveResult.Saved, isEmailOpen: Boolean): String {
        val withEmail = if (result.isCorrectedInPlace) corrected else saved
        val withoutEmail = if (result.isCorrectedInPlace) correctedWithoutEmail else savedWithoutEmail
        return (if (isEmailOpen) withEmail else withoutEmail).format(result.number)
    }

    fun after(result: SaveResult.NotWritten): String =
        (if (result.isCorrectedInPlace) correctionNotWritten else notWritten).format(result.number)
}

/**
 * Says once, after the first invoice is saved, that invoices are kept for eight years and that abendkasse's own copy
 * is not an archive ([REQ-021](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-021)).
 * Worded by Thomas, 20 December 2026.
 */
@Composable
private fun RetentionNotice(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.retention_title)) },
        text = { Text(stringResource(R.string.retention_text)) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.retention_confirm)) } },
    )
}
