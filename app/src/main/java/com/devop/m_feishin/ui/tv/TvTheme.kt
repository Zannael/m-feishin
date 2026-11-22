package com.devop.m_feishin.ui.tv

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import com.devop.m_feishin.ui.theme.FeishinTheme

internal object TvColors {
    val Background = Color(0xFF111214)
    val Surface = Color(0xFF1A1C1E)
    val SurfaceHigh = Color(0xFF26282C)
    val Primary = Color(0xFF6FB2F0)
    val OnPrimary = Color(0xFF003355)
    val Text = Color(0xFFE2E2E5)
    val TextDim = Color(0xFFA9ADB4)
}

private val TvDarkColors = darkColorScheme(
    primary = TvColors.Primary,
    onPrimary = TvColors.OnPrimary,
    primaryContainer = Color(0xFF004A79),
    onPrimaryContainer = Color(0xFFD1E4FF),
    secondary = Color(0xFFB3CCEA),
    onSecondary = Color(0xFF1C3446),
    secondaryContainer = Color(0xFF334B60),
    onSecondaryContainer = Color(0xFFCFE5FF),
    background = TvColors.Background,
    onBackground = TvColors.Text,
    surface = TvColors.Surface,
    onSurface = TvColors.Text,
    surfaceVariant = Color(0xFF43474E),
    onSurfaceVariant = Color(0xFFC3C7CF),
    inverseSurface = TvColors.Text,
    inverseOnSurface = Color(0xFF2F3033),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    border = Color(0xFF8D9199),
)

/**
 * TV is always dark. The phone Material3 theme is applied underneath so shared pieces
 * (album art placeholders, text fields, the reused settings screen) render consistently.
 */
@Composable
fun TvTheme(content: @Composable () -> Unit) {
    FeishinTheme(darkTheme = true, dynamicColor = false) {
        MaterialTheme(colorScheme = TvDarkColors, content = content)
    }
}
