package com.devop.m_feishin.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import coil3.BitmapImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware

/**
 * Loads [imageUrl], extracts a vibrant dominant color via [Palette], and animates toward it.
 * Returns [fallback] until extraction succeeds (or forever, if it can't). The color is
 * darkened slightly so it reads as an ambient backdrop rather than a flat fill.
 */
@Composable
fun rememberDominantColor(imageUrl: String?, fallback: Color): Color {
    val context = LocalContext.current
    var target by remember(imageUrl) { mutableStateOf(fallback) }

    LaunchedEffect(imageUrl) {
        if (imageUrl.isNullOrBlank()) {
            target = fallback
            return@LaunchedEffect
        }
        val request = ImageRequest.Builder(context)
            .data(imageUrl)
            .allowHardware(false) // need a readable software bitmap for Palette
            .size(128)
            .build()
        val result = context.imageLoader.execute(request)
        val bitmap = (result as? SuccessResult)?.image?.let { it as? BitmapImage }?.bitmap
        if (bitmap != null) {
            val palette = Palette.from(bitmap).generate()
            val swatch = palette.darkVibrantSwatch
                ?: palette.vibrantSwatch
                ?: palette.darkMutedSwatch
                ?: palette.mutedSwatch
                ?: palette.dominantSwatch
            swatch?.rgb?.let { target = Color(it).darken(0.85f) }
        }
    }

    val animated by animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 600),
        label = "dominantColor",
    )
    return animated
}

private fun Color.darken(factor: Float): Color =
    Color(red * factor, green * factor, blue * factor, alpha)
