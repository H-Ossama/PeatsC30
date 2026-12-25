package io.github.omegadestroyer.pairfree.ui

import android.animation.ValueAnimator
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import io.github.omegadestroyer.pairfree.R
import io.github.omegadestroyer.pairfree.bluetooth.Paired
import io.github.omegadestroyer.pairfree.bluetooth.SoundLink
import io.github.omegadestroyer.pairfree.hearing.TonePlayer
import io.github.omegadestroyer.pairfree.hub
import io.github.omegadestroyer.pairfree.ui.theme.Look
import kotlinx.coroutines.delay

private enum class BudSide(val channel: Int) {
    LEFT(TonePlayer.LEFT), RIGHT(TonePlayer.RIGHT)
}

private enum class FindSound { TONE, SONG, CHOOSE }

@Composable
internal fun FindAirPodsScreen(device: Paired?, live: Boolean) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val player = remember(context) { TonePlayer(context.applicationContext) }
    val songPlayer = remember(context) { FindSongPlayer(context.applicationContext) }
    val preferences = remember(context) { context.getSharedPreferences("find_sound", android.content.Context.MODE_PRIVATE) }
    var songUri by remember { mutableStateOf(preferences.getString("uri", null)?.let(Uri::parse)) }
    var songName by remember { mutableStateOf(preferences.getString("name", null)) }
    var useSong by remember { mutableStateOf(preferences.getBoolean("use_song", false) && songUri != null) }
    var choosing by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf<BudSide?>(null) }
    var available by remember(device, live) { mutableStateOf(false) }
    var mono by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    fun stop() {
        player.stop()
        songPlayer.stop()
        playing = null
    }
    val openSong = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && uri.scheme == "content") {
            val saved = runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                true
            }.getOrDefault(false)
            if (saved) {
                val old = songUri
                val name = runCatching {
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                        if (it.moveToFirst()) it.getString(0) else null
                    }
                }.getOrNull() ?: uri.lastPathSegment ?: "Song"
                songUri = uri
                songName = name
                useSong = true
                failed = false
                preferences.edit().putString("uri", uri.toString()).putString("name", name)
                    .putBoolean("use_song", true).apply()
                if (old != null && old != uri) {
                    runCatching { context.contentResolver.releasePersistableUriPermission(old, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                }
            } else failed = true
        }
    }
    fun toggle(side: BudSide) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val wasPlaying = playing == side
        stop()
        failed = false
        if (!wasPlaying && available && !mono) {
            val uri = songUri
            if (useSong && uri != null) {
                playing = side
                songPlayer.play(uri, side == BudSide.LEFT) {
                    playing = null
                    failed = true
                }
                return
            }
            // Stop the previous track first. The stereo buffer contains silence in
            // the opposite channel, so only one side is requested at a time.
            val started = runCatching {
                player.playOnSide(FIND_TONE_HZ, FIND_TONE_DB, 1, side.channel, loop = true)
            }.isSuccess
            if (started) playing = side else {
                player.stop()
                failed = true
            }
        }
    }

    LaunchedEffect(device, live) {
        if (device == null || !live || device.wired) {
            available = false
            stop()
            return@LaunchedEffect
        }
        while (true) {
            val links = context.hub.audio
            val route = links.sound(device.address)
            available = route == SoundLink.ACTIVE ||
                (route == SoundLink.UNKNOWN && links.connected(device.address) == true && player.bluetoothOutput)
            // Android's mono setting would mix both channels together.
            mono = runCatching {
                Settings.System.getInt(context.contentResolver, "master_mono", 0) != 0
            }.getOrDefault(false)
            if (!available || mono) stop()
            delay(1000)
        }
    }
    LifecycleStartEffect(player) {
        onStopOrDispose { stop() }
    }
    DisposableEffect(player) {
        onDispose { player.stop(); songPlayer.stop() }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.find_airpods_instruction), style = Look.type.body, color = Look.colors.secondaryText)
        val shape = RoundedCornerShape(20.dp)
        Box(
            Modifier.fillMaxWidth().clip(shape)
                .background(Look.colors.panel)
                .border(1.dp, Look.colors.hairline, shape),
        ) {
            // Keep physical left and right in their actual positions in RTL layouts.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(Modifier.fillMaxWidth()) {
                    for (side in BudSide.entries) {
                        BudTarget(
                            side, playing == side, available && !mono,
                            Modifier.weight(1f), onClick = { toggle(side) },
                        )
                    }
                }
            }
        }
        val toneLabel = stringResource(R.string.find_sound_tone)
        val chooseLabel = stringResource(R.string.find_sound_choose)
        ValueRow(
            stringResource(R.string.find_sound_title),
            if (useSong) songName ?: toneLabel else toneLabel,
            onClick = { stop(); choosing = true },
        )
        if (choosing) {
            PickerDialog(
                title = stringResource(R.string.find_sound_title),
                options = if (songUri != null) FindSound.entries.toList() else listOf(FindSound.TONE, FindSound.CHOOSE),
                selected = if (useSong) FindSound.SONG else FindSound.TONE,
                label = { option ->
                    when (option) {
                        FindSound.TONE -> toneLabel
                        FindSound.SONG -> songName ?: stringResource(R.string.find_sound_song)
                        FindSound.CHOOSE -> chooseLabel
                    }
                },
                onPick = { option ->
                    when (option) {
                        FindSound.CHOOSE -> openSong.launch(arrayOf("audio/*"))
                        FindSound.TONE, FindSound.SONG -> {
                            useSong = option == FindSound.SONG
                            preferences.edit().putBoolean("use_song", useSong).apply()
                            failed = false
                        }
                    }
                },
                onDismiss = { choosing = false },
            )
        }
        when {
            mono -> Text(stringResource(R.string.find_airpods_mono), style = Look.type.body, color = Look.colors.destructive)
            !available -> Text(stringResource(R.string.find_airpods_unavailable), style = Look.type.body, color = Look.colors.secondaryText)
            failed -> Text(stringResource(R.string.find_airpods_error), style = Look.type.body, color = Look.colors.destructive)
        }
        Text(stringResource(R.string.find_airpods_note), style = Look.type.small, color = Look.colors.secondaryText)
    }
}

