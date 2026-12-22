package io.github.thomaswening.abendkasse.shell

import android.content.res.Configuration
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

/**
 * Tests that the app's window survives what changes around it. The invoice being written lives in the window, so a
 * window that Android rebuilds would lose it.
 */
@RunWith(RobolectricTestRunner::class)
class MainActivityTest {

    @Test
    fun `turning the phone keeps the window and the invoice being written`() {
        assertWindowSurvives { orientation = Configuration.ORIENTATION_LANDSCAPE }
    }

    @Test
    fun `switching to dark mode keeps the window and the invoice being written`() {
        assertWindowSurvives { uiMode = Configuration.UI_MODE_TYPE_NORMAL or Configuration.UI_MODE_NIGHT_YES }
    }

    @Test
    fun `a larger system font keeps the window and the invoice being written`() {
        assertWindowSurvives { fontScale = 1.5f }
    }

    private fun assertWindowSurvives(change: Configuration.() -> Unit) {
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            // Arrange
            val window = controller.setup().get()
            val changed = Configuration(window.resources.configuration).apply(change)

            // Act
            controller.configurationChange(changed)

            // Assert
            assertSame(window, controller.get())
        }
    }
}
