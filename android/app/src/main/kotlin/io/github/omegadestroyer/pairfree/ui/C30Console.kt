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

private enum class ConsolePage { DASHBOARD, MENU, SETTINGS, QUICK, SOUND, CONTROLS, DEVICE, SETUP, ABOUT }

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
            "sound" -> "M3 10 V14 M7 6 V18 M12 3 V21 M17 6 V18 M21 10 V14"
            "touch" -> "M9 12 V5 A3 3 0 0 1 15 5 V11 L18 10 Q22 10 21 15 L19 20 H10 L4 14 Q2 11 5 10 Z"
            "device" -> "M6 3 H18 Q20 3 20 5 V19 Q20 21 18 21 H6 Q4 21 4 19 V5 Q4 3 6 3 Z M9 17 H15"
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
internal fun C30Console(vm: AppViewModel, device: Paired?, status: LinkStatus, localSleep: LocalSleepSelection, setup: @Composable () -> Unit) {
    var page by rememberSaveable { mutableStateOf(ConsolePage.DASHBOARD) }
    var menuFrom by rememberSaveable { mutableStateOf(ConsolePage.DASHBOARD) }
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
    var ldacDialog by rememberSaveable { mutableStateOf(false) }
    if (ldacDialog) LdacPhoneDialog { ldacDialog = false }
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
    BackHandler(page != ConsolePage.DASHBOARD && page != ConsolePage.MENU) { back() }
    Column(Modifier.fillMaxSize().background(Paper).pointerInput(page) {
        if (page != ConsolePage.MENU) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (down.position.x < 32.dp.toPx()) {
                    var distance = 0f
                    val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                        distance += over
                        change.consume()
                    }
                    if (drag != null) {
                        horizontalDrag(drag.id) { change ->
                            distance += change.positionChange().x
                            change.consume()
                        }
                        if (distance > 48.dp.toPx()) {
                            menuFrom = page
                            page = ConsolePage.MENU
                        }
                    }
                }
            }
        }
    }) {
        val dashboard = page == ConsolePage.DASHBOARD || page == ConsolePage.MENU
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconAction("menu", stringResource(R.string.c30_open_menu)) {
                menuFrom = page
                page = ConsolePage.MENU
            }
            Spacer(Modifier.width(8.dp))
            Caption(when (page) {
                ConsolePage.DASHBOARD, ConsolePage.MENU -> "SOUNDPEATS C30"
                ConsolePage.SETTINGS -> stringResource(R.string.c30_settings)
                ConsolePage.QUICK -> stringResource(R.string.c30_quick)
                ConsolePage.SOUND -> stringResource(R.string.c30_sound)
                ConsolePage.CONTROLS -> stringResource(R.string.c30_controls)
                ConsolePage.DEVICE -> stringResource(R.string.c30_device_settings)
                ConsolePage.SETUP -> stringResource(R.string.c30_connect_earbuds)
                ConsolePage.ABOUT -> "About"
            }, Modifier.weight(1f), size = 22, weight = FontWeight.SemiBold, maxLines = 1)
            if (dashboard) IconAction("bluetooth", stringResource(R.string.c30_bluetooth_settings)) {
                context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            }
        }
        when (page) {
            ConsolePage.DASHBOARD, ConsolePage.MENU -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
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
                        onLevel = { vm.set(Command.TRANSPARENCY_LEVEL, it) }
                    )
                    MediaCard(onEnable = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) })
                    ConsoleCard(gap = 2.dp) {
                        DashboardRow("sound", stringResource(R.string.c30_sound_eq), eq?.let { currentProfileName(it) }) { page = ConsolePage.SOUND }
                        DashboardRow("touch", stringResource(R.string.c30_touch)) { page = ConsolePage.CONTROLS }
                        DashboardRow("device", stringResource(R.string.c30_device_settings)) { page = ConsolePage.DEVICE }
                    }
                    if (state.supports(Command.MULTIPOINT) || state.supports(Command.LDAC)) {
                        ConsoleCard(gap = 4.dp) {
                            if (state.supports(Command.MULTIPOINT)) {
                                val on = state.switch(Command.MULTIPOINT) == true
                                ConsoleToggle(stringResource(R.string.c30_multipoint), on, live) {
                                    if (!on && state.switch(Command.LDAC) == true) vm.set(Command.LDAC, 0)
                                    vm.set(Command.MULTIPOINT, if (on) 0 else 1)
                                }
                                Caption(stringResource(R.string.c30_multipoint_note), color = Muted, size = 13)
                            } else ConsoleToggle(stringResource(R.string.c30_ldac), state.switch(Command.LDAC) == true, live, toggleLdac)
                        }
                    }
                }
            }
            ConsolePage.SETTINGS -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val media by C30MediaListener.state.collectAsStateWithLifecycle()
                var overlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
                androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                    overlay = Settings.canDrawOverlays(context)
                }
                ConsoleCard {
                    Caption(stringResource(R.string.c30_preferences), size = 20, weight = FontWeight.SemiBold)
                    LanguageButton(Modifier.fillMaxWidth())
                    LookButton(Modifier.fillMaxWidth())
                }
                ConsoleCard {
                    Caption("Permissions", size = 20, weight = FontWeight.SemiBold)
                    DashboardRow("music", stringResource(R.string.c30_enable_media),
                        if (media.accessGranted) "Enabled" else "Disabled") {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }
                }
                ConsoleCard {
                    Caption("Mini window", size = 20, weight = FontWeight.SemiBold)
                    DashboardRow("device", "Display over other apps", if (overlay) "Enabled" else "Disabled") {
                        context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            android.net.Uri.parse("package:" + context.packageName)))
                    }
                    ConsoleRow("Test mini window") {
                        context.startActivity(Intent(context, io.github.omegadestroyer.pairfree.status.C30PopupActivity::class.java)
                            .putExtra("preview", true))
                    }
                }
            }
            ConsolePage.ABOUT -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ConsoleCard {
                    Caption("Peats C30", size = 24, weight = FontWeight.SemiBold)
                    Caption("Version 0.5.3 Beta", color = Muted)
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
    if (page == ConsolePage.MENU) {
        ConsoleDrawer(live = live, onDismiss = { page = menuFrom }) {
            DrawerItem("device", stringResource(R.string.c30_dashboard), selected = menuFrom == ConsolePage.DASHBOARD) { back() }
            if (device != null) {
                DrawerItem("sound", stringResource(R.string.c30_sound_eq)) { page = ConsolePage.SOUND }
                DrawerItem("touch", stringResource(R.string.c30_touch)) { page = ConsolePage.CONTROLS }
                DrawerItem("device", stringResource(R.string.c30_device_settings)) { page = ConsolePage.DEVICE }
            }
            DrawerItem("bluetooth", stringResource(R.string.c30_choose_paired)) { chooseEarbuds() }
            DrawerItem("settings", stringResource(R.string.c30_app_settings)) { page = ConsolePage.SETTINGS }
            DrawerItem("info", "About") { page = ConsolePage.ABOUT }
        }
    }
}

