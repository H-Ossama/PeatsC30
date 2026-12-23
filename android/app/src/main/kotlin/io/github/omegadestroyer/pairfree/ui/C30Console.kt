package io.github.omegadestroyer.pairfree.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import io.github.omegadestroyer.pairfree.R
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.omegadestroyer.pairfree.AppViewModel
import io.github.omegadestroyer.pairfree.hub
import io.github.omegadestroyer.pairfree.bluetooth.LinkStatus
import io.github.omegadestroyer.pairfree.bluetooth.Paired
import io.github.omegadestroyer.pairfree.brands.modelOf
import io.github.omegadestroyer.pairfree.protocol.Command
import io.github.omegadestroyer.pairfree.protocol.EarbudState
import io.github.omegadestroyer.pairfree.protocol.blockedByLdac
import io.github.omegadestroyer.pairfree.status.BudsAncMode
import io.github.omegadestroyer.pairfree.status.C30MediaListener
import io.github.omegadestroyer.pairfree.ui.theme.Look
import kotlin.math.roundToInt

private val Paper: Color @Composable get() = Look.colors.background
private val Surface: Color @Composable get() = Look.colors.panel
private val Ink: Color @Composable get() = Look.colors.text
private val Muted: Color @Composable get() = Look.colors.secondaryText
private val Slate: Color @Composable get() = Look.colors.accent
private val Edge: Color @Composable get() = Look.colors.hairline
private val Soft: Color @Composable get() = Look.colors.highlight

private enum class ConsolePage { DASHBOARD, MENU, SETTINGS, QUICK, SOUND, CONTROLS, DEVICE, SETUP }

@Composable
private fun Caption(text: String, modifier: Modifier = Modifier, size: Int = 14, color: Color = Ink, weight: FontWeight = FontWeight.Normal, align: TextAlign = TextAlign.Unspecified, maxLines: Int = Int.MAX_VALUE) {
    BasicText(text, modifier, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
        style = TextStyle(color = color, fontFamily = Look.type.body.fontFamily, fontSize = size.sp,
            fontWeight = weight, textAlign = align, lineHeight = (size * 1.25).sp))
}

