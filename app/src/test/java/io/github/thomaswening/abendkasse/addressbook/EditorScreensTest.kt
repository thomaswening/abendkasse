package io.github.thomaswening.abendkasse.addressbook

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.thomaswening.abendkasse.components.createAppComposeRule
import io.github.thomaswening.abendkasse.database.KnownClient
import io.github.thomaswening.abendkasse.database.KnownVenue
import io.github.thomaswening.abendkasse.form.EXAMPLE_EVENTS_WITH_EMAIL
import io.github.thomaswening.abendkasse.form.STADTHALLE_KIEL
import io.github.thomaswening.abendkasse.form.STADTHALLE_LUEBECK
import io.github.thomaswening.abendkasse.shell.AbendkasseTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Where CI collects the screenshots for the pull request's demo report. */
private const val SCREENSHOT_FOLDER = "build/outputs/roborazzi"

private const val STORED_VENUE_MESSAGE = "„Stadthalle“ in Lübeck gibt es schon. Ergänze den Stadtteil, zum Beispiel Lübeck-Süd."
private const val POSTAL_CODE_MESSAGE = "Die PLZ hat fünf Ziffern."

/** Tests of the editors of a venue and a client ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)). The screenshot tests compare nothing. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel7)
class EditorScreensTest {

    @get:Rule
    val composeRule = createAppComposeRule()

    private val savedVenues = mutableListOf<KnownVenue>()
    private val savedClients = mutableListOf<KnownClient>()
    private var backCount = 0

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `Speichern stores the changed venue`() {
        // Arrange
        showVenueEditor()
        composeRule.onNodeWithText("Kiel").performTextReplacement("Kiel-Süd")

        // Act
        composeRule.onNodeWithText("Speichern").performClick()

        // Assert
        assertEquals(listOf(STADTHALLE_KIEL.copy(city = "Kiel-Süd")), savedVenues)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `the name and city of another venue are not stored and named below the city`() {
        // Arrange
        showVenueEditor()
        composeRule.onNodeWithText("Kiel").performTextReplacement("Lübeck")

        // Act
        composeRule.onNodeWithText("Speichern").performClick()

        // Assert
        composeRule.onNodeWithText(STORED_VENUE_MESSAGE).assertExists()
        assertEquals(emptyList<KnownVenue>(), savedVenues)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `Speichern stores the changed client`() {
        // Arrange
        showClientEditor()
        composeRule.onNodeWithText("buchhaltung@example.com").performTextReplacement("kasse@example.org")

        // Act
        composeRule.onNodeWithText("Speichern").performClick()

        // Assert
        assertEquals(listOf(EXAMPLE_EVENTS_WITH_EMAIL.copy(email = "kasse@example.org")), savedClients)
    }

    /** [REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016) */
    @Test
    fun `a refused postal code is not stored and named below its field`() {
        // Arrange
        showClientEditor(ClientEdit(EXAMPLE_EVENTS_WITH_EMAIL, postalCode = "2045"))

        // Act
        composeRule.onNodeWithText("Speichern").performClick()

        // Assert
        composeRule.onNodeWithText(POSTAL_CODE_MESSAGE).assertExists()
        assertEquals(emptyList<KnownClient>(), savedClients)
    }

    @Test
    fun `a refused field is not named before Speichern`() {
        // Act
        showClientEditor(ClientEdit(EXAMPLE_EVENTS_WITH_EMAIL, postalCode = "2045"))

        // Assert
        composeRule.onNodeWithText(POSTAL_CODE_MESSAGE).assertDoesNotExist()
    }

    @Test
    fun `back with a change asks before leaving`() {
        // Arrange
        showVenueEditor()
        composeRule.onNodeWithText("Kiel").performTextReplacement("Kiel-Süd")

        // Act
        composeRule.onNodeWithContentDescription("Zurück").performClick()

        // Assert
        composeRule.onNodeWithText("Änderungen verwerfen?").assertExists()
        assertEquals(0, backCount)
    }

    @Test
    fun `back without a change leaves at once`() {
        // Arrange
        showVenueEditor()

        // Act
        composeRule.onNodeWithContentDescription("Zurück").performClick()

        // Assert
        assertEquals(1, backCount)
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `the editor opened from an invoice says that the change reaches this invoice`() {
        // Act
        showClientEditor(isFromInvoice = true)

        // Assert
        composeRule.onNodeWithText("Gilt für diese und jede weitere Rechnung.", substring = true).assertExists()
    }

    @Test
    fun `screenshot of a venue's editor refusing the name and city of another one`() {
        // Arrange
        showVenueEditor(VenueEdit(STADTHALLE_KIEL, city = "Lübeck", isSaveTapped = true))

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/venue-editor-refused.png")
    }

    @Test
    fun `screenshot of a client's editor`() {
        // Arrange
        showClientEditor(isFromInvoice = true)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/client-editor.png")
    }

    private fun showVenueEditor(initial: VenueEdit = VenueEdit(STADTHALLE_KIEL)) = composeRule.setContent {
        var edit by remember { mutableStateOf(initial) }
        AbendkasseTheme {
            VenueEditorScreen(
                edit = edit,
                stored = listOf(STADTHALLE_KIEL, STADTHALLE_LUEBECK),
                onChange = { changed -> edit = changed },
                onSave = { venue -> savedVenues += venue },
                onBack = { backCount += 1 },
            )
        }
    }

    private fun showClientEditor(initial: ClientEdit = ClientEdit(EXAMPLE_EVENTS_WITH_EMAIL), isFromInvoice: Boolean = false) =
        composeRule.setContent {
            var edit by remember { mutableStateOf(initial) }
            AbendkasseTheme {
                ClientEditorScreen(
                    edit = edit,
                    isFromInvoice = isFromInvoice,
                    onChange = { changed -> edit = changed },
                    onSave = { client -> savedClients += client },
                    onBack = { backCount += 1 },
                )
            }
        }
}
