package io.github.thomaswening.abendkasse.shell

import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.components.showClosable
import io.github.thomaswening.abendkasse.backup.ImportResult
import io.github.thomaswening.abendkasse.backup.StoredData
import io.github.thomaswening.abendkasse.settings.DataActions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate

/** The type of the export file, which Android's save dialog shows. */
private const val EXPORT_MIME_TYPE = "application/json"

/**
 * The types the open dialog offers for an import: every file, because file managers and Drive do not all label a
 * JSON file alike. A file that is not an export is refused with a message.
 */
private val IMPORT_MIME_TYPES = arrayOf("*/*")

/** The export file's proposed name, dated the day of the export. */
private fun exportFileName(today: LocalDate): String = "abendkasse-export-$today.json"

/** The import results that end in a message; [ImportResult.ProfileExists] ends in a question. */
private val REPORTED_IMPORT_RESULTS =
    listOf(ImportResult.Imported, ImportResult.DataExists, ImportResult.NotAnExport, ImportResult.NewerVersion)

@StringRes
private fun messageOf(result: ImportResult): Int = when (result) {
    ImportResult.Imported -> R.string.data_import_done
    ImportResult.DataExists -> R.string.data_import_data_exists
    ImportResult.NotAnExport -> R.string.data_import_not_an_export
    ImportResult.NewerVersion -> R.string.data_import_newer_version
    ImportResult.ProfileExists -> error("A stored profile is asked about, not reported.")
}

/**
 * Export, import and deleting all data through Android's save and open dialogs, with a message in
 * [snackbarHostState] after each ([REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025),
 * [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041),
 * [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042)).
 * [scope] must outlive the screen: an import or a deletion changes the profile, which changes the screen.
 * [content] draws the screen with the actions. [onImported] follows a successful import. [onReplacingData] comes before
 * an import or a deletion, so that nothing still on offer brings old data back into the new.
 */
@Composable
internal fun DataTransfer(
    storedData: StoredData,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope,
    onImported: () -> Unit = {},
    onReplacingData: () -> Unit = {},
    content: @Composable (DataActions) -> Unit,
) {
    val resolver = LocalContext.current.contentResolver
    val messages = Messages(
        exportDone = stringResource(R.string.data_export_done),
        exportFailed = stringResource(R.string.data_export_failed),
        importUnreadable = stringResource(R.string.data_import_unreadable),
        deleted = stringResource(R.string.data_deleted),
        importResults = REPORTED_IMPORT_RESULTS.associateWith { result -> stringResource(messageOf(result)) },
    )
    var fileAwaitingProfileQuestion by remember { mutableStateOf<String?>(null) }
    val show = { message: String -> scope.launch { snackbarHostState.showClosable(message) } }
    val report = { result: ImportResult ->
        if (result == ImportResult.Imported) onImported()
        show(messages.importResults.getValue(result))
    }
    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(EXPORT_MIME_TYPE)) { uri ->
        if (uri != null) {
            scope.launch {
                val isWritten = writeExport(resolver, uri, storedData)
                show(if (isWritten) messages.exportDone else messages.exportFailed)
            }
        }
    }
    /** Takes over the opened file, or asks first if a profile is stored. [text] is null if it could not be read. */
    suspend fun takeOver(text: String?) {
        if (text == null) {
            show(messages.importUnreadable)
            return
        }
        onReplacingData()
        val result = storedData.import(text, replacesProfile = false)
        if (result == ImportResult.ProfileExists) fileAwaitingProfileQuestion = text else report(result)
    }
    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { takeOver(readText(resolver, uri)) }
    }
    fileAwaitingProfileQuestion?.let { text ->
        ReplaceProfileDialog(
            onReplace = {
                fileAwaitingProfileQuestion = null
                scope.launch { report(storedData.import(text, replacesProfile = true)) }
            },
            onCancel = { fileAwaitingProfileQuestion = null },
        )
    }
    content(
        DataActions(
            onExport = { saveLauncher.launch(exportFileName(LocalDate.now())) },
            onImport = {
                // Refused before the open dialog, so the performer does not pick a file for nothing ([REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041)).
                scope.launch {
                    if (storedData.holdsData()) report(ImportResult.DataExists) else openLauncher.launch(IMPORT_MIME_TYPES)
                }
            },
            onDeleteAll = {
                onReplacingData()
                scope.launch {
                    storedData.deleteAll()
                    show(messages.deleted)
                }
            },
        ),
    )
}

/** The texts the actions show, read while composing because the actions run outside it. */
private class Messages(
    val exportDone: String,
    val exportFailed: String,
    val importUnreadable: String,
    val deleted: String,
    val importResults: Map<ImportResult, String>,
)

/** Asks before the file's profile replaces the stored one ([REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041)). */
@Composable
private fun ReplaceProfileDialog(onReplace: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.data_replace_profile_title)) },
        text = { Text(stringResource(R.string.data_replace_profile_text)) },
        confirmButton = { TextButton(onClick = onReplace) { Text(stringResource(R.string.data_replace_profile_confirm)) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.data_replace_profile_cancel)) } },
    )
}

/** Writes the export file to [uri]; false if the place the performer chose refused it. */
private suspend fun writeExport(resolver: ContentResolver, uri: Uri, storedData: StoredData): Boolean {
    val text = storedData.export(LocalDate.now())
    return withContext(Dispatchers.IO) {
        try {
            val stream = resolver.openOutputStream(uri, "wt") ?: return@withContext false
            stream.use { output -> output.write(text.toByteArray(Charsets.UTF_8)) }
            true
        } catch (problem: IOException) {
            false
        }
    }
}

/** The text of the file at [uri], or null if it cannot be read. */
private suspend fun readText(resolver: ContentResolver, uri: Uri): String? = withContext(Dispatchers.IO) {
    try {
        resolver.openInputStream(uri)?.use { input -> input.readBytes().toString(Charsets.UTF_8) }
    } catch (problem: IOException) {
        null
    }
}