@Composable
private fun BudTarget(side: BudSide, active: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val accent = Look.colors.accent
    val status = stringResource(if (active) R.string.find_airpods_playing else R.string.find_airpods_ready)
    val label = stringResource(if (side == BudSide.LEFT) R.string.find_airpods_left else R.string.find_airpods_right)
    Column(
        modifier
            .background(if (active) Look.colors.highlight else Color.Transparent)
            .semantics { stateDescription = status }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(198.dp), contentAlignment = Alignment.TopCenter) {
            if (active) {
                SoundRings(accent, Modifier.fillMaxWidth().height(44.dp).align(Alignment.BottomCenter))
            }
            C30MediaAssets.Artwork(
                if (side == BudSide.LEFT) C30MediaAssets.Image.LEFT else C30MediaAssets.Image.RIGHT,
                Modifier.fillMaxWidth().height(158.dp),
            )
        }
        Text(label, style = Look.type.title, color = Look.colors.text)
        Spacer(Modifier.height(4.dp))
        Text(status, style = Look.type.small, color = if (active) accent else Look.colors.secondaryText)
    }
}

@Composable
private fun SoundRings(color: Color, modifier: Modifier) {
    // Respect the system animation setting while keeping the playing state visible.
    val animate = remember { ValueAnimator.areAnimatorsEnabled() }
    if (animate) {
        val transition = rememberInfiniteTransition(label = "sound waves")
        val phase by transition.animateFloat(
            0f, 1f, infiniteRepeatable(tween(1450, easing = LinearEasing), RepeatMode.Restart),
            label = "wave expansion",
        )
        Canvas(modifier) { drawRings(color, phase) }
    } else {
        Canvas(modifier) { drawRings(color, 0.35f) }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRings(color: Color, phase: Float) {
    val center = Offset(size.width / 2, size.height * .35f)
    for (i in 0..3) {
        val progress = (phase + i / 4f) % 1f
        val width = size.width * (.16f + .80f * progress)
        val height = size.height * (.12f + .85f * progress)
        drawOval(
            color.copy(alpha = (1f - progress) * .9f),
            Offset(center.x - width / 2, center.y - height / 2),
            Size(width, height),
            style = Stroke((1f + 2.5f * (1f - progress)) * density),
        )
    }
}
