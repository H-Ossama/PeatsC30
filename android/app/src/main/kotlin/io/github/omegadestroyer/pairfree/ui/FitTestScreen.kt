package io.github.omegadestroyer.pairfree.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.omegadestroyer.pairfree.R
import io.github.omegadestroyer.pairfree.bluetooth.EarbudsConnection
import io.github.omegadestroyer.pairfree.bluetooth.Paired
import io.github.omegadestroyer.pairfree.protocol.Command
import io.github.omegadestroyer.pairfree.protocol.EarbudState
import io.github.omegadestroyer.pairfree.protocol.FitResult
import io.github.omegadestroyer.pairfree.hearing.TonePlayer
import io.github.omegadestroyer.pairfree.protocol.Models
import io.github.omegadestroyer.pairfree.protocol.qcy.QcyFitSound
import io.github.omegadestroyer.pairfree.ui.theme.Look
import kotlinx.coroutines.delay

/**
 * The ear tip fit test (docs/DESIGN.md, Device): how to wear the earbuds, Start, then a
 * result per earbud with what to do about a poor seal. The earbuds run the test themselves
 * and report about 9 s after it starts.
 */
@Composable
internal fun FitTestScreen(
    device: Paired,
    state: EarbudState,
    actions: EarbudsActions,
    onClose: () -> Unit,
    /** Previews start after a run, to show a result. */
    initialRun: Int = 0,
) {
    BackHandler(onBack = onClose)
    // A run counts from Start; its result is the first one to arrive after it.
    var run by rememberSaveable { mutableIntStateOf(initialRun) }
    var timedOut by rememberSaveable { mutableStateOf(false) }
    // Noise control goes off before the test on most models (EarbudsConnection.startFitTest).
    val model = Models.find(state.firmware?.code, device.name)
    val ancOn = (state.number(Command.ANC_MODE) ?: 0) != 0 && model?.fitKeepsAnc != true
    var switchingAnc by rememberSaveable { mutableStateOf(false) }
    val result = state.fit.takeIf { run > 0 }
    val testing = run > 0 && result == null && !timedOut
    val progress = remember { Animatable(0f) }
    LaunchedEffect(run) {
        if (run == 0) return@LaunchedEffect
        progress.snapTo(0f)
        val total = TEST_MS + if (switchingAnc) EarbudsConnection.ANC_OFF_TYPICAL_MS else 0L
        progress.animateTo(1f, tween(total.toInt(), easing = LinearEasing))
    }
    LaunchedEffect(run) {
        if (run == 0) return@LaunchedEffect
        delay(NO_RESULT_MS)
        timedOut = true
    }
    val art = remember(state.firmware?.code, device.name) { deviceArt(state.firmware?.code, device.name) }
    val c = Look.colors
    // QCY's earbuds measure against a sound the phone plays while the test runs (QcyFitSound); it stops with the test or when the screen closes.
    val context = LocalContext.current
    val player = remember { TonePlayer(context) }
    val playing = testing && state.fitSound
    DisposableEffect(playing) {
        if (playing) {
            val rate = FIT_SOUND_RATE
            player.playLoop(QcyFitSound.make(rate, FIT_SOUND_SECONDS), rate)
        } else {
            player.stop()
        }
        onDispose { player.stop() }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (!LocalC30Details.current) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.ear_tips), Modifier.weight(1f), style = Look.type.title)
                AppButton(stringResource(R.string.capture_close), onClose)
            }
        }
        EarTipsVisual(
            art.bud,
            fitTipStatus(result?.left, testing),
            fitTipStatus(result?.right, testing),
        )
        if (testing) {
            LevelBar((progress.value * 100).toInt())
            Text(stringResource(R.string.fit_testing), style = Look.type.small, color = c.secondaryText)
        } else {
            EarTipsPreparation(usesPhoneTone = false)
        }
        if (ancOn || (testing && switchingAnc)) {
            Text(stringResource(R.string.fit_anc_note), style = Look.type.small, color = c.secondaryText)
        }
        if (result != null) {
            val good = result.left == FitResult.Fit.GOOD && result.right == FitResult.Fit.GOOD
            Panel {
                Text(stringResource(if (good) R.string.fit_advice_good else R.string.fit_advice_poor),
                    color = if (good) c.text else c.secondaryText)
            }
        } else if (timedOut && run > 0) {
            Text(stringResource(R.string.fit_no_result), color = c.destructive)
        }
        AppButton(
            stringResource(if (run == 0) R.string.fit_test_open else R.string.fit_again),
            {
                timedOut = false
                switchingAnc = ancOn
                run++
                actions.startFitTest()
            },
            Modifier.fillMaxWidth(), primary = true, enabled = !testing,
        )
    }
}

@Composable
private fun fitTipStatus(fit: FitResult.Fit?, testing: Boolean): TipStatus {
    val c = Look.colors
    return when {
        testing -> TipStatus(stringResource(R.string.fit_measuring), c.accent, true)
        fit == FitResult.Fit.GOOD -> TipStatus(stringResource(R.string.fit_good), c.accent, true)
        fit == FitResult.Fit.NOT_FIT -> TipStatus(stringResource(R.string.fit_not_fit), c.destructive)
        fit == FitResult.Fit.UNKNOWN -> TipStatus(stringResource(R.string.fit_unknown), c.secondaryText)
        else -> TipStatus(stringResource(R.string.fit_not_tested), c.secondaryText)
    }
}

/** The sound QCY's earbuds measure against: 5 seconds, which loop ([QcyFitSound]). */
private const val FIT_SOUND_RATE = 16_000
private const val FIT_SOUND_SECONDS = 5

/** The H3 reported about 9 s after Start. */
private const val TEST_MS = 9_000L

/** Give up waiting for a result after this long. */
private const val NO_RESULT_MS = 20_000L
