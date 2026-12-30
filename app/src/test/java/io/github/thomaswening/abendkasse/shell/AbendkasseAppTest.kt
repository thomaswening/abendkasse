package io.github.thomaswening.abendkasse.shell

import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import io.github.thomaswening.abendkasse.backup.StoredData
import io.github.thomaswening.abendkasse.components.createAppComposeRule
import io.github.thomaswening.abendkasse.database.Drafts
import io.github.thomaswening.abendkasse.database.InvoiceArchive
import io.github.thomaswening.abendkasse.database.KnownVenues
import io.github.thomaswening.abendkasse.database.emptyDatabase
import io.github.thomaswening.abendkasse.invoice.INVENTED_PROFILE
import io.github.thomaswening.abendkasse.profile.ProfileStore
import io.github.thomaswening.abendkasse.profile.inMemoryProfileStore
import io.github.thomaswening.abendkasse.saving.FakeDocuments
import io.github.thomaswening.abendkasse.saving.FakeEmailStep
import io.github.thomaswening.abendkasse.saving.FakeShareStep
import io.github.thomaswening.abendkasse.saving.OWN_COPIES_FOLDER
import io.github.thomaswening.abendkasse.saving.OwnCopies
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** How long a test waits for the store to be read, in milliseconds. */
private const val STORE_TIMEOUT_MILLIS = 5_000L

/** Tests of which screen the app shows, with a store in a temporary folder ([REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046)). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel7)
class AbendkasseAppTest {

    @get:Rule
    val composeRule = createAppComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val storeScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    @After
    fun closeStore() {
        storeScope.cancel()
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `on first start the app opens on the setup`() {
        // Arrange
        val store = newStore()

        // Act
        showApp(store)

        // Assert
        waitForText("Name und Anschrift")
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `with a profile the app opens on the start screen`() {
        // Arrange
        val store = newStore()
        runBlocking { store.save(INVENTED_PROFILE) }

        // Act
        showApp(store)

        // Assert
        waitForText("Neue Rechnung")
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046), [REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014) */
    @Test
    fun `Neue Rechnung opens the invoice form`() {
        // Arrange
        val store = newStore()
        runBlocking { store.save(INVENTED_PROFILE) }
        showApp(store)
        waitForText("Neue Rechnung")

        // Act
        composeRule.onNodeWithText("Neue Rechnung").performClick()

        // Assert
        waitForText("1 von 2: Auftritt")
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046), [REQ-010](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-010) */
    @Test
    fun `finishing the setup stores the profile and shows the start screen`() {
        // Arrange
        val store = newStore()
        showApp(store)
        waitForText("Name und Anschrift")
        stepThroughSetupWithTheInventedPerformer()

        // Act
        composeRule.onNodeWithText("Fertig").performClick()

        // Assert
        waitForText("Neue Rechnung")
        assertEquals(INVENTED_PROFILE, runBlocking { store.profile.first() })
    }

    /** [REQ-041](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-041) */
    @Test
    fun `on first start the setup offers the import`() {
        // Act
        showApp(newStore())

        // Assert
        waitForText("Daten aus Datei übernehmen")
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `the start screen leads to the settings`() {
        // Arrange
        val store = newStore()
        runBlocking { store.save(INVENTED_PROFILE) }
        showApp(store)
        waitForText("Einstellungen")

        // Act
        composeRule.onNodeWithText("Einstellungen").performClick()

        // Assert
        waitForText("Vorschau vor dem Speichern zeigen")
    }

    @Test
    fun `leaving changed settings asks before discarding the changes`() {
        // Arrange
        openSettingsWithTheInventedProfile()
        composeRule.onNodeWithText("Beginn und Ende").performClick()

        // Act
        composeRule.onNodeWithContentDescription("Zurück").performClick()

        // Assert
        composeRule.onNodeWithText("Änderungen verwerfen?").assertExists()
    }

    @Test
    fun `leaving unchanged settings returns to the start screen`() {
        // Arrange
        openSettingsWithTheInventedProfile()

        // Act
        composeRule.onNodeWithContentDescription("Zurück").performClick()

        // Assert
        waitForText("Neue Rechnung")
    }

    /** [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042), [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `deleting all data in the settings brings back the setup`() {
        // Arrange
        openSettingsWithTheInventedProfile(inMemoryProfileStore())
        composeRule.onNodeWithText("Alle Daten löschen").performScrollTo().performClick()

        // Act
        composeRule.onNodeWithText("Löschen").performClick()

        // Assert
        waitForText("Name und Anschrift")
    }

    /** [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042) */
    @Test
    fun `after deleting all data the setup says so`() {
        // Arrange
        openSettingsWithTheInventedProfile(inMemoryProfileStore())
        composeRule.onNodeWithText("Alle Daten löschen").performScrollTo().performClick()

        // Act
        composeRule.onNodeWithText("Löschen").performClick()

        // Assert
        waitForText("Alle Daten gelöscht")
    }

    private fun openSettingsWithTheInventedProfile(store: ProfileStore = newStore()) {
        runBlocking { store.save(INVENTED_PROFILE) }
        showApp(store)
        waitForText("Einstellungen")
        composeRule.onNodeWithText("Einstellungen").performClick()
        waitForText("Vorschau vor dem Speichern zeigen")
    }

    private fun newStore(): ProfileStore = ProfileStore(
        PreferenceDataStoreFactory.create(scope = storeScope, produceFile = { folder.root.resolve("profile.preferences_pb") }),
    )

    private fun showApp(store: ProfileStore) {
        composeRule.setContent {
            AbendkasseTheme {
                val database = emptyDatabase()
                val files = InvoiceFiles(InvoiceArchive(database), FakeDocuments(), OwnCopies(folder.root.resolve(OWN_COPIES_FOLDER)), FakeEmailStep(), FakeShareStep())
                AbendkasseApp(store, StoredData(database, store, files.ownCopies), KnownVenues(database), Drafts(database), files)
            }
        }
    }

    private fun waitForText(text: String) {
        composeRule.waitUntil(STORE_TIMEOUT_MILLIS) { composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    /** Types the invented performer into the setup, step by step, and taps "Weiter" up to the last step. */
    private fun stepThroughSetupWithTheInventedPerformer() {
        TYPED_STEPS.dropLast(1).forEach { fields ->
            typeInto(fields)
            composeRule.onNodeWithText("Weiter").performClick()
        }
        typeInto(TYPED_STEPS.last())
    }

    private fun typeInto(fields: List<Pair<String, String>>) {
        fields.forEach { (label, text) -> composeRule.onNodeWithText(label).performTextInput(text) }
    }
}

/**
 * What a performer types into the setup's fields, by label, one list per step: the invented performer's details.
 * The account holder is proposed from the name.
 */
private val TYPED_STEPS = listOf(
    listOf(
        "Name" to "Max Mustermann",
        "Bühnenname (freiwillig)" to "DJ Example",
        "Straße und Hausnummer" to "Musterstraße 12",
        "PLZ" to "20095",
        "Ort" to "Hamburg",
    ),
    listOf("E-Mail (freiwillig)" to "max@example.com", "Telefon (freiwillig)" to "+49 40 1234567"),
    listOf("Nummer" to "12/345/67890"),
    listOf("IBAN" to "DE89 3704 0044 0532 0130 00", "BIC (freiwillig)" to "COBADEFFXXX", "Bank (freiwillig)" to "Beispielbank"),
)
