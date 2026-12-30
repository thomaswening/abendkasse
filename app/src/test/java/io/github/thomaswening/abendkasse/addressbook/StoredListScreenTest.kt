package io.github.thomaswening.abendkasse.addressbook

import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.thomaswening.abendkasse.components.createAppComposeRule
import io.github.thomaswening.abendkasse.database.KnownVenue
import io.github.thomaswening.abendkasse.form.CLUB_EXAMPLE
import io.github.thomaswening.abendkasse.form.EXAMPLE_EVENTS
import io.github.thomaswening.abendkasse.form.NORD_BOOKING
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

private val VENUES = listOf(CLUB_EXAMPLE, STADTHALLE_KIEL, STADTHALLE_LUEBECK)

/** Tests of the lists of stored venues and clients ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011), [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042)). The screenshots compare nothing. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel7)
class StoredListScreenTest {

    @get:Rule
    val composeRule = createAppComposeRule()

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `a tap on a venue opens that venue`() {
        // Arrange
        val opened = mutableListOf<KnownVenue>()
        showVenues(VENUES, onOpen = { venue -> opened += venue })

        // Act
        composeRule.onNodeWithText("Lübeck").performClick()

        // Assert
        assertEquals(listOf(STADTHALLE_LUEBECK), opened)
    }

    /** [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042) */
    @Test
    fun `the bin of a row deletes that venue and opens none`() {
        // Arrange
        val opened = mutableListOf<KnownVenue>()
        val deleted = mutableListOf<KnownVenue>()
        showVenues(VENUES, onOpen = { venue -> opened += venue }, onDelete = { venue -> deleted += venue })

        // Act
        composeRule.onNodeWithContentDescription("Löschen: Stadthalle, Kiel").performClick()

        // Assert
        assertEquals(listOf(STADTHALLE_KIEL), deleted)
        assertEquals(emptyList<KnownVenue>(), opened)
    }

    @Test
    fun `an empty list says where its entries come from`() {
        // Act
        showVenues(emptyList())

        // Assert
        composeRule.onNodeWithText("Noch keine Veranstaltungsorte. abendkasse merkt sich jeden mit seiner ersten Rechnung.").assertExists()
    }

    /** [REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011) */
    @Test
    fun `a client is listed with its address`() {
        // Act
        showClients()

        // Assert
        composeRule.onNodeWithText("Nord Booking UG").assertExists()
        composeRule.onNodeWithText("Hafenstraße 3, 20457 Hamburg").assertExists()
    }

    @Test
    fun `screenshot of the stored venues`() {
        // Arrange
        showVenues(VENUES)

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/stored-venues.png")
    }

    @Test
    fun `screenshot of the stored clients`() {
        // Arrange
        showClients()

        // Act and assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/stored-clients.png")
    }

    private fun showVenues(venues: List<KnownVenue>, onOpen: (KnownVenue) -> Unit = {}, onDelete: (KnownVenue) -> Unit = {}) =
        composeRule.setContent { AbendkasseTheme { VenuesScreen(venues, onOpen, onDelete, onBack = {}) } }

    private fun showClients() = composeRule.setContent {
        AbendkasseTheme { ClientsScreen(listOf(EXAMPLE_EVENTS, NORD_BOOKING), onOpen = {}, onDelete = {}, onBack = {}) }
    }
}
