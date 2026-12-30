package io.github.thomaswening.abendkasse.shell

import androidx.compose.material3.SnackbarHostState
import io.github.thomaswening.abendkasse.components.showClosable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Which message is shown after several deletions, and what its "Rückgängig" brings back
 * ([REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052),
 * [REQ-042](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-042)). No message here times out.
 */
class UndoOffersTest {
    private val snackbarHostState = SnackbarHostState()
    private val restored = mutableListOf<String>()

    @Test
    fun `deletions of the same kind share one message and one undo`() = runOffers { offers ->
        // Arrange
        listOf("A", "B", "C").forEach { draft -> offers.deleteDraft(draft) }

        // Act
        val message = shownMessage()
        snackbarHostState.currentSnackbarData?.performAction()

        // Assert
        assertEquals("3 Entwürfe gelöscht", message)
        assertEquals(setOf("A", "B", "C"), restored.toSet())
        assertEquals(null, shownMessage())
    }

    @Test
    fun `a deletion of another kind gets a message of its own, which replaces the first`() = runOffers { offers ->
        // Arrange
        offers.deleteDraft("A")
        offers.deleteVenue("Club")

        // Act
        val message = shownMessage()
        snackbarHostState.currentSnackbarData?.performAction()

        // Assert
        assertEquals("Gelöscht: Club", message)
        assertEquals(listOf("Club"), restored)
        assertEquals(null, shownMessage())
    }

    @Test
    fun `a closed message is not counted with the next deletion`() = runOffers { offers ->
        // Arrange
        offers.deleteDraft("A")
        snackbarHostState.currentSnackbarData?.dismiss()

        // Act
        offers.deleteDraft("B")

        // Assert
        assertEquals("Entwurf gelöscht: B", shownMessage())
    }

    @Test
    fun `an undone deletion is not counted with the next one`() = runOffers { offers ->
        // Arrange
        offers.deleteDraft("A")
        snackbarHostState.currentSnackbarData?.performAction()

        // Act
        offers.deleteDraft("B")

        // Assert
        assertEquals("Entwurf gelöscht: B", shownMessage())
    }

    @Test
    fun `a withdrawn offer is not counted with the next deletion`() = runOffers { offers ->
        // Arrange
        offers.deleteDraft("A")
        offers.withdraw()

        // Act
        offers.deleteDraft("B")

        // Assert
        assertEquals("Entwurf gelöscht: B", shownMessage())
    }

    @Test
    fun `another message replaces the offer at once and ends it`() = runOffers { offers ->
        // Arrange
        offers.deleteDraft("A")

        // Act
        launch { snackbarHostState.showClosable("Gespeichert") }

        // Assert
        assertEquals("Gespeichert", shownMessage())
        offers.deleteDraft("B")
        assertEquals("Entwurf gelöscht: B", shownMessage())
    }

    /** Runs [body] with offers whose coroutines start at once and end with the test. */
    private fun runOffers(body: suspend CoroutineScope.(UndoOffers) -> Unit) = runTest(UnconfinedTestDispatcher()) {
        backgroundScope.body(offersOf(this))
    }

    private fun offersOf(test: TestScope) = UndoOffers(snackbarHostState, test.backgroundScope, undoLabel = "Rückgängig")

    private fun UndoOffers.deleteDraft(name: String) =
        offer({ name }, { deleted -> "Entwurf gelöscht: $deleted" }, "%1\$d Entwürfe gelöscht") { deleted -> restored += deleted }

    private fun UndoOffers.deleteVenue(name: String) =
        offer({ name }, { deleted -> "Gelöscht: $deleted" }, "%1\$d Veranstaltungsorte gelöscht") { deleted -> restored += deleted }

    private fun shownMessage(): String? = snackbarHostState.currentSnackbarData?.visuals?.message
}
