package io.github.thomaswening.abendkasse.shell

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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

/** The app's one window. It shows the setup on first start, then the start screen, the invoice form and the preview. */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The screens draw behind the system bars. The Scaffold of each screen leaves room for them.
        enableEdgeToEdge()
        val store = ProfileStore(applicationContext.profileDataStore)
        val database = AbendkasseDatabase.open(applicationContext)
        val storedData = StoredData(database, store)
        val knownVenues = KnownVenues(database)
        val drafts = Drafts(database)
        val files = InvoiceFiles(
            archive = InvoiceArchive(database),
            documents = PhoneDocuments(applicationContext, InvoicePdfWriter(InvoiceFonts.fromAssets(assets))),
            ownCopies = OwnCopies(filesDir.resolve(OWN_COPIES_FOLDER)),
        )
        setContent {
            AbendkasseTheme {
                AbendkasseApp(store, storedData, knownVenues, drafts, files)
            }
        }
    }

    /** The window stays when the phone turns or switches to dark mode; only the system bars' icons need the new colour. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        enableEdgeToEdge()
    }
}