/** Line icons on a shared 24-unit grid. */
@Composable
private fun ConsoleIcon(name: String, modifier: Modifier = Modifier, color: Color = Ink) {
    val path = remember(name) {
        val data = when (name) {
            "menu" -> "M3 6 H21 M3 12 H21 M3 18 H21"
            "back" -> "M12 5 L5 12 L12 19 M5 12 H21"
            "settings" -> "M9.5 3 H14.5 L15.2 6 L18 7.6 L21 6.7 L23 11 L20.7 13 L20.2 16 L21.5 18.7 L17.7 21.2 L15 19.4 L12 20 L9 19.4 L6.3 21.2 L2.5 18.7 L3.8 16 L3.3 13 L1 11 L3 6.7 L6 7.6 L8.8 6 Z M15.5 12 A3.5 3.5 0 1 1 8.5 12 A3.5 3.5 0 1 1 15.5 12"
            "bluetooth" -> "M7 7 L17 17 L12 22 V2 L17 7 L7 17"
            "anc" -> "M3 10 V14 M7.5 6 V18 M12 3 V21 M16.5 6 V18 M21 10 V14"
            "ambient" -> "M8.2 10 A3.8 3.8 0 1 1 15.8 10 A3.8 3.8 0 1 1 8.2 10 M4.5 21 C4.5 16.8 8 15 12 15 C16 15 19.5 16.8 19.5 21 Z M4 8 L5 5 M8 3 L9.5 2.4 M14.5 2.4 L16 3 M19 5 L20 8"
            "off" -> "M20.3 15.7 A9 9 0 0 0 8.3 3.7 M3.7 8.3 A9 9 0 0 0 15.7 20.3 M3 3 L21 21"
            "game" -> "M8 7 H16 C19 7 20 9 21 13 L22 17 C22.5 20 20 21 18 19 L15 16 H9 L6 19 C4 21 1.5 20 2 17 L3 13 C4 9 5 7 8 7 Z M7 10 V14 M5 12 H9 M16 11 H16.1 M19 13 H19.1"
            "battery" -> "M4 6 H18 Q20 6 20 8 V16 Q20 18 18 18 H4 Q2 18 2 16 V8 Q2 6 4 6 Z M22 10 V14"
            "volume" -> "M3 9 H7 L12 5 V19 L7 15 H3 Z M15 9 Q19 12 15 15 M18 6 Q24 12 18 18"
            "shield" -> "M12 2 L20 5 V11 C20 16 17 20 12 22 C7 20 4 16 4 11 V5 Z M8 12 L11 15 L16 9"
            "play" -> "M8 4 L20 12 L8 20 Z"
            "pause" -> "M7 4 H10 V20 H7 Z M14 4 H17 V20 H14 Z"
            "next" -> "M4 5 L16 12 L4 19 Z M19 5 H21 V19 H19 Z"
            "minus" -> "M6 12 H18"
            "plus" -> "M6 12 H18 M12 6 V18"
            "chevron" -> "M9 5 L16 12 L9 19"
            "up" -> "M5 15 L12 8 L19 15"
            "music" -> "M9 18 V6 L20 3 V15 M9 18 A3 3 0 1 1 3 18 A3 3 0 1 1 9 18 M20 15 A3 3 0 1 1 14 15 A3 3 0 1 1 20 15"
            else -> ""
        }
        androidx.compose.ui.graphics.vector.PathParser().parsePathString(data).toPath()
    }
    val filled = name in setOf("play", "pause", "next")
    Canvas(modifier.size(24.dp)) {
        withTransform({
            scale(size.width / 24f, size.height / 24f, pivot = Offset.Zero)
        }) {
            if (filled) drawPath(path, color)
            else drawPath(path, color, style = Stroke(1.7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
private fun IconAction(icon: String, description: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).semantics { contentDescription = description }.clickable(enabled = enabled, role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        ConsoleIcon(icon, color = if (enabled) Ink else Edge)
    }
}

@Composable
internal fun C30Console(vm: AppViewModel, device: Paired?, status: LinkStatus, localSleep: LocalSleepSelection, setup: @Composable () -> Unit) {
    var page by rememberSaveable { mutableStateOf(ConsolePage.DASHBOARD) }
    val state by vm.connection.state.collectAsStateWithLifecycle()
    val buds by LocalContext.current.hub.c30Repository.uiState.collectAsStateWithLifecycle()
    val prompt by vm.statusPrompt.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val live = status is LinkStatus.Connected
    LaunchedEffect(live, page) {
        if (live && page == ConsolePage.SETUP) page = ConsolePage.DASHBOARD
    }
    val model = remember(device, state.firmware?.code, state.firmware?.text, state.supports(Command.BATTERY_RIGHT)) {
        device?.let { modelOf(it, state) }
    }
    if (device != null) {
        StatusPrompts(prompt, device.address, vm::statusPromptDone)
        LaunchedEffect(device.address, model) { vm.openEqualizer(device, model) }
    }
    val eq by vm.equalizer.state.collectAsStateWithLifecycle()
    var presets by rememberSaveable { mutableStateOf(false) }
    var ldacDialog by rememberSaveable { mutableStateOf(false) }
    if (ldacDialog) LdacPhoneDialog { ldacDialog = false }
    val back = { page = ConsolePage.DASHBOARD; presets = false }
    val chooseEarbuds = {
        vm.switchEarbuds()
        page = ConsolePage.SETUP
    }
    val toggleLdac = {
        val on = state.switch(Command.LDAC) == true
        if (!on) {
            if (state.switch(Command.MULTIPOINT) == true) vm.set(Command.MULTIPOINT, 0)
            ldacDialog = true
        }
        vm.set(Command.LDAC, if (on) 0 else 1)
    }
    BackHandler(page != ConsolePage.DASHBOARD && page != ConsolePage.MENU) { back() }
    Column(Modifier.fillMaxSize().background(Paper)) {
        Box(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            val dashboard = page == ConsolePage.DASHBOARD || page == ConsolePage.MENU
            Column(Modifier.fillMaxWidth().padding(horizontal = if (dashboard) 92.dp else 56.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Caption(when (page) {
                    ConsolePage.DASHBOARD -> "SOUNDPEATS C30"
                    ConsolePage.MENU -> "SOUNDPEATS C30"
                    ConsolePage.SETTINGS -> stringResource(R.string.c30_settings)
                    ConsolePage.QUICK -> stringResource(R.string.c30_quick)
                    ConsolePage.SOUND -> stringResource(R.string.c30_sound)
                    ConsolePage.CONTROLS -> stringResource(R.string.c30_controls)
                    ConsolePage.DEVICE -> stringResource(R.string.c30_device_settings)
                    ConsolePage.SETUP -> stringResource(R.string.c30_connect_earbuds)
                }, size = 18, weight = FontWeight.Bold, align = TextAlign.Center)
                if (dashboard) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Caption(
                        if (live) listOfNotNull(stringResource(R.string.c30_connected), buds.codec).joinToString(" • ") else stringResource(R.string.c30_disconnected),
                        size = 13, color = Muted, align = TextAlign.Center
                    )
                    if (live && buds.codec != null) ConsoleIcon("shield", Modifier.size(15.dp), Muted)
                }
            }
            Box(Modifier.align(Alignment.CenterStart)) {
                if (dashboard) IconAction("menu", stringResource(R.string.c30_open_menu)) { page = ConsolePage.MENU }
                else IconAction("back", stringResource(R.string.c30_back)) { back() }
            }
            if (dashboard) {
                Row(Modifier.align(Alignment.CenterEnd)) {
                    IconAction("settings", stringResource(R.string.c30_settings)) { page = ConsolePage.SETTINGS }
                    IconAction("bluetooth", stringResource(R.string.c30_bluetooth_settings)) { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Edge))
        when (page) {
            ConsolePage.DASHBOARD, ConsolePage.MENU -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                C30Hero(buds.leftBattery, buds.caseBattery, buds.rightBattery)
                if (device == null) {
                    ConsoleCard {
                        Caption(stringResource(R.string.c30_connect_title), size = 18, weight = FontWeight.SemiBold)
                        Caption(stringResource(R.string.c30_connect_hint), color = Muted)
                        ConsoleRow(stringResource(R.string.c30_choose)) { page = ConsolePage.SETUP }
                    }
                } else {
                    NoiseCard(
                        state = state, mode = buds.ancMode, gameMode = buds.gameMode, live = live,
                        onNoise = { vm.set(Command.ANC_MODE, it) },
                        onGame = { vm.set(Command.GAME_MODE, if (it) 1 else 0) },
                        onLevel = { vm.set(Command.TRANSPARENCY_LEVEL, it) }
                    )
                    val equalizer = eq
                    ConsoleCard {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Caption(stringResource(R.string.c30_equalizer), size = 16, weight = FontWeight.SemiBold)
                            if (equalizer != null) {
                                Box(Modifier.weight(1f, fill = false).background(Soft, RoundedCornerShape(6.dp))
                                    .clickable(role = Role.Button) { presets = !presets }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)) {
                                    Caption(currentProfileName(equalizer), size = 13, maxLines = 1)
                                }
                                Spacer(Modifier.weight(1f))
                                Box(Modifier.border(1.dp, Edge, RoundedCornerShape(8.dp))
                                    .clickable(role = Role.Button) { page = ConsolePage.SOUND }
                                    .padding(horizontal = 9.dp, vertical = 6.dp)) {
                                    Caption(stringResource(R.string.c30_custom_eq), size = 13)
                                }
                            }
                        }
                        if (equalizer != null) {
                            ConsoleCurve(equalizer, Modifier.clickable(role = Role.Button) { page = ConsolePage.SOUND })
                            if (presets) {
                                equalizer.profiles.forEach { profile ->
                                    ConsoleRow(profileName(profile)) {
                                        if (live) vm.equalizer.select(profile)
                                        presets = false
                                    }
                                }
                            }
                        } else Caption(stringResource(R.string.c30_eq_unavailable), color = Muted)
                    }
                    if (state.supports(Command.MULTIPOINT)) {
                        ConsoleCard(gap = 4.dp) {
                            val on = state.switch(Command.MULTIPOINT) == true
                            ConsoleToggle(stringResource(R.string.c30_multipoint), on, live) {
                                if (!on && state.switch(Command.LDAC) == true) vm.set(Command.LDAC, 0)
                                vm.set(Command.MULTIPOINT, if (on) 0 else 1)
                            }
                            Caption(stringResource(R.string.c30_multipoint_note), color = Muted, size = 13)
                        }
                    } else if (state.supports(Command.LDAC)) {
                        ConsoleCard { ConsoleToggle(stringResource(R.string.c30_ldac), state.switch(Command.LDAC) == true, live, toggleLdac) }
                    }
                }
                MediaCard(onEnable = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                    onQuick = { if (device != null) page = ConsolePage.QUICK else page = ConsolePage.SETUP })
            }
            ConsolePage.SETTINGS -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ConsoleCard {
                    Caption(stringResource(R.string.c30_device_settings), size = 18, weight = FontWeight.SemiBold)
                    ConsoleRow(stringResource(R.string.c30_dashboard)) { back() }
                    if (device != null) {
                        ConsoleRow(stringResource(R.string.c30_quick)) { page = ConsolePage.QUICK }
                        ConsoleRow(stringResource(R.string.c30_sound_eq)) { page = ConsolePage.SOUND }
                        ConsoleRow(stringResource(R.string.c30_touch)) { page = ConsolePage.CONTROLS }
                        ConsoleRow(stringResource(R.string.c30_device_settings)) { page = ConsolePage.DEVICE }
                    }
                    ConsoleRow(stringResource(R.string.c30_choose_paired)) { chooseEarbuds() }
                }
                ConsoleCard {
                    Caption(stringResource(R.string.c30_preferences), size = 18, weight = FontWeight.SemiBold)
                    if (device != null && state.supports(Command.LDAC)) {
                        ConsoleToggle(stringResource(R.string.c30_ldac), state.switch(Command.LDAC) == true, live, toggleLdac)
                    }
                    LanguageButton(Modifier.fillMaxWidth())
                    LookButton(Modifier.fillMaxWidth())
                    ConsoleRow(stringResource(R.string.c30_enable_media)) { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                    ConsoleRow(stringResource(R.string.c30_bluetooth_settings)) { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
                }
            }
            ConsolePage.SETUP -> setup()
            else -> if (device != null) {
                val tab = when (page) {
                    ConsolePage.QUICK -> Tab.HOME
                    ConsolePage.SOUND -> Tab.SOUND
                    ConsolePage.CONTROLS -> Tab.CONTROLS
                    else -> Tab.DEVICE
                }
                key(tab) { ConnectedScreen(vm, device, live, localSleep, startTab = tab, showTabBar = false) }
            } else back()
        }
    }
    if (page == ConsolePage.MENU) {
        ConsoleDrawer(onDismiss = { back() }) {
            ConsoleRow(stringResource(R.string.c30_dashboard)) { back() }
            if (device != null) {
                ConsoleRow(stringResource(R.string.c30_quick)) { page = ConsolePage.QUICK }
                ConsoleRow(stringResource(R.string.c30_sound_eq)) { page = ConsolePage.SOUND }
                ConsoleRow(stringResource(R.string.c30_touch)) { page = ConsolePage.CONTROLS }
                ConsoleRow(stringResource(R.string.c30_device_settings)) { page = ConsolePage.DEVICE }
            }
            ConsoleRow(stringResource(R.string.c30_choose_paired)) { chooseEarbuds() }
            ConsoleRow(stringResource(R.string.c30_app_settings)) { page = ConsolePage.SETTINGS }
        }
    }
}

@Composable
private fun ConsoleDrawer(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.30f)).clickable(onClick = onDismiss)) {
            Column(
                Modifier.fillMaxHeight().fillMaxWidth(0.80f).background(Surface)
                    .pointerInput(Unit) { detectTapGestures { } }.verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Caption("SoundBeats", size = 22, weight = FontWeight.SemiBold)
                Caption("SOUNDPEATS C30", size = 13, color = Muted)
                Box(Modifier.fillMaxWidth().height(1.dp).background(Edge))
                content()
            }
        }
    }
}

