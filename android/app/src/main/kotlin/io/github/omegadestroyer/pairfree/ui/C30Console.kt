package io.github.omegadestroyer.pairfree.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.ui.input.pointer.positionChange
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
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
import io.github.omegadestroyer.pairfree.look.Looks
import kotlin.math.roundToInt

private val Paper: Color @Composable get() = Look.colors.background
private val Surface: Color @Composable get() = Look.colors.panel
private val Ink: Color @Composable get() = Look.colors.text
private val Muted: Color @Composable get() = Look.colors.secondaryText
private val Slate: Color @Composable get() = Look.colors.accent
private val Edge: Color @Composable get() = Look.colors.hairline
private val Soft: Color @Composable get() = Look.colors.highlight

private enum class ConsolePage { DASHBOARD, SETTINGS, QUICK, SOUND, CONTROLS, EAR_TIPS, WATER_DRAIN, FIND_AIRPODS, MINI_WINDOW, MULTIPOINT, SETUP, ABOUT, USAGE }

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
            "settings" -> "M19.66 9.38 L22.28 9.87 L22.28 14.13 L19.66 14.62 L19.27 15.56 L20.78 17.76 L17.76 20.78 L15.56 19.27 L14.62 19.66 L14.13 22.28 L9.87 22.28 L9.38 19.66 L8.44 19.27 L6.24 20.78 L3.22 17.76 L4.73 15.56 L4.34 14.62 L1.72 14.13 L1.72 9.87 L4.34 9.38 L4.73 8.44 L3.22 6.24 L6.24 3.22 L8.44 4.73 L9.38 4.34 L9.87 1.72 L14.13 1.72 L14.62 4.34 L15.56 4.73 L17.76 3.22 L20.78 6.24 L19.27 8.44 Z M15.5 12 A3.5 3.5 0 1 1 8.5 12 A3.5 3.5 0 1 1 15.5 12"
            "bluetooth" -> "M7 7 L17 17 L12 22 V2 L17 7 L7 17"
            "disconnect" -> "M7 7 L17 17 L12 22 V2 L17 7 L7 17 M3 3 L21 21"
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
            "check" -> "M4 12 L9 17 L20 6"
            "up" -> "M5 15 L12 8 L19 15"
            "down" -> "M5 9 L12 16 L19 9"
            "sound" -> "M3 10 V14 M7 6 V18 M12 3 V21 M17 6 V18 M21 10 V14"
            "ear" -> "M8 18 C8 21 13 22 14 18 C15 15 18 14 19 10 C20 5 16 2 12 2 C7 2 4 6 4 11 M8 11 C8 7 10 6 12 6 C15 6 16 9 15 11 C14 13 11 13 11 16"
            "find" -> "M12 2 A10 10 0 1 1 12 22 A10 10 0 1 1 12 2 M12 7 A5 5 0 1 1 12 17 A5 5 0 1 1 12 7 M12 11 V13"
            "water" -> "M12 2 C10 6 5 10 5 15 A7 7 0 0 0 19 15 C19 10 14 6 12 2 Z M8 15 C8 18 10 20 12 20"
            "stop" -> "M6 6 H18 V18 H6 Z"
            "touch" -> "M9 12 V5 A3 3 0 0 1 15 5 V11 L18 10 Q22 10 21 15 L19 20 H10 L4 14 Q2 11 5 10 Z"
            "device" -> "M6 3 H18 Q20 3 20 5 V19 Q20 21 18 21 H6 Q4 21 4 19 V5 Q4 3 6 3 Z M9 17 H15"
            "chart" -> "M3 20 H21 M6 16 V11 M12 16 V4 M18 16 V8"
            "info" -> "M12 3 A9 9 0 1 1 12 21 A9 9 0 1 1 12 3 M12 11 V17 M12 7 V8"
            "linkedin" -> "M4 9 V20 M4 4 V5 M9 20 V9 M9 13 C9 7 19 7 19 13 V20"
            "github" -> "M8 20 C3 18 2 13 4 9 L4 4 L9 6 Q12 5 15 6 L20 4 L20 9 C22 14 19 19 16 20 M8 20 V17 M16 20 V17 M8 13 H8.1 M16 13 H16.1"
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
private fun FloatingHeaderAction(icon: String, description: String, onClick: () -> Unit) {
    Box(Modifier.size(46.dp).clip(RoundedCornerShape(23.dp)).background(Surface)
        .border(1.dp, Edge, RoundedCornerShape(23.dp))
        .semantics { contentDescription = description }
        .clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        ConsoleIcon(icon, color = Ink)
    }
}

/** A geometric initial inspired by the angled SOUNDPEATS mark. */
@Composable
private fun SoundPeatsTitle(size: Int, modifier: Modifier = Modifier) {
    val color = Ink
    val glyphHeight = with(androidx.compose.ui.platform.LocalDensity.current) { size.sp.toDp() }
    Row(modifier.semantics { contentDescription = "SOUNDPEATS C30" },
        verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.width(glyphHeight * 0.72f).height(glyphHeight * 0.82f)) {
            val glyphWidth = this.size.width
            val glyphPixelHeight = this.size.height
            val mark = Path().apply {
                moveTo(24f, 0f)
                lineTo(7f, 0f)
                lineTo(0f, 8f)
                lineTo(0f, 14f)
                lineTo(16f, 14f)
                lineTo(12f, 19f)
                lineTo(0f, 19f)
                lineTo(0f, 25f)
                lineTo(16f, 25f)
                lineTo(24f, 16f)
                lineTo(24f, 9f)
                lineTo(8f, 9f)
                lineTo(11f, 6f)
                lineTo(24f, 6f)
                close()
            }
            withTransform({ scale(glyphWidth / 24f, glyphPixelHeight / 25f, pivot = Offset.Zero) }) {
                drawPath(mark, color)
            }
        }
        Spacer(Modifier.width(1.dp))
        BasicText("OUNDPEATS C30", style = TextStyle(
            color = color,
            fontFamily = io.github.omegadestroyer.pairfree.ui.theme.PlexSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = size.sp,
            letterSpacing = 0.5.sp,
        ), maxLines = 1)
    }
}

