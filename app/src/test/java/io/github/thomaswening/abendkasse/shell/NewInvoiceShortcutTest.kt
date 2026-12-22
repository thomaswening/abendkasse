package io.github.thomaswening.abendkasse.shell

import android.app.Application
import android.content.Intent
import android.content.pm.ShortcutManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Tests of the shortcut on a long press of the app icon ([REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046)). */
@RunWith(RobolectricTestRunner::class)
class NewInvoiceShortcutTest {

    private val application: Application = RuntimeEnvironment.getApplication()

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `a long press of the app icon offers Neue Rechnung`() {
        // Act
        publishNewInvoiceShortcut(application)

        // Assert
        val shortcut = application.getSystemService(ShortcutManager::class.java).dynamicShortcuts.single()
        assertEquals("Neue Rechnung", shortcut.shortLabel)
        assertTrue(shortcut.intent!!.asksForNewInvoice())
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `the app icon itself does not ask for a new invoice`() {
        // Arrange
        val icon = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

        // Act
        val asks = icon.asksForNewInvoice()

        // Assert
        assertFalse(asks)
    }

    /** [REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046) */
    @Test
    fun `bringing the app back from the recent apps does not ask for a new invoice again`() {
        // Arrange
        val recent = newInvoiceIntent(application).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)

        // Act
        val asks = recent.asksForNewInvoice()

        // Assert
        assertFalse(asks)
    }
}