@Composable
private fun NoiseCard(
    state: EarbudState, mode: BudsAncMode, gameMode: Boolean?, live: Boolean,
    onNoise: (Int) -> Unit, onGame: (Boolean) -> Unit, onLevel: (Int) -> Unit,
) {
    ConsoleCard {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Caption(stringResource(R.string.c30_noise), size = 16, weight = FontWeight.SemiBold)
            Caption(when (mode) {
                BudsAncMode.ANC -> stringResource(R.string.c30_anc_description)
                BudsAncMode.AMBIENT -> stringResource(R.string.c30_ambient)
                BudsAncMode.OFF -> stringResource(R.string.c30_off)
                BudsAncMode.UNKNOWN -> stringResource(R.string.c30_noise_hint)
            }, color = Muted, size = 13)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Triple(stringResource(R.string.c30_anc), "anc", mode == BudsAncMode.ANC),
                Triple(stringResource(R.string.c30_ambient), "ambient", mode == BudsAncMode.AMBIENT),
                Triple(stringResource(R.string.c30_off), "off", mode == BudsAncMode.OFF),
                Triple(stringResource(R.string.c30_game), "game", gameMode == true),
            ).forEachIndexed { index, (label, icon, selected) ->
                val enabled = live && if (index == 3) state.supports(Command.GAME_MODE) else state.supports(Command.ANC_MODE)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(
                        Modifier.fillMaxWidth().heightIn(min = 60.dp)
                            .background(if (selected) Slate else Surface, RoundedCornerShape(9.dp))
                            .border(1.dp, if (selected) Slate else Edge, RoundedCornerShape(9.dp))
                            .clickable(enabled = enabled, role = Role.Button) {
                                if (index == 3) onGame(gameMode != true) else onNoise(listOf(1, 2, 0)[index])
                            }.padding(horizontal = 2.dp, vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        ConsoleIcon(icon, Modifier.size(22.dp), if (selected) Look.colors.onAccent else Muted)
                        Spacer(Modifier.height(3.dp))
                        Caption(label, size = 12, color = if (selected) Look.colors.onAccent else Ink, align = TextAlign.Center)
                    }
                    if (index == 3) Caption(stringResource(R.string.c30_low_latency), size = 11, color = Muted, align = TextAlign.Center)
                }
            }
        }
        val levels = state.levels(Command.TRANSPARENCY_LEVEL)
        val active = levels.indexOfFirst { it.active }.takeIf { it >= 0 }
        ConsoleLevel(active, levels.size, live && mode == BudsAncMode.AMBIENT && levels.isNotEmpty()) { index ->
            levels.getOrNull(index)?.let { onLevel(it.code) }
        }
        if (live && mode == BudsAncMode.AMBIENT && levels.isEmpty()) {
            Caption(stringResource(R.string.c30_ambient_unavailable), size = 12, color = Muted)
        }
    }
}