@Composable
internal fun C30Console(vm: AppViewModel, device: Paired?, status: LinkStatus, localSleep: LocalSleepSelection, setup: @Composable () -> Unit) {
    var page by rememberSaveable { mutableStateOf(ConsolePage.DASHBOARD) }
    val drawer = rememberSlidingDrawerState()
    val dashboardRequested by io.github.omegadestroyer.pairfree.DashboardNavigation.requested.collectAsStateWithLifecycle()
    LaunchedEffect(dashboardRequested) {
        if (dashboardRequested) {
            drawer.close()
            page = ConsolePage.DASHBOARD
            io.github.omegadestroyer.pairfree.DashboardNavigation.requested.value = false
        }
    }
    val usageRequested by io.github.omegadestroyer.pairfree.UsageNavigation.requested.collectAsStateWithLifecycle()
    LaunchedEffect(usageRequested) {
        if (usageRequested) {
            page = ConsolePage.USAGE
            io.github.omegadestroyer.pairfree.UsageNavigation.requested.value = false
        }
    }
    val state by vm.connection.state.collectAsStateWithLifecycle()
    val buds by LocalContext.current.hub.c30Repository.uiState.collectAsStateWithLifecycle()
    val prompt by vm.statusPrompt.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val live = status is LinkStatus.Connected
    val draining = state.switch(Command.WATER_DRAIN) == true
    LaunchedEffect(live, draining) {
        if (live && draining) {
            kotlinx.coroutines.delay(32_000)
            while (true) {
                vm.connection.refreshWaterDrain()
                kotlinx.coroutines.delay(5_000)
            }
        }
    }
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
    var ldacDialog by rememberSaveable { mutableStateOf(false) }
    if (ldacDialog) LdacPhoneDialog { ldacDialog = false }
    val overlayGranted = rememberOverlayPermission()
    var miniWindowDismissed by rememberSaveable(device?.address) { mutableStateOf(false) }
    if (live && device != null && page == ConsolePage.DASHBOARD && !overlayGranted &&
        !miniWindowDismissed && prompt == null && !ldacDialog && !drawer.visible) {
        MiniWindowPermissionDialog { miniWindowDismissed = true }
    }
    val back = { page = ConsolePage.DASHBOARD }
    val chooseEarbuds = {
        vm.switchEarbuds()
        page = ConsolePage.DASHBOARD
    }
    val toggleLdac = {
        val on = state.switch(Command.LDAC) == true
        if (!on) {
            if (state.switch(Command.MULTIPOINT) == true) vm.set(Command.MULTIPOINT, 0)
            ldacDialog = true
        }
        vm.set(Command.LDAC, if (on) 0 else 1)
    }
    BackHandler(page != ConsolePage.DASHBOARD && !drawer.visible) { back() }
    SlidingConsoleDrawer(drawer, drawer = {
        ConsoleDrawer(live = live, onDisconnect = if (device != null) ({
            drawer.close()
            chooseEarbuds()
        }) else null) {
            DrawerItem("device", stringResource(R.string.c30_dashboard), selected = page == ConsolePage.DASHBOARD) { drawer.close(); back() }
            if (device != null) {
                DrawerItem("sound", stringResource(R.string.c30_sound_eq), selected = page == ConsolePage.SOUND) { drawer.close(); page = ConsolePage.SOUND }
                DrawerItem("chart", "Usage statistics", selected = page == ConsolePage.USAGE) { drawer.close(); page = ConsolePage.USAGE }
                DrawerItem("touch", stringResource(R.string.c30_touch), selected = page == ConsolePage.CONTROLS) { drawer.close(); page = ConsolePage.CONTROLS }

            }
            if (device == null) DrawerItem("chart", "Usage statistics", selected = page == ConsolePage.USAGE) { drawer.close(); page = ConsolePage.USAGE }
            DrawerItem("settings", stringResource(R.string.c30_settings), selected = page == ConsolePage.SETTINGS) { drawer.close(); page = ConsolePage.SETTINGS }
            DrawerItem("info", "About", selected = page == ConsolePage.ABOUT) { drawer.close(); page = ConsolePage.ABOUT }
        }
    }) {
    val dashboard = page == ConsolePage.DASHBOARD
    val dashboardScroll = rememberScrollState()
    val backdrop = rememberGraphicsLayer()
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().then(if (dashboard) Modifier.drawWithContent {
        backdrop.record { this@drawWithContent.drawContent() }
        drawLayer(backdrop)
    } else Modifier).background(Paper)) {
        if (!dashboard) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (page == ConsolePage.WATER_DRAIN || page == ConsolePage.EAR_TIPS ||
                page == ConsolePage.FIND_AIRPODS || page == ConsolePage.MINI_WINDOW) {
                IconAction("back", stringResource(R.string.c30_back)) { back() }
            } else {
                IconAction("menu", stringResource(R.string.c30_open_menu)) { drawer.open() }
            }
            Spacer(Modifier.width(8.dp))
            Caption(when (page) {
                ConsolePage.DASHBOARD -> "SOUNDPEATS C30"
                ConsolePage.SETTINGS -> stringResource(R.string.c30_settings)
                ConsolePage.QUICK -> stringResource(R.string.c30_quick)
                ConsolePage.SOUND -> stringResource(R.string.c30_sound)
                ConsolePage.CONTROLS -> stringResource(R.string.c30_controls)
                ConsolePage.EAR_TIPS -> stringResource(R.string.ear_tips)
                ConsolePage.WATER_DRAIN -> stringResource(R.string.water_drain)
                ConsolePage.FIND_AIRPODS -> stringResource(R.string.find_airpods_title)
                ConsolePage.MINI_WINDOW -> stringResource(R.string.c30_preferences_window)

                ConsolePage.MULTIPOINT -> "Connected devices"

                ConsolePage.SETUP -> stringResource(R.string.c30_connect_earbuds)
                ConsolePage.ABOUT -> "About"
                ConsolePage.USAGE -> "Usage statistics"
            }, Modifier.weight(1f), size = 22, weight = FontWeight.SemiBold, maxLines = 1)
            if (dashboard) IconAction("bluetooth", stringResource(R.string.c30_bluetooth_settings)) {
                context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            }
        }
        }
        when (page) {
            ConsolePage.DASHBOARD -> Column(
                Modifier.fillMaxSize().verticalScroll(dashboardScroll)
                    .padding(start = 16.dp, end = 16.dp, top = 76.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                UpdateNotice()
                C30Hero(buds.leftBattery.takeIf { live }, buds.caseBattery.takeIf { live },
                    buds.rightBattery.takeIf { live }, live)
                if (device == null) {
                    val paired by vm.paired.collectAsStateWithLifecycle()
                    val bluetoothOn by vm.bluetoothOn.collectAsStateWithLifecycle()
                    ConsoleCard {
                        Caption(stringResource(R.string.c30_connect_title), size = 18, weight = FontWeight.SemiBold)
                        when {
                            !bluetoothOn -> ConsoleRow(stringResource(R.string.c30_bluetooth_settings)) {
                                context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                            }
                            paired.isEmpty() -> Caption(stringResource(R.string.no_paired), color = Muted)
                            else -> paired.forEach { item ->
                                PairedRow(item, connecting = (status as? LinkStatus.Connecting)?.device == item) { vm.connect(item) }
                            }
                        }
                    }
                } else if (!live) {
                    ConsoleCard {
                        Caption(stringResource(R.string.c30_disconnected), size = 18, weight = FontWeight.SemiBold)
                        ConsoleRow("Reconnect") { vm.connect(device) }
                    }
                } else {
                    NoiseCard(
                        state = state, mode = buds.ancMode, gameMode = buds.gameMode, live = live,
                        onNoise = { vm.set(Command.ANC_MODE, it) },
                        onGame = { vm.set(Command.GAME_MODE, if (it) 1 else 0) },
                        onLevel = { vm.set(Command.TRANSPARENCY_LEVEL, it) },
                        onAncLevel = { vm.set(Command.ANC_LEVEL, it) }
                    )
                    MediaCard(onEnable = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) })
                }
                ConsoleCard(gap = 4.dp) {
                    Caption("Quick actions", size = 18, weight = FontWeight.SemiBold)
                    if (device != null && live) {
                        DashboardRow("find", stringResource(R.string.find_airpods_title)) { page = ConsolePage.FIND_AIRPODS }
                        if (state.supports(Command.LDAC)) {
                            QuickAction("sound", stringResource(R.string.c30_ldac), state.switch(Command.LDAC), live,
                                onOpen = { page = ConsolePage.SETTINGS }, onToggle = toggleLdac)
                        }
                        if (state.supports(Command.TOUCH_DISABLED)) {
                            val enabled = state.switch(Command.TOUCH_DISABLED)?.not()
                            QuickAction("touch", stringResource(R.string.c30_touch), enabled, live,
                                onOpen = { page = ConsolePage.CONTROLS },
                                onToggle = { vm.set(Command.TOUCH_DISABLED, if (enabled == true) 1 else 0) })
                        }
                        if (state.supports(Command.MULTIPOINT)) {
                            val on = state.switch(Command.MULTIPOINT)
                            val names = remember(on, live, state) { context.hub.audio.connectedNames() }
                            QuickAction("bluetooth", stringResource(R.string.c30_multipoint), on, live,
                                detail = if (on == true) names.joinToString().ifEmpty { "Connected device names unavailable" } else null,
                                onOpen = { page = ConsolePage.MULTIPOINT }, onToggle = {
                                    if (on != true && state.switch(Command.LDAC) == true) vm.set(Command.LDAC, 0)
                                    vm.set(Command.MULTIPOINT, if (on == true) 0 else 1)
                                })
                        }
                    }
                }
                if (device != null && live) {
                    DashboardFeatureTiles(
                        draining = state.switch(Command.WATER_DRAIN) == true,
                        waterAvailable = state.supports(Command.WATER_DRAIN) && Command.WATER_DRAIN.set != null,
                        onEarTips = { page = ConsolePage.EAR_TIPS },
                        onWaterDrain = { page = ConsolePage.WATER_DRAIN },
                    )
                    if (eq != null) {
                        ConsoleCard {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Caption("Equalizer profiles", Modifier.weight(1f), size = 18, weight = FontWeight.SemiBold)
                                IconAction("chevron", "Open equalizer") { page = ConsolePage.SOUND }
                            }
                            PresetStrip(eq!!, vm.equalizer)
                        }
                    }
                    ConsoleCard(gap = 2.dp) {
                        DashboardRow("touch", stringResource(R.string.c30_touch)) { page = ConsolePage.CONTROLS }
                        DashboardRow("settings", stringResource(R.string.c30_app_settings)) { page = ConsolePage.SETTINGS }
                    }
                }
            }
            ConsolePage.FIND_AIRPODS -> FindAirPodsScreen(device = device, live = live)
            ConsolePage.MINI_WINDOW -> MiniWindowSetup(device)
            ConsolePage.WATER_DRAIN -> WaterDrainScreen(
                draining = state.switch(Command.WATER_DRAIN) == true,
                available = live && state.supports(Command.WATER_DRAIN) && Command.WATER_DRAIN.set != null,
                onStart = { vm.set(Command.WATER_DRAIN, 1) },
                onStop = { vm.set(Command.WATER_DRAIN, 0) },
            )
            ConsolePage.EAR_TIPS -> if (device != null) {
                androidx.compose.runtime.CompositionLocalProvider(LocalC30Details provides true) {
                    if (state.hasFitTest) {
                        FitTestScreen(device, state, vm, onClose = back)
                    } else {
                        SealCheckScreen(onClose = back)
                    }
                }
            } else back()
            ConsolePage.MULTIPOINT -> {
                var names by remember { mutableStateOf(emptyList<String>()) }
                LaunchedEffect(Unit) {
                    while (true) {
                        names = context.hub.audio.connectedNames()
                        kotlinx.coroutines.delay(3000)
                    }
                }
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                    ConsoleCard {
                        Caption("Connected devices", size = 20, weight = FontWeight.SemiBold)
                        Caption("Audio devices reported by this phone.", color = Muted)
                        if (names.isEmpty()) Caption("No connected audio devices reported.", color = Muted)
                        names.forEach { name ->
                            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                ConsoleIcon("bluetooth", Modifier.size(24.dp), Slate)
                                Caption(name, Modifier.weight(1f), size = 16, weight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
            ConsolePage.SETTINGS -> {
                if (device != null) {
                    androidx.compose.runtime.CompositionLocalProvider(LocalC30Details provides true) {
                        ConnectedScreen(vm, device, live, localSleep, startTab = Tab.DEVICE, showTabBar = false,
                            appPreferences = { ConsoleAppPreferences(device.shownName, live) { page = ConsolePage.MINI_WINDOW } })
                    }
                } else {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        ConsoleAppPreferences(null, false) { page = ConsolePage.MINI_WINDOW }
                    }
                }
            }
            ConsolePage.USAGE -> UsageScreen()
            ConsolePage.ABOUT -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ConsoleCard {
                    Caption("Peats C30", size = 24, weight = FontWeight.SemiBold)
                    Caption("Version ${io.github.omegadestroyer.pairfree.BuildConfig.VERSION_NAME}", color = Muted)
                }
                ConsoleCard {
                    Caption("Developer", size = 18, weight = FontWeight.SemiBold)
                    Caption("H-Ossama", size = 16)
                    DashboardRow("github", "GitHub") {
                        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/H-Ossama")))
                    }
                    DashboardRow("linkedin", "LinkedIn") {
                        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.linkedin.com/in/h-oussama")))
                    }
                }
                AboutCredits()
            }
            ConsolePage.SETUP -> setup()
            else -> if (device != null) {
                val tab = when (page) {
                    ConsolePage.QUICK -> Tab.HOME
                    ConsolePage.SOUND -> Tab.SOUND
                    ConsolePage.CONTROLS -> Tab.CONTROLS
                    else -> Tab.DEVICE
                }
                key(tab) {
                    androidx.compose.runtime.CompositionLocalProvider(LocalC30Details provides true) {
                        ConnectedScreen(vm, device, live, localSleep, startTab = tab, showTabBar = false)
                    }
                }
            } else back()
        }
    }
    if (dashboard) {
        val fraction = (dashboardScroll.value / 160f).coerceIn(0f, 1f)
        Box(Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
            Box(Modifier.matchParentSize().background(Paper)) {
                Box(Modifier.matchParentSize().graphicsLayer {
                    renderEffect = android.graphics.RenderEffect.createBlurEffect(
                        24.dp.toPx(), 24.dp.toPx(), android.graphics.Shader.TileMode.CLAMP
                    ).asComposeRenderEffect()
                }.drawWithContent { drawLayer(backdrop) })
                Box(Modifier.matchParentSize().background(Paper.copy(alpha = 0.72f)))
            }
            SoundPeatsTitle((20f - 3f * fraction).roundToInt(), Modifier.padding(horizontal = 62.dp))
            Box(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                Box(Modifier.align(Alignment.CenterStart)) {
                    FloatingHeaderAction("menu", stringResource(R.string.c30_open_menu)) { drawer.open() }
                }
                Box(Modifier.align(Alignment.CenterEnd)) {
                    FloatingHeaderAction("bluetooth", stringResource(R.string.c30_bluetooth_settings)) {
                        context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                    }
                }
            }
        }
    }
    }
    }
}

