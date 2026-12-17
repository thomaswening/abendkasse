package io.github.thomaswening.abendkasse.shell

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

/**
 * The colours of every screen: Material's default light scheme by day, its dark scheme when the phone
 * is in dark mode. The colours do not follow the wallpaper, so the screenshots of a pull request look
 * as the app does on the phone.
 */
@Composable
internal fun AbendkasseTheme(isDark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isDark) darkColorScheme() else lightColorScheme(),
        content = content,
    )
}
