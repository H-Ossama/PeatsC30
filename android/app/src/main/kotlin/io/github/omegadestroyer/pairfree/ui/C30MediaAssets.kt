package io.github.omegadestroyer.pairfree.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.omegadestroyer.pairfree.ui.theme.Look

/** Central location for the C30 artwork. Asset names are reserved for future artwork. */
internal object C30MediaAssets {
    const val popupPlaceholderLabel = "C30 case"
    enum class Image { LEFT, CASE_OPEN, RIGHT }
    val files = mapOf(Image.LEFT to "c30_left.png", Image.CASE_OPEN to "c30_case_open.png", Image.RIGHT to "c30_right.png")
    const val FRAME_PATTERN = "frame_%03d.webp"
    fun slotLabel(image: Image): String = when (image) {
        Image.LEFT -> "L PNG"
        Image.CASE_OPEN -> "CASE PNG"
        Image.RIGHT -> "R PNG"
    }

    @Composable
    fun Placeholder(image: Image, modifier: Modifier = Modifier) {
        val shape = RoundedCornerShape(if (image == Image.CASE_OPEN) 12.dp else 20.dp)
        Box(modifier.background(Look.colors.panel, shape).border(1.dp, Look.colors.hairline, shape))
    }
}