@Composable
private fun ConsoleDrawer(live: Boolean, onDisconnect: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Paper).padding(horizontal = 16.dp, vertical = 24.dp)) {
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().background(Surface, RoundedCornerShape(24.dp)).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            C30MediaAssets.Artwork(C30MediaAssets.Image.CASE_OPEN, Modifier.size(64.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Caption("Peats C30", size = 20, weight = FontWeight.SemiBold)
                Caption("SOUNDPEATS C30", size = 14, color = Muted)
                Caption(stringResource(if (live) R.string.c30_connected else R.string.c30_disconnected),
                    size = 13, color = if (live) Slate else Muted)
            }
        }
        Spacer(Modifier.height(8.dp))
        content()
    }
    if (onDisconnect != null) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(18.dp))
            .border(1.dp, batteryStatusColor(10), RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = onDisconnect).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            val red = batteryStatusColor(10)
            ConsoleIcon("disconnect", Modifier.size(22.dp), red)
            Caption(stringResource(R.string.desktop_tray_disconnect), color = red, weight = FontWeight.SemiBold)
        }
    }
    }
}

@Composable
private fun DrawerItem(icon: String, label: String, selected: Boolean = false, destructive: Boolean = false, onClick: () -> Unit) {
    val tint = if (destructive) batteryStatusColor(10) else if (selected) Slate else Muted
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(18.dp))
        .background(if (selected) Soft else Color.Transparent)
        .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        ConsoleIcon(icon, Modifier.size(22.dp), tint)
        Caption(label, Modifier.weight(1f), size = 16, color = if (destructive || selected) tint else Ink,
            weight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
    }
}

