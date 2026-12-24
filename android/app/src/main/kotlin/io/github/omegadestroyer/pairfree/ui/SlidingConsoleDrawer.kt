package io.github.omegadestroyer.pairfree.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Stable
internal class SlidingDrawerState(private val scope: CoroutineScope) {
    var fraction by mutableFloatStateOf(0f)
        private set
    var targetOpen by mutableStateOf(false)
        private set
    private var animation: Job? = null
    val visible get() = fraction > 0f || targetOpen

    fun startDrag() {
        animation?.cancel()
        targetOpen = fraction >= 0.5f
    }

    fun drag(delta: Float, width: Float) {
        if (width > 0) fraction = (fraction + delta / width).coerceIn(0f, 1f)
    }

    fun settle(open: Boolean) {
        animation?.cancel()
        targetOpen = open
        animation = scope.launch {
            animate(fraction, if (open) 1f else 0f, animationSpec = tween(230, easing = FastOutSlowInEasing)) { value, _ ->
                fraction = value
            }
        }
    }

    fun open() = settle(true)
    fun close() = settle(false)
}

@Composable
internal fun rememberSlidingDrawerState(): SlidingDrawerState {
    val scope = rememberCoroutineScope()
    return remember(scope) { SlidingDrawerState(scope) }
}

@Composable
internal fun SlidingConsoleDrawer(
    state: SlidingDrawerState,
    drawer: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    var width by remember { mutableFloatStateOf(0f) }
    BackHandler(state.visible) { state.close() }
    Box(Modifier.fillMaxSize().onSizeChanged { width = it.width * 0.86f }.pointerInput(state, width) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (state.visible || down.position.x <= 48.dp.toPx()) {
                val velocity = VelocityTracker()
                velocity.addPosition(down.uptimeMillis, down.position)
                var initialDelta = 0f
                val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                    initialDelta = over
                    change.consume()
                }
                if (drag != null) {
                    state.startDrag()
                    state.drag(initialDelta, width)
                    velocity.addPosition(drag.uptimeMillis, drag.position)
                    val completed = horizontalDrag(drag.id) { change ->
                        velocity.addPosition(change.uptimeMillis, change.position)
                        state.drag(change.positionChange().x, width)
                        change.consume()
                    }
                    val speed = velocity.calculateVelocity().x
                    val threshold = 400.dp.toPx()
                    state.settle(if (completed && kotlin.math.abs(speed) > threshold) speed > 0 else state.fraction >= 0.5f)
                }
            }
        }
    }) {
        content()
        if (!state.visible) {
            // Android reserves the outer edge for Back. Request a small central
            // region for the drawer while leaving the rest of the edge available.
            Box(Modifier.align(Alignment.CenterStart).width(24.dp).height(200.dp).systemGestureExclusion())
        }
        if (state.visible) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.38f * state.fraction))
                .semantics { contentDescription = "Close menu" }
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { state.close() })
            Box(Modifier.fillMaxWidth(0.86f).fillMaxSize().graphicsLayer {
                translationX = -(1f - state.fraction) * width
            }.clip(RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp))) {
                drawer()
            }
        }
    }
}
