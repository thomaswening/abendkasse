package io.github.thomaswening.abendkasse.shell

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.thomaswening.abendkasse.backup.StoredData
import io.github.thomaswening.abendkasse.database.AbendkasseDatabase
import io.github.thomaswening.abendkasse.profile.ProfileStore
import io.github.thomaswening.abendkasse.profile.profileDataStore

/** The app's one window. It shows the setup on first start, then the start screen. */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The screens draw behind the system bars. The Scaffold of each screen leaves room for them.
        enableEdgeToEdge()
        val store = ProfileStore(applicationContext.profileDataStore)
        val storedData = StoredData(AbendkasseDatabase.open(applicationContext), store)
        setContent {
            AbendkasseTheme {
                AbendkasseApp(store, storedData)
            }
        }
    }
}