@Composable
private fun NoiseCard(
    state: EarbudState, mode: BudsAncMode, gameMode: Boolean?, live: Boolean,
    onNoise: (Int) -> Unit, onGame: (Boolean) -> Unit, onLevel: (Int) -> Unit, onAncLevel: (Int) -> Unit,
) {
    ConsoleCard {
        Caption(stringResource(R.string.c30_noise), size = 18, weight = FontWeight.SemiBold)
        val options = listOf(
            Triple(stringResource(R.string.c30_off), "off", mode == BudsAncMode.OFF),
            Triple(stringResource(R.string.c30_ambient), "ambient", mode == BudsAncMode.AMBIENT),
            Triple(stringResource(R.string.c30_anc), "anc", mode == BudsAncMode.ANC),
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val stacked = maxWidth < 280.dp || androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f
            val choice: @Composable (Int, Modifier) -> Unit = { index, modifier ->
                val (label, icon, selected) = options[index]
                Column(modifier.heightIn(min = 72.dp)
                    .clickable(enabled = live && state.supports(Command.ANC_MODE), role = Role.RadioButton) {
                        onNoise(listOf(0, 2, 1)[index])
                    }.semantics { contentDescription = label }.padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(24.dp))
                        .background(if (selected) Soft else Paper)
                        .then(if (selected) Modifier.border(1.5.dp, Slate, RoundedCornerShape(24.dp)) else Modifier),
                        contentAlignment = Alignment.Center) {
                        ConsoleIcon(icon, color = if (selected) Slate else Muted)
                    }
                    Caption(label, size = 13, color = if (selected) Slate else Muted,
                        weight = if (selected) FontWeight.SemiBold else FontWeight.Normal, align = TextAlign.Center)
                }
            }
            if (stacked) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    options.indices.forEach { choice(it, Modifier.fillMaxWidth()) }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    options.indices.forEach { choice(it, Modifier.weight(1f)) }
                }
            }
        }
        val scenes = state.levels(Command.ANC_LEVEL)
        var showScenes by remember { mutableStateOf(false) }
        if (mode == BudsAncMode.ANC && scenes.isNotEmpty()) {
            val active = scenes.firstOrNull { it.active }?.code
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .clickable(enabled = live, role = Role.Button) { showScenes = true },
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Caption("Noise reduction method", size = 15, weight = FontWeight.SemiBold)
                    Caption(active?.let { sceneName(it) } ?: "Unknown", size = 13, color = Muted)
                }
                ConsoleIcon("chevron", Modifier.size(20.dp), Muted)
            }
            if (showScenes && live) {
                Dialog(onDismissRequest = { showScenes = false }) {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Surface).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Caption("Noise reduction method", size = 20, weight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                        scenes.forEach { scene ->
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                                .background(if (scene.active) Soft else Color.Transparent)
                                .clickable(role = Role.Button) {
                                    onAncLevel(scene.code)
                                    showScenes = false
                                }.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Caption(sceneName(scene.code), Modifier.weight(1f), size = 16,
                                    color = if (scene.active) Slate else Ink,
                                    weight = if (scene.active) FontWeight.SemiBold else FontWeight.Normal)
                                if (scene.active) ConsoleIcon("check", Modifier.size(22.dp), Slate)
                            }
                        }
                    }
                }
            }
        }
        val levels = state.levels(Command.TRANSPARENCY_LEVEL)
        if (mode == BudsAncMode.AMBIENT) {
            Caption(stringResource(R.string.c30_ambient), size = 14, weight = FontWeight.Medium)
            if (levels.isNotEmpty()) {
                ConsoleLevel(levels.indexOfFirst { it.active }.takeIf { it >= 0 }, levels.size, live) { index ->
                    levels.getOrNull(index)?.let { onLevel(it.code) }
                }
            } else {
                Caption(stringResource(R.string.c30_ambient_unavailable), size = 13, color = Muted)
            }
        }
        if (state.supports(Command.GAME_MODE)) {
            ConsoleToggle(stringResource(R.string.c30_game), gameMode == true, live) { onGame(gameMode != true) }
        }
    }
}

