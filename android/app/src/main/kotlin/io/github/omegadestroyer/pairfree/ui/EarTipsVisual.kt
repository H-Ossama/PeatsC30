package io.github.omegadestroyer.pairfree.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.omegadestroyer.pairfree.R
import io.github.omegadestroyer.pairfree.ui.theme.Look

internal data class TipStatus(val text: String, val tone: Color, val active: Boolean = false)

/** Paired artwork stays in physical left/right order, including in right-to-left layouts. */
@Composable
internal fun EarTipsVisual(drawing: Int, left: TipStatus, right: TipStatus) {
    val c = Look.colors
    Physical {
        Column(Modifier.fillMaxWidth().background(c.panel, Look.shape.panel).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TipVisual(drawing, false, R.string.left, left, Modifier.weight(1f))
                TipVisual(drawing, true, R.string.right, right, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TipVisual(drawing: Int, right: Boolean, side: Int, status: TipStatus, modifier: Modifier) {
    val c = Look.colors
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.fillMaxWidth().height(128.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(116.dp)) {
                val radius = size.minDimension / 2f
                drawCircle(status.tone.copy(alpha = if (status.active) 0.15f else 0.07f), radius)
                drawCircle(status.tone.copy(alpha = if (status.active) 0.8f else 0.32f),
                    radius - 1.dp.toPx(), style = Stroke(1.dp.toPx()))
                drawCircle(status.tone.copy(alpha = 0.16f), radius * 0.76f, style = Stroke(1.dp.toPx()))
            }
            if (LocalC30Details.current) {
                C30MediaAssets.Artwork(
                    if (right) C30MediaAssets.Image.RIGHT else C30MediaAssets.Image.LEFT,
                    Modifier.size(88.dp),
                )
            } else {
                Image(deviceArtPainter(drawing), contentDescription = null,
                    modifier = Modifier.size(88.dp).graphicsLayer(scaleX = if (right) -1f else 1f))
            }
        }
        Text(stringResource(side), style = Look.type.heading, textAlign = TextAlign.Center)
        Text(status.text, style = Look.type.small, color = status.tone, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun EarTipsPreparation(usesPhoneTone: Boolean) {
    val c = Look.colors
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.tip_prep_title), style = Look.type.heading)
        Text(stringResource(if (usesPhoneTone) R.string.tip_prep_tone else R.string.tip_prep_device),
            style = Look.type.small, color = c.secondaryText)
        val steps = buildList {
            add(R.string.tip_prep_wear)
            add(R.string.tip_prep_quiet)
            if (usesPhoneTone) add(R.string.tip_prep_volume)
        }
        steps.forEachIndexed { index, text ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(28.dp).background(c.highlight, androidx.compose.foundation.shape.CircleShape),
                    contentAlignment = Alignment.Center) {
                    Text("${index + 1}", style = Look.type.number, color = c.accent)
                }
                Text(stringResource(text), Modifier.weight(1f), style = Look.type.body)
            }
        }
    }
}
