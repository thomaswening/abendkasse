package io.github.thomaswening.abendkasse.shell

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.thomaswening.abendkasse.backup.StoredData
import io.github.thomaswening.abendkasse.database.AbendkasseDatabase
import io.github.thomaswening.abendkasse.database.Drafts
import io.github.thomaswening.abendkasse.database.InvoiceArchive
import io.github.thomaswening.abendkasse.database.KnownVenues
import io.github.thomaswening.abendkasse.invoice.InvoiceFonts
import io.github.thomaswening.abendkasse.invoice.InvoicePdfWriter
import io.github.thomaswening.abendkasse.profile.ProfileStore
import io.github.thomaswening.abendkasse.profile.profileDataStore
import io.github.thomaswening.abendkasse.saving.OWN_COPIES_FOLDER
import io.github.thomaswening.abendkasse.saving.OwnCopies
import io.github.thomaswening.abendkasse.saving.PhoneDocuments
import io.github.thomaswening.abendkasse.saving.PhoneEmailStep
import io.github.thomaswening.abendkasse.saving.PhoneShareStep

/** The app's one window. It shows the setup on first start, then the start screen, the invoice form and the preview. */
class MainActivity : ComponentActivity() {

    /** Whether the shortcut "Neue Rechnung" was tapped and the form has not opened yet. */
    private var isNewInvoiceRequested by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The screens draw behind the system bars. The Scaffold of each screen leaves room for them.
        enableEdgeToEdge()
        publishNewInvoiceShortcut(this)
        // A window Android restores still holds the intent it was first opened with.
        isNewInvoiceRequested = savedInstanceState == null && intent.asksForNewInvoice()
        val store = ProfileStore(applicationContext.profileDataStore)
        val database = AbendkasseDatabase.open(applicationContext)
        val ownCopies = OwnCopies(filesDir.resolve(OWN_COPIES_FOLDER))
        val storedData = StoredData(database, store, ownCopies)
        val knownVenues = KnownVenues(database)
        val drafts = Drafts(database)
        val files = InvoiceFiles(
            archive = InvoiceArchive(database),
            documents = PhoneDocuments(applicationContext, InvoicePdfWriter(InvoiceFonts.fromAssets(assets))),
            ownCopies = ownCopies,
            emailStep = PhoneEmailStep(this),
            shareStep = PhoneShareStep(this),
        )
        setContent {
            AbendkasseTheme {
                AbendkasseApp(
                    store = store,
                    storedData = storedData,
                    knownVenues = knownVenues,
                    drafts = drafts,
                    files = files,
                    isNewInvoiceRequested = isNewInvoiceRequested,
                    onNewInvoiceOpened = { isNewInvoiceRequested = false },
                )
            }
        }
    }

    /** The shortcut was tapped while the window is open. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.asksForNewInvoice()) isNewInvoiceRequested = true
    }

    /** The window stays when the phone turns or switches to dark mode; only the system bars' icons need the new colour. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        enableEdgeToEdge()
    }
}