@Composable
private fun ConsoleCard(gap: androidx.compose.ui.unit.Dp = 10.dp, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(Modifier.fillMaxWidth().background(Surface, shape).padding(16.dp),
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
private fun DashboardRow(icon: String, label: String, detail: String? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        ConsoleIcon(icon, Modifier.size(24.dp), Ink)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Caption(label, size = 16, weight = FontWeight.Medium)
            if (detail != null) Caption(detail, size = 13, color = Muted, maxLines = 1)
        }
        ConsoleIcon("chevron", Modifier.size(18.dp), Muted)
    }
}

@Composable
private fun QuickAction(icon: String, label: String, on: Boolean?, enabled: Boolean,
    detail: String? = null, onOpen: () -> Unit, onToggle: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onOpen),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ConsoleIcon(icon, Modifier.size(22.dp), Muted)
            Column(Modifier.weight(1f)) {
                Caption(label, size = 16, weight = FontWeight.Medium)
                if (detail != null) Caption(detail, size = 12, color = Muted)
            }
        }
        Box(Modifier.size(56.dp, 48.dp).toggleable(value = on == true, enabled = enabled && on != null,
            role = Role.Switch) { onToggle() }.semantics { contentDescription = label },
            contentAlignment = Alignment.Center) {
            Box(Modifier.size(46.dp, 26.dp).background(if (on == true) Slate else Edge, RoundedCornerShape(16.dp)).padding(3.dp)) {
                Box(Modifier.align(if (on == true) Alignment.CenterEnd else Alignment.CenterStart)
                    .size(20.dp).background(Color.White, RoundedCornerShape(12.dp)))
            }
        }
    }
}

