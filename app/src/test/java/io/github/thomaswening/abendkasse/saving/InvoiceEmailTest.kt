package io.github.thomaswening.abendkasse.saving

import android.app.Activity
import android.content.Intent
import android.net.Uri
import io.github.thomaswening.abendkasse.profile.EmailText
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.File

private val SHARED_PDF: Uri = Uri.parse("content://invented.files/invoices/2026-003.pdf")

private val INVENTED_EMAIL = InvoiceEmail(
    recipient = "buchhaltung@example.com",
    text = EmailText(subject = "Rechnung 2026-003", body = "Guten Tag"),
    pdf = File("2026-003.pdf"),
    attachmentName = "Rechnung_2026-003_Club-Example.pdf",
)

/** Tests of what abendkasse hands to the email app. Nothing is sent ([REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022)). */
@RunWith(RobolectricTestRunner::class)
class InvoiceEmailTest {

    private val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
    private val emailStep = PhoneEmailStep(activity, uriOf = { _, _ -> SHARED_PDF })

    /** [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022), [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `the email holds the recipient, the subject and the body`() {
        // Act
        emailStep.open(INVENTED_EMAIL)

        // Assert
        val intent = startedIntent()
        assertArrayEquals(arrayOf("buchhaltung@example.com"), intent.getStringArrayExtra(Intent.EXTRA_EMAIL))
        assertEquals("Rechnung 2026-003", intent.getStringExtra(Intent.EXTRA_SUBJECT))
        assertEquals("Guten Tag", intent.getStringExtra(Intent.EXTRA_TEXT))
    }

    /** [REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023) */
    @Test
    fun `without an address the recipient is left to the performer`() {
        // Act
        emailStep.open(INVENTED_EMAIL.copy(recipient = ""))

        // Assert
        assertFalse(startedIntent().hasExtra(Intent.EXTRA_EMAIL))
    }

    /** [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022) */
    @Test
    fun `the email app may read the attached PDF`() {
        // Act
        emailStep.open(INVENTED_EMAIL)

        // Assert
        val intent = startedIntent()
        assertEquals(SHARED_PDF, intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java))
        assertEquals(SHARED_PDF, intent.clipData?.getItemAt(0)?.uri)
        assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    /** [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022) */
    @Test
    fun `only email apps are offered`() {
        // Act
        emailStep.open(INVENTED_EMAIL)

        // Assert
        val intent = startedIntent()
        val offered = intent.selector
        assertEquals(Intent.ACTION_SENDTO, offered?.action)
        assertEquals("mailto", offered?.data?.scheme)
        assertNull("With a type, Android finds no email app", intent.type)
    }

    /** [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022) */
    @Test
    fun `a phone without an email app is noticed`() {
        // Arrange
        shadowOf(RuntimeEnvironment.getApplication()).checkActivities(true)

        // Act
        val isOpen = emailStep.open(INVENTED_EMAIL)

        // Assert
        assertFalse(isOpen)
    }

    /** [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022) */
    @Test
    fun `abendkasse's own copy is shared under the name of the saved file`() {
        // Arrange
        // FileProvider compares paths by '/' and refuses every file on Windows; CI runs on Linux.
        assumeFalse(System.getProperty("os.name").orEmpty().startsWith("Windows"))
        val copy = OwnCopies(activity.filesDir.resolve(OWN_COPIES_FOLDER)).fileOf("2026-003")

        // Act
        val uri = sharedUri(activity, copy, "Rechnung_2026-003_Club-Example.pdf")

        // Assert
        assertEquals("content", uri.scheme)
        assertEquals("Rechnung_2026-003_Club-Example.pdf", uri.getQueryParameter("displayName"))
    }

    private fun startedIntent(): Intent = shadowOf(activity).nextStartedActivity
}