@Composable
private fun ConsoleCard(gap: androidx.compose.ui.unit.Dp = 10.dp, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(Modifier.fillMaxWidth().shadow(2.dp, shape, clip = false).background(Surface, shape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(gap), content = content)
}

@Composable
private fun ConsoleRow(label: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically) {
        Caption(label, Modifier.weight(1f), weight = FontWeight.Medium)
        ConsoleIcon("chevron", Modifier.size(18.dp), Muted)
    }
}

@Composable
private fun ConsoleToggle(label: String, on: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = on, enabled = enabled, role = Role.Switch) { onClick() },
        verticalAlignment = Alignment.CenterVertically) {
        Caption(label, Modifier.weight(1f), size = 16, weight = FontWeight.SemiBold)
        Box(Modifier.size(46.dp, 26.dp).background(if (on) Slate else Edge, RoundedCornerShape(16.dp)).padding(3.dp)) {
            Box(Modifier.align(if (on) Alignment.CenterEnd else Alignment.CenterStart).size(20.dp).background(Color.White, RoundedCornerShape(12.dp)))
        }
    }
}

@Composable
private fun ConsoleLevel(active: Int?, count: Int, enabled: Boolean, onChange: (Int) -> Unit) {
    var preview by remember(active, count) { mutableFloatStateOf((active ?: 0).toFloat()) }
    val accent = if (enabled) Slate else Muted
    val edge = Edge
    val label = stringResource(R.string.c30_ambient_volume)
    val last = (count - 1).coerceAtLeast(1)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Caption(label, Modifier.weight(1f), size = 15, weight = FontWeight.SemiBold)
        Caption(if (active != null && count > 1) (preview / last * 100).roundToInt().toString() + "%" else "—",
            size = 15, weight = FontWeight.Medium)
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        ConsoleIcon("volume", Modifier.size(20.dp), Muted)
        val index = { x: Float, width: Int -> ((x / width.coerceAtLeast(1)) * last).roundToInt().coerceIn(0, last) }
        Box(Modifier.weight(1f).height(42.dp)
            .semantics {
                contentDescription = label
                if (count > 1 && active != null) {
                    progressBarRangeInfo = ProgressBarRangeInfo(preview, 0f..last.toFloat(), (count - 2).coerceAtLeast(0))
                    if (enabled) setProgress { value ->
                        val next = value.roundToInt().coerceIn(0, last)
                        preview = next.toFloat()
                        onChange(next)
                        true
                    }
                }
            }
            .pointerInput(count, enabled) {
                if (enabled && count > 1) detectTapGestures { offset ->
                    val next = index(offset.x, size.width)
                    preview = next.toFloat()
                    onChange(next)
                }
            }
            .pointerInput(count, enabled) {
                if (enabled && count > 1) detectHorizontalDragGestures(
                    onDragEnd = { onChange(preview.roundToInt()) },
                    onDragCancel = { preview = (active ?: 0).toFloat() }
                ) { change, _ ->
                    preview = index(change.position.x, size.width).toFloat()
                    change.consume()
                }
            }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val y = size.height / 2
                val pad = 8.dp.toPx()
                val x = pad + (size.width - 2 * pad).coerceAtLeast(0f) * preview / last
                drawLine(edge, Offset(pad, y), Offset(size.width - pad, y), 4.dp.toPx(), StrokeCap.Round)
                if (active != null && count > 1) {
                    drawLine(accent, Offset(pad, y), Offset(x, y), 4.dp.toPx(), StrokeCap.Round)
                    drawCircle(accent, 7.dp.toPx(), Offset(x, y))
                }
            }
        }
        LevelStep("minus", stringResource(R.string.c30_decrease), enabled && active != null && preview > 0f) {
            onChange((preview.roundToInt() - 1).coerceAtLeast(0))
        }
        LevelStep("plus", stringResource(R.string.c30_increase), enabled && active != null && preview < last) {
            onChange((preview.roundToInt() + 1).coerceAtMost(last))
        }
    }
}