@Composable
internal fun PresetStrip(eq: io.github.omegadestroyer.pairfree.eq.EqState, actions: io.github.omegadestroyer.pairfree.eq.EqActions) {
    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(eq.profiles.size) { index ->
            val profile = eq.profiles[index]
            val selected = eq.selected?.id == profile.id
            Column(Modifier.width(104.dp).clip(RoundedCornerShape(16.dp))
                .background(if (selected) Soft else Paper)
                .clickable(role = Role.Button) { actions.select(profile) }.padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                val art = when (profile.name.lowercase(java.util.Locale.ROOT)) {
                    "classic" -> R.drawable.eq_art_classic
                    "bass boost" -> R.drawable.eq_art_bass_boost
                    "bass reduction" -> R.drawable.eq_art_bass_reduction
                    "treble enhancement" -> R.drawable.eq_art_treble
                    "electronic" -> R.drawable.eq_art_electronic
                    "popular" -> R.drawable.eq_art_popular
                    "classical music" -> R.drawable.eq_art_classical
                    "rock&roll" -> R.drawable.eq_art_rock
                    "folk" -> R.drawable.eq_art_folk
                    "book whisper" -> R.drawable.eq_art_book
                    "hifi" -> R.drawable.eq_art_hifi
                    "acg" -> R.drawable.eq_art_acg
                    else -> R.drawable.eq_art_custom
                }
                Image(androidx.compose.ui.res.painterResource(art), contentDescription = null,
                    modifier = Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxWidth().height(38.dp), contentAlignment = Alignment.Center) {
                    Caption(profileName(profile), size = 13, color = if (selected) Slate else Ink,
                        align = TextAlign.Center, maxLines = 2)
                }
            }
        }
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
    Box(Modifier.size(48.dp).semantics { contentDescription = description }
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Box(Modifier.size(22.dp).background(Soft, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
            ConsoleIcon(icon, Modifier.size(15.dp), if (enabled) Muted else Edge)
        }
    }
}

@Composable
private fun C30Hero(left: Int?, case: Int?, right: Int?, live: Boolean) {
    Box(Modifier.fillMaxWidth()) {
    Column(Modifier.fillMaxWidth().padding(top = 64.dp).background(Surface, RoundedCornerShape(24.dp))
        .padding(start = 16.dp, end = 16.dp, top = 72.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Caption(stringResource(if (live) R.string.c30_connected else R.string.c30_disconnected),
            size = 14, color = if (live) batteryStatusColor(100) else Muted, weight = FontWeight.Medium)
        Physical {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf("L" to left, stringResource(R.string.c30_case) to case, "R" to right).forEachIndexed { index, (label, value) ->
                    Column(Modifier.weight(if (index == 1) 1.7f else 1f), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val ringColor = value?.let { batteryStatusColor(it) } ?: Edge
                        val trackColor = Edge
                        Box(Modifier.size(54.dp), contentAlignment = Alignment.Center) {
                            Canvas(Modifier.fillMaxSize()) {
                                val stroke = 3.dp.toPx()
                                val radius = (size.minDimension - stroke) / 2f
                                drawCircle(trackColor, radius = radius, style = Stroke(stroke))
                                if (value != null && value > 0) {
                                    drawArc(ringColor, -90f, value.coerceIn(0, 100) * 3.6f, false,
                                        topLeft = Offset(center.x - radius, center.y - radius),
                                        size = Size(radius * 2, radius * 2),
                                        style = Stroke(stroke, cap = StrokeCap.Round))
                                }
                            }
                            Caption(value?.let { "$it%" } ?: "—", size = 13, color = Ink, weight = FontWeight.Medium)
                        }
                        Caption(label, size = 12, color = Muted)
                    }
                }
            }
        }
    }
    Physical {
        Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(horizontal = 24.dp).height(130.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            C30MediaAssets.Artwork(C30MediaAssets.Image.LEFT, Modifier.weight(1f).height(94.dp))
            C30MediaAssets.Artwork(C30MediaAssets.Image.CASE_OPEN, Modifier.weight(1.7f).height(130.dp))
            C30MediaAssets.Artwork(C30MediaAssets.Image.RIGHT, Modifier.weight(1f).height(94.dp))
        }
    }
    }
}

@Composable
private fun MediaCard(onEnable: () -> Unit) {
    val media by C30MediaListener.state.collectAsStateWithLifecycle()
    if (!media.accessGranted) {
        ConsoleCard(gap = 4.dp) {
            DashboardRow("music", "Media controls", "Enable notification access") { onEnable() }
        }
        return
    }
    val shape = RoundedCornerShape(20.dp)
    Row(Modifier.fillMaxWidth().background(Surface, shape)
        .padding(horizontal = 14.dp, vertical = 10.dp),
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

    }
}

@Composable
private fun MediaAction(icon: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).semantics { contentDescription = description }
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        ConsoleIcon(icon, Modifier.size(22.dp), if (enabled) Ink else Edge)
    }
}


