package io.github.thomaswening.abendkasse.shell

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.thomaswening.abendkasse.start.StartScreen

/** The app's one window. It shows the start screen. */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The screens draw behind the system bars. The Scaffold of each screen leaves room for them.
        enableEdgeToEdge()
        setContent {
            AbendkasseTheme {
                // The invoice form comes in Phase 3 (docs/roadmap.md). Until then the button does nothing.
                StartScreen(onNewInvoice = {})
            }
        }
    }
}
