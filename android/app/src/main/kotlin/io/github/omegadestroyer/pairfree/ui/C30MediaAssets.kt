package io.github.omegadestroyer.pairfree.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image as ComposeImage
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import io.github.omegadestroyer.pairfree.R

/** Shared C30 artwork for the dashboard, settings and popup. */
internal object C30MediaAssets {
    enum class Image { LEFT, CASE_OPEN, RIGHT }
    const val FRAME_PATTERN = "frame_%03d.webp"

    @DrawableRes
    fun drawable(image: Image): Int = when (image) {
        Image.LEFT -> R.drawable.c30_left
        Image.CASE_OPEN -> R.drawable.c30_case_open
        Image.RIGHT -> R.drawable.c30_right
    }

    @Composable
    fun Artwork(image: Image, modifier: Modifier = Modifier) {
        ComposeImage(
            painter = painterResource(drawable(image)),
            contentDescription = null,
            modifier = modifier,
            contentScale = ContentScale.Fit,
        )
    }
}