@Composable
private fun ConsoleAppPreferences(deviceName: String?, live: Boolean, onMiniWindow: () -> Unit) {
    val context = LocalContext.current
    if (deviceName != null) {
        ConsoleCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                C30MediaAssets.Artwork(C30MediaAssets.Image.CASE_OPEN, Modifier.size(72.dp))
                Column {
                    Caption(deviceName, size = 20, weight = FontWeight.SemiBold)
                    Caption(stringResource(if (live) R.string.c30_connected else R.string.c30_disconnected), color = Muted)
                }
            }
        }
    }
    val media by C30MediaListener.state.collectAsStateWithLifecycle()
    var overlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        overlay = Settings.canDrawOverlays(context)
    }
    ConsoleCard {
        Caption(stringResource(R.string.c30_preferences), size = 20, weight = FontWeight.SemiBold)
        LanguageButton(Modifier.fillMaxWidth())
        ConsoleThemePicker()
    }
    ConsoleCard {
        Caption(stringResource(R.string.c30_preferences_permissions), size = 20, weight = FontWeight.SemiBold)
        DashboardRow("music", stringResource(R.string.c30_enable_media),
            stringResource(if (media.accessGranted) R.string.c30_preferences_on else R.string.c30_preferences_off)) {
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
    }
    ConsoleCard {
        Caption(stringResource(R.string.c30_preferences_window), size = 20, weight = FontWeight.SemiBold)
        DashboardRow("device", stringResource(R.string.c30_preferences_overlay), stringResource(if (overlay) R.string.c30_preferences_on else R.string.c30_preferences_off)) {
            onMiniWindow()
        }
        ConsoleRow(stringResource(R.string.c30_preferences_test)) {
            context.startActivity(Intent(context, io.github.omegadestroyer.pairfree.status.C30PopupActivity::class.java)
                .putExtra("preview", true))
        }
    }
}

@Composable
private fun ConsoleThemePicker() {
    val context = LocalContext.current
    val selected by Looks.flow(context).collectAsStateWithLifecycle()
    Caption(stringResource(R.string.app_look_title), size = 15, weight = FontWeight.Medium)
    Looks.ALL.forEach { theme ->
        val active = selected.id == theme.id
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) Soft else Color.Transparent)
            .clickable(role = Role.RadioButton) { Looks.choose(context, theme) }
            .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(24.dp).clip(RoundedCornerShape(12.dp))
                .background(androidx.compose.ui.graphics.Color(
                    theme.palette(false).background.resolve(context)))
                .border(1.dp, Edge, RoundedCornerShape(12.dp)))
            Caption(stringResource(theme.name), Modifier.weight(1f), size = 16,
                color = if (active) Slate else Ink,
                weight = if (active) FontWeight.SemiBold else FontWeight.Normal)
            if (active) ConsoleIcon("check", Modifier.size(20.dp), Slate)
        }
    }
}

@Composable
private fun DashboardFeatureTiles(
    draining: Boolean,
    waterAvailable: Boolean,
    onEarTips: () -> Unit,
    onWaterDrain: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FeatureTile("ear", stringResource(R.string.ear_tips), Modifier.weight(1f), onClick = onEarTips)
        FeatureTile("water", stringResource(R.string.water_drain), Modifier.weight(1f),
            enabled = waterAvailable, active = draining, onClick = onWaterDrain)
    }
}

@Composable
private fun FeatureTile(
    icon: String,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    Column(modifier.heightIn(min = 112.dp).clip(RoundedCornerShape(20.dp))
        .background(if (active) Soft else Surface)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(44.dp).background(Soft, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center) {
            ConsoleIcon(icon, Modifier.size(26.dp), if (enabled) Slate else Muted)
        }
        Caption(label, size = 16, color = if (enabled) Ink else Muted, weight = FontWeight.SemiBold)
    }
}

@Composable
private fun WaterDrainScreen(
    draining: Boolean,
    available: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ConsoleCard(gap = 14.dp) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(44.dp).background(Soft, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center) {
                    ConsoleIcon("water", Modifier.size(26.dp), Slate)
                }
                Column(Modifier.weight(1f)) {
                    Caption(stringResource(R.string.water_drain), size = 20, weight = FontWeight.SemiBold)
                    Caption(stringResource(if (draining) R.string.c30_drain_active else R.string.c30_drain_ready),
                        size = 14, color = if (draining) Slate else Muted)
                }
            }
            Box(Modifier.fillMaxWidth().height(176.dp).clip(RoundedCornerShape(18.dp)).background(Paper),
                contentAlignment = Alignment.Center) {
                if (draining) {
                    val transition = rememberInfiniteTransition(label = "drain wave")
                    val phase by transition.animateFloat(
                        initialValue = 0f, targetValue = (2 * Math.PI).toFloat(),
                        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
                        label = "wave phase",
                    )
                    DrainWave(phase, true)
                } else {
                    DrainWave(0f, false)
                }
            }
            Caption(stringResource(R.string.c30_drain_visual_note), size = 13, color = Muted)
        }
        Caption(stringResource(R.string.water_drain_about), size = 15, color = Muted)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DrainControl("play", stringResource(R.string.water_drain_start), Modifier.weight(1f),
                enabled = available && !draining, primary = true, onClick = onStart)
            DrainControl("stop", stringResource(R.string.c30_drain_stop), Modifier.weight(1f),
                enabled = available && draining, primary = false, onClick = onStop)
        }
        if (!available) Caption(stringResource(R.string.c30_drain_unavailable), size = 14, color = Muted)
    }
}