@Composable
private fun LevelStep(icon: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(38.dp).semantics { contentDescription = description }
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Box(Modifier.size(22.dp).background(Soft, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
            ConsoleIcon(icon, Modifier.size(15.dp), if (enabled) Muted else Edge)
        }
    }
}

@Composable
private fun C30Hero(left: Int?, case: Int?, right: Int?) {
    val edge = Edge
    val accent = Slate
    Row(Modifier.fillMaxWidth().drawBehind {
        val r = 14.dp.toPx()
        val length = 28.dp.toPx()
        val w = size.width
        val h = size.height
        val corners = Path().apply {
            moveTo(0f, length); lineTo(0f, r); quadraticTo(0f, 0f, r, 0f); lineTo(length, 0f)
            moveTo(w - length, 0f); lineTo(w - r, 0f); quadraticTo(w, 0f, w, r); lineTo(w, length)
            moveTo(0f, h - length); lineTo(0f, h - r); quadraticTo(0f, h, r, h); lineTo(length, h)
            moveTo(w - length, h); lineTo(w - r, h); quadraticTo(w, h, w, h - r); lineTo(w, h - length)
        }
        drawPath(corners, edge, style = Stroke(1.dp.toPx()))
    }.padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(
            Triple(C30MediaAssets.Image.LEFT, "L", left),
            Triple(C30MediaAssets.Image.CASE_OPEN, stringResource(R.string.c30_case), case),
            Triple(C30MediaAssets.Image.RIGHT, "R", right),
        ).forEach { (image, label, value) ->
            val isCase = image == C30MediaAssets.Image.CASE_OPEN
            Column(Modifier.weight(if (isCase) 1.45f else 1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(148.dp), contentAlignment = Alignment.Center) {
                    C30MediaAssets.Artwork(image, Modifier.fillMaxWidth().height(if (isCase) 148.dp else 108.dp))
                }
                Row(Modifier.heightIn(min = 28.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (isCase) ConsoleIcon("battery", Modifier.size(17.dp), Muted)
                    else Canvas(Modifier.size(17.dp)) {
                        val stroke = 2.dp.toPx()
                        drawCircle(edge, (size.width - stroke) / 2, style = Stroke(stroke))
                        if (value != null) drawArc(accent, -90f, value.coerceIn(0, 100) * 3.6f, false,
                            topLeft = Offset(stroke / 2, stroke / 2),
                            size = Size(size.width - stroke, size.height - stroke), style = Stroke(stroke, cap = StrokeCap.Round))
                    }
                    Caption(label + " · " + (value?.let { it.toString() + "%" } ?: "—"), size = 13, color = Ink,
                        weight = FontWeight.Medium, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun MediaCard(onEnable: () -> Unit, onQuick: () -> Unit) {
    val media by C30MediaListener.state.collectAsStateWithLifecycle()
    val shape = RoundedCornerShape(14.dp)
    Row(Modifier.fillMaxWidth().shadow(2.dp, shape, clip = false).background(Surface, shape)
        .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(Soft), contentAlignment = Alignment.Center) {
            val art = media.artwork
            if (art != null) {
                val bitmap = remember(art) { art.asImageBitmap() }
                Image(bitmap, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else ConsoleIcon("music", Modifier.size(22.dp), Muted)
        }
        Column(Modifier.weight(1f).then(if (!media.accessGranted) Modifier.clickable(onClick = onEnable) else Modifier),
            verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Caption(media.title ?: stringResource(R.string.c30_media), size = 15, weight = FontWeight.SemiBold, maxLines = 1)
            Caption(media.artist ?: if (!media.accessGranted) stringResource(R.string.c30_enable_media)
                else stringResource(R.string.c30_no_media), size = 12, color = Muted, maxLines = 1)
        }
        MediaAction(if (media.playing) "pause" else "play",
            if (media.playing) stringResource(R.string.c30_pause) else stringResource(R.string.c30_play), media.available) {
            C30MediaListener.playPause()
        }
        MediaAction("next", stringResource(R.string.c30_next), media.available) { C30MediaListener.next() }
        Column(Modifier.width(62.dp).heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onQuick),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            ConsoleIcon("up", Modifier.size(17.dp), Muted)
            Caption(stringResource(R.string.c30_quick), size = 10, color = Muted, align = TextAlign.Center, maxLines = 2)
        }
    }
}

@Composable
private fun MediaAction(icon: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(40.dp).semantics { contentDescription = description }
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        ConsoleIcon(icon, Modifier.size(22.dp), if (enabled) Ink else Edge)
    }
}

@Composable
private fun ConsoleCurve(eq: io.github.omegadestroyer.pairfree.eq.EqState, modifier: Modifier = Modifier) {
    val gains = eq.curve
    val edge = Edge
    val accent = Slate
    val surface = Surface
    Canvas(modifier.fillMaxWidth().height(84.dp).background(surface, RoundedCornerShape(3.dp)).border(1.dp, edge, RoundedCornerShape(3.dp))) {
        val w = size.width; val h = size.height
        for (i in 0..6) drawLine(edge, Offset(w*i/6,0f), Offset(w*i/6,h), 1f)
        for (i in 0..3) drawLine(edge, Offset(0f,h*i/3), Offset(w,h*i/3), 1f)
        val range = (gains.maxOfOrNull { kotlin.math.abs(it) } ?: 0.0).coerceAtLeast(6.0)
        val point = { i: Int -> Offset(w * i / (gains.size - 1).coerceAtLeast(1), h/2 - (gains[i]/range*h*0.4).toFloat()) }
        if (gains.isNotEmpty()) {
            val path = Path().apply {
                moveTo(point(0).x, point(0).y)
                for (i in 1 until gains.size) {
                    val a = point(i-1); val b = point(i); val mid = (a.x+b.x)/2
                    cubicTo(mid,a.y,mid,b.y,b.x,b.y)
                }
            }
            val area = Path().apply {
                addPath(path)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(area, brush = Brush.verticalGradient(listOf(accent.copy(alpha = 0.22f), accent.copy(alpha = 0.03f))))
            drawPath(path, accent, style = Stroke(2.dp.toPx()))
            gains.indices.forEach { i ->
                drawCircle(surface, 3.dp.toPx(), point(i))
                drawCircle(accent, 3.dp.toPx(), point(i), style = Stroke(1.5.dp.toPx()))
            }
        }
    }
}
