package io.github.omegadestroyer.pairfree.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import io.github.omegadestroyer.pairfree.ui.theme.Look

/** Central location for the C30 artwork. Asset names are reserved for future artwork. */
internal object C30MediaAssets {
    const val popupPlaceholderLabel = "C30 case"
    enum class Image { LEFT, CASE_OPEN, RIGHT }
    val files = mapOf(Image.LEFT to "c30_left.png", Image.CASE_OPEN to "c30_case_open.png", Image.RIGHT to "c30_right.png")
    const val FRAME_PATTERN = "frame_%03d.webp"

    /** Scalable diagram placeholders for the dashboard's three future image slots. */
    @Composable
    fun ConsolePlaceholder(image: Image, modifier: Modifier = Modifier) {
        val outline = Look.colors.artAccent
        val fill = Look.colors.artFill
        Canvas(modifier) {
            val unit = minOf(size.width, size.height) / 100f
            val origin = Offset((size.width - 100 * unit) / 2, (size.height - 100 * unit) / 2)
            fun point(x: Float, y: Float) = Offset(origin.x + x * unit, origin.y + y * unit)
            fun diagram(build: Path.() -> Unit) {
                val local = Path().apply(build)
                val matrix = androidx.compose.ui.graphics.Matrix().apply {
                    translate(origin.x, origin.y)
                    scale(unit, unit)
                }
                local.transform(matrix)
                drawPath(local, fill)
                drawPath(local, outline, style = Stroke(1.8f * unit, cap = StrokeCap.Round))
            }
            if (image == Image.CASE_OPEN) {
                diagram {
                    moveTo(15f, 52f); cubicTo(9f, 27f, 25f, 14f, 50f, 14f)
                    cubicTo(75f, 14f, 91f, 27f, 85f, 52f)
                    quadraticTo(50f, 63f, 15f, 52f); close()
                }
                diagram {
                    moveTo(13f, 53f); quadraticTo(50f, 42f, 87f, 53f)
                    quadraticTo(88f, 81f, 68f, 87f); quadraticTo(50f, 92f, 32f, 87f)
                    quadraticTo(12f, 81f, 13f, 53f); close()
                }
                drawLine(outline, point(44f, 78f), point(56f, 78f), 2f * unit, StrokeCap.Round)
            } else {
                val left = image == Image.LEFT
                fun x(v: Float) = if (left) v else 100f - v
                diagram {
                    moveTo(x(38f), 43f); cubicTo(x(22f), 42f, x(21f), 24f, x(34f), 18f)
                    cubicTo(x(48f), 12f, x(63f), 19f, x(65f), 32f)
                    quadraticTo(x(66f), 40f, x(55f), 48f); lineTo(x(55f), 78f)
                    quadraticTo(x(55f), 86f, x(47f), 86f)
                    quadraticTo(x(39f), 86f, x(39f), 79f); close()
                }
            }
        }
    }

    @Composable
    fun Placeholder(image: Image, modifier: Modifier = Modifier) {
        val shape = RoundedCornerShape(if (image == Image.CASE_OPEN) 12.dp else 20.dp)
        Box(modifier.background(Look.colors.panel, shape).border(1.dp, Look.colors.hairline, shape))
    }
}
