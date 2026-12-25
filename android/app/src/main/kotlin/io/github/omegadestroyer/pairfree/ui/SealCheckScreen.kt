package io.github.omegadestroyer.pairfree.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.omegadestroyer.pairfree.R
import io.github.omegadestroyer.pairfree.hearing.TonePlayer
import io.github.omegadestroyer.pairfree.protocol.hearing.SealCheck
import io.github.omegadestroyer.pairfree.ui.theme.Look

/**
 * The ear tip seal check with tones from the phone ([SealCheck], after JBL's): a low tone in both earbuds together, normal and then softer, and the user
 * says whether they hear it. Works with any earbuds; the phone's media volume goes to the top for the check and back after, as the hearing test does.
 */
@Composable
internal fun SealCheckScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val player = remember { TonePlayer(context) }
    var answers by remember { mutableStateOf(emptyList<Boolean>()) }
    var started by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val step = answers.size
    val close = {
        player.end()
        onClose()
    }
    BackHandler(onBack = close)
    DisposableEffect(Unit) { onDispose { player.end() } }
    LaunchedEffect(started, step) {
        if (!started) return@LaunchedEffect
        if (step >= 2) {
            player.end()
            return@LaunchedEffect
        }
        val level = if (step == 0) SealCheck.NORMAL_DB else SealCheck.SOFTER_DB
        player.playOnSide(SealCheck.HZ, level, SealCheck.SECONDS, TonePlayer.BOTH, loop = true)
    }
    val c = Look.colors
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (!LocalC30Details.current) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.ear_tips), Modifier.weight(1f), style = Look.type.title)
                AppButton(stringResource(R.string.capture_close), close)
            }
        }
        val drawing = remember { deviceArt(null, "").bud }
        EarTipsVisual(
            drawing,
            combinedTipStatus(started, step),
            combinedTipStatus(started, step),
        )
        when {
            !started -> {
                EarTipsPreparation(usesPhoneTone = true)
                if (busy) Text(stringResource(R.string.hearing_test_music), color = c.destructive)
                AppButton(stringResource(R.string.seal_check_open), {
                    if (player.musicActive) {
                        busy = true
                    } else {
                        busy = false
                        player.begin()
                        started = true
                    }
                }, Modifier.fillMaxWidth(), primary = true)
            }
            step < 2 -> {
                Panel {
                    Text(stringResource(if (step == 0) R.string.tip_both_normal else R.string.tip_both_soft),
                        style = Look.type.heading)
                    LevelBar(step * 50)
                    Text(stringResource(R.string.tip_both_question), style = Look.type.small, color = c.secondaryText)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (heard in listOf(true, false)) {
                        AppButton(stringResource(if (heard) R.string.samsung_hearing_yes else R.string.samsung_hearing_no), {
                            player.stop()
                            answers = answers + heard
                            if (answers.size == 2) player.end()
                        }, Modifier.weight(1f), primary = heard)
                    }
                }
            }
            else -> {
                Panel {
                    val verdict = when {
                        answers.all { it } -> R.string.seal_check_good
                        answers.firstOrNull() == true -> R.string.seal_check_fair
                        else -> R.string.seal_check_poor
                    }
                    Text(stringResource(verdict), style = Look.type.heading,
                        color = if (answers.all { it }) c.accent else c.secondaryText)
                    Text(stringResource(R.string.seal_check_advice), style = Look.type.small, color = c.secondaryText)
                }
                AppButton(stringResource(R.string.fit_again), {
                    player.end()
                    answers = emptyList()
                    started = false
                }, Modifier.fillMaxWidth(), primary = true)
                AppButton(stringResource(R.string.capture_close), close, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun combinedTipStatus(started: Boolean, step: Int): TipStatus {
    val c = Look.colors
    return when {
        started && step < 2 -> TipStatus(stringResource(R.string.fit_measuring), c.accent, true)
        started -> TipStatus(stringResource(R.string.tip_both_complete), c.accent)
        else -> TipStatus(stringResource(R.string.fit_not_tested), c.secondaryText)
    }
}
