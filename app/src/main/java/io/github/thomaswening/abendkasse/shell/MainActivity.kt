package io.github.thomaswening.abendkasse.shell

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.thomaswening.abendkasse.backup.StoredData
import io.github.thomaswening.abendkasse.database.AbendkasseDatabase
import io.github.thomaswening.abendkasse.database.InvoiceArchive
import io.github.thomaswening.abendkasse.database.KnownVenues
import io.github.thomaswening.abendkasse.profile.ProfileStore
import io.github.thomaswening.abendkasse.profile.profileDataStore

/** The app's one window. It shows the setup on first start, then the start screen and the invoice form. */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The screens draw behind the system bars. The Scaffold of each screen leaves room for them.
        enableEdgeToEdge()
        val store = ProfileStore(applicationContext.profileDataStore)
        val database = AbendkasseDatabase.open(applicationContext)
        val storedData = StoredData(database, store)
        val knownVenues = KnownVenues(database)
        setContent {
            AbendkasseTheme {
                AbendkasseApp(store, storedData, knownVenues, InvoiceArchive(database))
            }
        }
    }
}
