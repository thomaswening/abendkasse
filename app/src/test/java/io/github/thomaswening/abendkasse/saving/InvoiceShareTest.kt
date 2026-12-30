package io.github.thomaswening.abendkasse.saving

import android.app.Activity
import android.content.Intent
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.io.File

private const val INVENTED_NAME = "Rechnung_2026-003_Club-Example.pdf"
private val INVENTED_PDF = File("2026-003.pdf")

/** Tests of what abendkasse hands to Android's share menu ([REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022)). */
@RunWith(RobolectricTestRunner::class)
class InvoiceShareTest {

    private val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
    private val shareStep = PhoneShareStep(activity, uriOf = { file, name -> Uri.parse("content://invented.files/${file.name}?name=$name") })

    /** [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022) */
    @Test
    fun `Android asks each time which app gets the PDF`() {
        // Act
        shareStep.open(INVENTED_PDF, INVENTED_NAME)

        // Assert
        assertEquals(Intent.ACTION_CHOOSER, startedIntent().action)
    }

    /** [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022) */
    @Test
    fun `the PDF is offered to every app that takes one, not only to email apps`() {
        // Act
        shareStep.open(INVENTED_PDF, INVENTED_NAME)

        // Assert
        val offered = offeredIntent()
        assertEquals(Intent.ACTION_SEND, offered.action)
        assertEquals("application/pdf", offered.type)
        assertNull(offered.selector)
    }

    /** [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022) */
    @Test
    fun `the chosen app may read the PDF under the name of the saved file`() {
        // Act
        shareStep.open(INVENTED_PDF, INVENTED_NAME)

        // Assert
        val offered = offeredIntent()
        val shared = Uri.parse("content://invented.files/2026-003.pdf?name=$INVENTED_NAME")
        assertEquals(shared, offered.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java))
        assertEquals(shared, startedIntentClip())
        assertTrue(offered.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    /** [REQ-022](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-022) */
    @Test
    fun `no text goes along`() {
        // Act
        shareStep.open(INVENTED_PDF, INVENTED_NAME)

        // Assert
        val offered = offeredIntent()
        assertFalse(offered.hasExtra(Intent.EXTRA_TEXT))
        assertFalse(offered.hasExtra(Intent.EXTRA_SUBJECT))
    }

    private fun startedIntent(): Intent = shadowOf(activity).peekNextStartedActivity()

    private fun offeredIntent(): Intent = checkNotNull(startedIntent().getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java))

    private fun startedIntentClip(): Uri? = startedIntent().clipData?.getItemAt(0)?.uri
}
