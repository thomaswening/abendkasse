package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.database.Drafts
import io.github.thomaswening.abendkasse.database.FormPart
import io.github.thomaswening.abendkasse.database.emptyDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant

/** Tests of when a form leaves a draft behind ([REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051)), on a database in memory. */
@RunWith(RobolectricTestRunner::class)
class OpenDraftTest {

    private val database = emptyDatabase()
    private var clockSeconds = 0L
    private val drafts = Drafts(database, now = { Instant.ofEpochSecond(clockSeconds++) })

    @After
    fun closeDatabase() = database.close()

    /** [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051) */
    @Test
    fun `a form without any entry leaves no draft`() = runTest {
        // Arrange
        val draft = OpenDraft(drafts)

        // Act
        draft.keep(EMPTY_FORM)

        // Assert
        assertNull(draft.storedId())
        assertEquals(emptyList<String>(), eventNames())
    }

    /** [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051) */
    @Test
    fun `the first tap of Rechnung erstellen on an empty form leaves no draft`() = runTest {
        // Arrange
        val draft = OpenDraft(drafts)

        // Act
        draft.keep(EMPTY_FORM.afterGenerateTapped())

        // Assert
        assertEquals(emptyList<String>(), eventNames())
    }

    /** [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051) */
    @Test
    fun `several entries in one form make one draft with the last of them`() = runTest {
        // Arrange
        val draft = OpenDraft(drafts)
        draft.keep(EMPTY_FORM.afterEventNameTyped("Winter"))

        // Act
        draft.keep(EMPTY_FORM.afterEventNameTyped("Winter Night"))

        // Assert
        assertEquals(listOf("Winter Night"), eventNames())
    }

    /** [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051) */
    @Test
    fun `an entry deleted again leaves no draft`() = runTest {
        // Arrange
        val draft = OpenDraft(drafts)
        draft.keep(EMPTY_FORM.afterEventNameTyped("Winter"))

        // Act
        draft.keep(EMPTY_FORM.afterEventNameTyped(""))

        // Assert
        assertEquals(emptyList<String>(), eventNames())
    }

    /** [REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051) */
    @Test
    fun `a picked gig date alone is an entry`() = runTest {
        // Arrange
        val draft = OpenDraft(drafts)

        // Act
        draft.keep(EMPTY_FORM.afterGigDatePicked(TODAY))

        // Assert
        assertEquals(1, eventNames().size)
    }

    /** [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052) */
    @Test
    fun `opening and leaving a draft without a change keeps its place in the list`() = runTest {
        // Arrange
        val older = EMPTY_FORM.afterEventNameTyped("Winter Night")
        val olderId = drafts.keep(null, older.toDraftContent())
        drafts.keep(null, EMPTY_FORM.afterEventNameTyped("Summer Night").toDraftContent())

        // Act
        OpenDraft(drafts, olderId, opened = older).keep(older)

        // Assert
        assertEquals(listOf("Summer Night", "Winter Night"), eventNames())
    }

    /** [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052) */
    @Test
    fun `moving to part 2 keeps the draft's place in the list and its part`() = runTest {
        // Arrange
        val older = EMPTY_FORM.afterEventNameTyped("Winter Night")
        val olderId = drafts.keep(null, older.toDraftContent())
        drafts.keep(null, EMPTY_FORM.afterEventNameTyped("Summer Night").toDraftContent())

        // Act
        OpenDraft(drafts, olderId, opened = older).keep(older.at(FormPart.INVOICE))

        // Assert
        assertEquals(listOf("Summer Night", "Winter Night"), eventNames())
        assertEquals(FormPart.INVOICE, drafts.content(olderId)?.part)
    }

    /** The event names of the stored drafts, in the order of the list. */
    private suspend fun eventNames(): List<String> = drafts.listed.first().map { draft -> draft.eventName }
}