@Composable
private fun DrainWave(phase: Float, active: Boolean) {
    val grid = Edge
    val wave = if (active) Slate else Muted
    Canvas(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 16.dp)) {
        for (i in 1..7) {
            val x = size.width * i / 8f
            drawLine(grid.copy(alpha = 0.5f), Offset(x, 0f), Offset(x, size.height), 1f)
        }
        for (i in 1..3) {
            val y = size.height * i / 4f
            drawLine(grid.copy(alpha = 0.5f), Offset(0f, y), Offset(size.width, y), 1f)
        }
        fun curve(shift: Float, amplitude: Float): Path = Path().apply {
            for (i in 0..160) {
                val t = i / 160f
                val envelope = kotlin.math.sin(Math.PI * t).toFloat()
                val y = size.height / 2f + if (active) {
                    kotlin.math.sin(t * 6f * Math.PI + phase + shift).toFloat() *
                        envelope * size.height * amplitude
                } else 0f
                val x = t * size.width
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
        }
        if (active) drawPath(curve(1.8f, 0.20f), wave.copy(alpha = 0.35f),
            style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(curve(0f, 0.34f), wave,
            style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun DrainControl(icon: String, label: String, modifier: Modifier, enabled: Boolean,
    primary: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val background = if (enabled && primary) Slate else Surface
    val foreground = if (!enabled) Muted else if (primary) Look.colors.onAccent else Ink
    Row(modifier.heightIn(min = 56.dp).clip(shape).background(background)
        .then(if (!primary) Modifier.border(1.dp, Edge, shape) else Modifier)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        ConsoleIcon(icon, Modifier.size(20.dp), foreground)
        Spacer(Modifier.width(6.dp))
        Caption(label, size = 15, color = foreground, weight = FontWeight.SemiBold, align = TextAlign.Center)
    }
}


private data class CreditRepo(val name: String, val url: String)

private val creditGroups = listOf(
    R.string.credit_foundation to listOf(
        CreditRepo("PairFree", "https://github.com/Omega-Destroyer/PairFree"),
    ),
    R.string.credit_code to listOf(
        CreditRepo("AndroidX", "https://github.com/androidx/androidx"),
        CreditRepo("Kotlin", "https://github.com/JetBrains/kotlin"),
        CreditRepo("Kotlin Coroutines", "https://github.com/Kotlin/kotlinx.coroutines"),
        CreditRepo("Kotlin Serialization", "https://github.com/Kotlin/kotlinx.serialization"),
        CreditRepo("Kotlin I/O", "https://github.com/Kotlin/kotlinx-io"),
        CreditRepo("OpenSCQ30", "https://github.com/Oppzippy/OpenSCQ30"),
        CreditRepo("GalaxyBudsClient", "https://github.com/timschneeb/GalaxyBudsClient"),
        CreditRepo("LibrePods", "https://github.com/kavishdevar/librepods"),
        CreditRepo("pbpctrl", "https://github.com/qzed/pbpctrl"),
        CreditRepo("hiddenapibypass", "https://github.com/LSPosed/AndroidHiddenApiBypass"),
        CreditRepo("FFmpeg", "https://github.com/ffmpeg/ffmpeg"),
        CreditRepo("BlueZ", "https://github.com/bluez/bluez"),
    ),
    R.string.credit_references to listOf(
        CreditRepo("LibreBuds", "https://github.com/librebuds/librebuds"),
        CreditRepo("HuaweiPods", "https://github.com/Nshpiter/HuaweiPods"),
        CreditRepo("OpenFreebuds", "https://github.com/melianmiko/OpenFreebuds"),
        CreditRepo("Gadgetbridge", "https://codeberg.org/Freeyourgadget/Gadgetbridge"),
        CreditRepo("bosectl", "https://github.com/aaronsb/bosectl"),
        CreditRepo("JblTray", "https://github.com/emperorbug46/JblTray"),
        CreditRepo("JBL-Headphones-App", "https://github.com/FajkPes/JBL-Headphones-App"),
        CreditRepo("MagicPodsCore", "https://github.com/steam3d/MagicPodsCore"),
        CreditRepo("nada", "https://github.com/chukfinley/nada"),
        CreditRepo("nadamas", "https://github.com/ezvk/nadamas"),
        CreditRepo("something-x", "https://github.com/SoaOaoS/something-x"),
        CreditRepo("OpenControl for Pixel Buds Pro 2", "https://github.com/tedsluis/opencontrolpixelbudspro2"),
        CreditRepo("OpenQCY-Desktop", "https://github.com/GiorgioRafael/OpenQCY-Desktop"),
        CreditRepo("Quicky", "https://github.com/hui1601/Quicky"),
    ),
    R.string.credit_fonts to listOf(
        CreditRepo("IBM Plex", "https://github.com/IBM/plex"),
        CreditRepo("Fredoka", "https://github.com/hafontia/Fredoka-One"),
        CreditRepo("Nunito", "https://github.com/googlefonts/nunito"),
    ),

)

@Composable
private fun AboutCredits() {
    val context = LocalContext.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    ConsoleCard(gap = 10.dp) {
        Caption(stringResource(R.string.credit_thanks), size = 22, weight = FontWeight.SemiBold)
        Caption(stringResource(R.string.credit_message), size = 15, color = Muted)
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clickable(role = Role.Button) { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically) {
            Caption(stringResource(if (expanded) R.string.credit_hide else R.string.credit_show),
                Modifier.weight(1f), size = 16, color = Slate, weight = FontWeight.Medium)
            ConsoleIcon(if (expanded) "up" else "down", Modifier.size(20.dp), Slate)
        }
    }
    if (!expanded) return
    creditGroups.forEach { (title, repos) ->
        ConsoleCard(gap = 6.dp) {
            Caption(stringResource(title), size = 18, weight = FontWeight.SemiBold)
            repos.forEach { repo ->
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    .clickable(role = Role.Button) {
                        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(repo.url)))
                    },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f)) {
                        Caption(repo.name, size = 16, weight = FontWeight.Medium)
                        Caption(repo.url.removePrefix("https://"), size = 13, color = Slate)
                    }
                    ConsoleIcon("chevron", Modifier.size(18.dp), Muted)
                }
            }
        }
    }
}
