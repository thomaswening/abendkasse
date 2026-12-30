package io.github.thomaswening.abendkasse.components

import android.os.Looper
import android.os.MessageQueue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import org.junit.runner.Description
import org.junit.runners.model.Statement

/**
 * The Compose rule of every screen test. A coroutine that comes back from a background thread, such as the
 * database's, continues on the test's thread, as it continues on the main thread in the app.
 *
 * Compose's own default is an unconfined dispatcher, which lets it continue on the background thread. Now and then,
 * the screen was then redrawn there while the test's thread was using it, and the test failed with a
 * CalledFromWrongThreadException.
 */
@OptIn(ExperimentalTestApi::class)
internal fun createAppComposeRule(): ComposeContentTestRule {
    val scheduler = TestCoroutineScheduler()
    return AppComposeRule(scheduler, createComposeRule(effectContext = StandardTestDispatcher(scheduler)))
}

/**
 * [composeRule], which also waits for the coroutines queued in [scheduler]. Compose 1.9 on its own takes the screen
 * for idle while a tap's coroutine is still queued.
 */
private class AppComposeRule(
    private val scheduler: TestCoroutineScheduler,
    private val composeRule: ComposeContentTestRule,
) : ComposeContentTestRule by composeRule {

    override fun apply(base: Statement, description: Description): Statement =
        composeRule.apply(RunningQueuedCoroutines(base), description)

    private inner class RunningQueuedCoroutines(private val test: Statement) : Statement() {
        override fun evaluate() {
            // Compose waits by letting Android's main queue run empty, so the queued coroutines run at that point.
            val runQueued = MessageQueue.IdleHandler {
                scheduler.runCurrent()
                true
            }
            val mainQueue = Looper.getMainLooper().queue
            mainQueue.addIdleHandler(runQueued)
            try {
                test.evaluate()
            } finally {
                mainQueue.removeIdleHandler(runQueued)
            }
        }
    }
}
