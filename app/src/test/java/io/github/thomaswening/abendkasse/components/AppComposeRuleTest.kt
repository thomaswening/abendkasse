package io.github.thomaswening.abendkasse.components

import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** How long the background work may take on a busy build machine. */
private const val TIMEOUT_MILLIS = 5_000L

/** Longer than the test's thread needs to go on, so that the coroutine really waits for the background thread. */
private const val BACKGROUND_WORK_MILLIS = 100L

/** Tests of the rule that every screen test uses, [createAppComposeRule]. */
@RunWith(RobolectricTestRunner::class)
class AppComposeRuleTest {

    @get:Rule
    val composeRule = createAppComposeRule()

    @Test
    fun `a coroutine continues on the test's thread after background work`() {
        // Arrange
        var continuedOn: Thread? = null

        // Act
        composeRule.setContent {
            LaunchedEffect(Unit) {
                withContext(Dispatchers.IO) { Thread.sleep(BACKGROUND_WORK_MILLIS) }
                continuedOn = Thread.currentThread()
            }
        }

        // Assert
        composeRule.waitUntil(TIMEOUT_MILLIS) { continuedOn != null }
        assertEquals(Thread.currentThread(), continuedOn)
    }
}