@Composable
private fun ConsoleDrawer(live: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.38f)).clickable(onClick = onDismiss)) {
            val shape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)
            Column(
                Modifier.fillMaxHeight().fillMaxWidth(0.86f).clip(shape).background(Paper)
                    .pointerInput(onDismiss) {
                        var distance = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { distance = 0f },
                            onDragEnd = { if (distance < -48.dp.toPx()) onDismiss() },
                        ) { _, amount -> distance += amount }
                    }.pointerInput(Unit) { detectTapGestures { } }.verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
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
        }
    }
}

@Composable
private fun DrawerItem(icon: String, label: String, selected: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(18.dp))
        .background(if (selected) Soft else Color.Transparent)
        .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        ConsoleIcon(icon, Modifier.size(22.dp), if (selected) Slate else Muted)
        Caption(label, Modifier.weight(1f), size = 16, color = if (selected) Slate else Ink,
            weight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
    }
}

@Composable
private fun NoiseCard(
    state: EarbudState, mode: BudsAncMode, gameMode: Boolean?, live: Boolean,
    onNoise: (Int) -> Unit, onGame: (Boolean) -> Unit, onLevel: (Int) -> Unit,
) {
    ConsoleCard {
        Caption(stringResource(R.string.c30_noise), size = 18, weight = FontWeight.SemiBold)
        val options = listOf(
            Triple(stringResource(R.string.c30_off), "off", mode == BudsAncMode.OFF),
            Triple(stringResource(R.string.c30_ambient), "ambient", mode == BudsAncMode.AMBIENT),
            Triple(stringResource(R.string.c30_anc), "anc", mode == BudsAncMode.ANC),
        )
        Box(Modifier.fillMaxWidth()) {
            Box(Modifier.align(Alignment.TopCenter).padding(horizontal = 40.dp).offset(y = 23.dp)
                .fillMaxWidth().height(2.dp).background(Edge))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                options.forEachIndexed { index, (label, icon, selected) ->
                    Column(Modifier.weight(1f).heightIn(min = 80.dp)
                        .clickable(enabled = live && state.supports(Command.ANC_MODE), role = Role.Button) {
                            onNoise(listOf(0, 2, 1)[index])
                        }.semantics { contentDescription = label },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(48.dp).clip(RoundedCornerShape(24.dp))
                            .background(if (selected) Slate else Soft), contentAlignment = Alignment.Center) {
                            ConsoleIcon(icon, Modifier.size(24.dp), if (selected) Look.colors.onAccent else Muted)
                        }
                        Caption(label, size = 13, color = if (selected) Slate else Ink,
                            weight = if (selected) FontWeight.SemiBold else FontWeight.Normal, align = TextAlign.Center)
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
    val shape = RoundedCornerShape(28.dp)
    Column(Modifier.fillMaxWidth().background(Surface, shape).padding(20.dp),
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
    val edge = Edge
    val accent = Color(0xFF249B55)
    Box(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(top = 82.dp)
            .background(Surface, RoundedCornerShape(28.dp))
            .padding(start = 20.dp, end = 20.dp, top = 64.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Caption("SOUNDPEATS C30", size = 21, weight = FontWeight.SemiBold, align = TextAlign.Center)
            Caption(stringResource(if (live) R.string.c30_connected else R.string.c30_disconnected),
                size = 14, color = Muted)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf("L" to left, stringResource(R.string.c30_case) to case, "R" to right).forEach { (label, value) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.width(40.dp).height(3.dp).background(edge, RoundedCornerShape(2.dp))) {
                            if (value != null) Box(Modifier.fillMaxWidth(value.coerceIn(0, 100) / 100f)
                                .height(3.dp).background(accent, RoundedCornerShape(2.dp)))
                        }
                        Caption(label + " " + (value?.let { "$it%" } ?: "—"), size = 14, weight = FontWeight.Medium)
                    }
                }
            }
        }
        Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            C30MediaAssets.Artwork(C30MediaAssets.Image.LEFT, Modifier.weight(1f).height(145.dp))
            C30MediaAssets.Artwork(C30MediaAssets.Image.CASE_OPEN, Modifier.weight(1.5f).height(145.dp))
            C30MediaAssets.Artwork(C30MediaAssets.Image.RIGHT, Modifier.weight(1f).height(145.dp))
        }
    }
}

@Composable
private fun MediaCard(onEnable: () -> Unit) {
    val media by C30MediaListener.state.collectAsStateWithLifecycle()
    val shape = RoundedCornerShape(28.dp)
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
