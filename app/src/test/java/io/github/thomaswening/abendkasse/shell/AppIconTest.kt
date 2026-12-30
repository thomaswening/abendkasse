package io.github.thomaswening.abendkasse.shell

import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.BlendModeColorFilter
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.components.createAppComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** Where CI collects the screenshots for the pull request's demo report. */
private const val SCREENSHOT_FOLDER = "build/outputs/roborazzi"

/** Size of one rendered icon, in pixels: the launcher's 108 dp canvas at four times its density. */
private const val ICON_PIXELS = 432

/** A light wallpaper tint for the themed icon, as Android 13 and later recolour it. */
private const val THEMED_BACKGROUND = 0xFFE6DED0.toInt()
private const val THEMED_FOREGROUND = 0xFF4B3D2C.toInt()

/** The test build's launcher background, TEST_BUILD_BACKGROUND in tools/export_logo.py. */
private const val TEST_BUILD_BACKGROUND = 0xFFC2410C.toInt()

/** Size of each icon in the screenshot, about two and a half launcher icons. */
private val PREVIEW_SIZE = 120.dp

/**
 * Tests of the launcher icon made by tools/export_logo.py from branding/. The screenshot test saves a
 * picture for the pull request's demo report. It compares nothing.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppIconTest {

    @get:Rule
    val composeRule = createAppComposeRule()

    @Test
    fun `the launcher icon is an adaptive icon with a monochrome layer`() {
        // Arrange
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()

        // Act
        val icon = context.getDrawable(R.mipmap.ic_launcher)

        // Assert
        assertTrue(icon is AdaptiveIconDrawable)
        assertNotNull((icon as AdaptiveIconDrawable).monochrome)
    }

    @Test
    fun `the test build has a name of its own below its icon`() {
        // Arrange
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()

        // Act
        val label = context.applicationInfo.loadLabel(context.packageManager)

        // Assert
        assertEquals("abendkasse debug", label.toString())
    }

    @Test
    fun `the test build has an icon colour of its own`() {
        // Arrange
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()

        // Act
        val icon = context.getDrawable(R.mipmap.ic_launcher) as AdaptiveIconDrawable

        // Assert
        assertEquals(TEST_BUILD_BACKGROUND, (icon.background as ColorDrawable).color)
    }

    @Test
    fun `screenshot of the launcher icon and the themed icon`() {
        // Arrange
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val icon = context.getDrawable(R.mipmap.ic_launcher) as AdaptiveIconDrawable
        val monochrome = icon.monochrome!!.mutate().apply {
            colorFilter = BlendModeColorFilter(THEMED_FOREGROUND, BlendMode.SRC_IN)
        }
        // The themed icon as a launcher shows it: the tinted monochrome layer on a wallpaper colour, in the same mask.
        val themedIcon = AdaptiveIconDrawable(ColorDrawable(THEMED_BACKGROUND), monochrome)
        val launcher = render(icon)
        val themed = render(themedIcon)

        // Act
        composeRule.setContent {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Image(launcher.asImageBitmap(), contentDescription = null, modifier = Modifier.size(PREVIEW_SIZE))
                Image(themed.asImageBitmap(), contentDescription = null, modifier = Modifier.size(PREVIEW_SIZE))
            }
        }

        // Assert
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_FOLDER/app-icon.png")
    }

    private fun render(icon: Drawable): Bitmap {
        val bitmap = Bitmap.createBitmap(ICON_PIXELS, ICON_PIXELS, Bitmap.Config.ARGB_8888)
        icon.setBounds(0, 0, ICON_PIXELS, ICON_PIXELS)
        icon.draw(Canvas(bitmap))
        return bitmap
    }
}
