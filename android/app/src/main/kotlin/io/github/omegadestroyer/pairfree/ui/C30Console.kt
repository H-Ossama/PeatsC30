package io.github.omegadestroyer.pairfree.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.drawscope.Stroke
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
private fun Caption(text: String, modifier: Modifier = Modifier, size: Int = 14, color: Color = Ink, weight: FontWeight = FontWeight.Normal, align: TextAlign = TextAlign.Unspecified) {
    BasicText(text, modifier, style = TextStyle(color = color, fontSize = size.sp, fontWeight = weight, textAlign = align, lineHeight = (size * 1.3).sp))
}

/** Small, consistent line icons used by the console navigation and noise controls. */
@Composable
private fun ConsoleIcon(name: String, modifier: Modifier = Modifier, color: Color = Ink) {
    Canvas(modifier.size(24.dp)) {
        val u = size.width / 24f
        val p = { x: Float, y: Float -> Offset(x * u, y * u) }
        val line = { x: Float, y: Float, a: Float, b: Float -> drawLine(color, p(x,y), p(a,b), 1.7f*u, StrokeCap.Round) }
        val circle = { x: Float, y: Float, r: Float -> drawCircle(color, r*u, p(x,y), style = Stroke(1.6f*u)) }
        val path = { points: List<Pair<Float,Float>> ->
            val path = Path().apply {
                moveTo(points[0].first*u, points[0].second*u)
                points.drop(1).forEach { lineTo(it.first*u, it.second*u) }
            }
            drawPath(path, color, style = Stroke(1.7f*u, cap = StrokeCap.Round))
        }
        when (name) {
            "menu" -> { line(3f,6f,21f,6f); line(3f,12f,21f,12f); line(3f,18f,21f,18f) }
            "back" -> { path(listOf(12f to 5f, 5f to 12f, 12f to 19f)); line(5f,12f,21f,12f) }
            "settings" -> {
                circle(12f,12f,5f); circle(12f,12f,2f)
                for (i in 0..7) {
                    val a = i * Math.PI / 4
                    val x = kotlin.math.cos(a).toFloat(); val y = kotlin.math.sin(a).toFloat()
                    line(12f+6*x,12f+6*y,12f+9*x,12f+9*y)
                }
            }
            "bluetooth" -> { path(listOf(7f to 7f, 17f to 17f, 12f to 22f, 12f to 2f, 17f to 7f, 7f to 17f)) }
            "anc" -> { for ((x,h) in listOf(4f to 6f, 8f to 12f, 12f to 18f, 16f to 12f, 20f to 6f)) line(x,12f-h/2,x,12f+h/2) }
            "ambient" -> { circle(12f,8f,3.5f); path(listOf(5f to 20f, 6f to 16f, 10f to 14f, 14f to 14f, 18f to 16f, 19f to 20f)) }
            "off" -> { circle(12f,12f,8f); line(4f,4f,20f,20f) }
            "game" -> { path(listOf(4f to 18f, 6f to 8f, 9f to 6f, 15f to 6f, 18f to 8f, 20f to 18f, 17f to 19f, 14f to 16f, 10f to 16f, 7f to 19f, 4f to 18f)); line(8f,10f,8f,14f); line(6f,12f,10f,12f); circle(16f,11f,1f) }
            "battery" -> { drawRect(color, p(3f,7f), Size(16*u,10*u), style = Stroke(1.6f*u)); line(21f,10f,21f,14f) }
            "play" -> path(listOf(8f to 5f, 19f to 12f, 8f to 19f, 8f to 5f))
            "pause" -> { line(8f,5f,8f,19f); line(16f,5f,16f,19f) }
            "next" -> { path(listOf(5f to 5f, 16f to 12f, 5f to 19f, 5f to 5f)); line(19f,5f,19f,19f) }
            "minus" -> line(6f,12f,18f,12f)
            "plus" -> { line(6f,12f,18f,12f); line(12f,6f,12f,18f) }
            "chevron" -> path(listOf(9f to 5f, 16f to 12f, 9f to 19f))
        }
    }
}

@Composable
private fun IconAction(icon: String, description: String, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).semantics { contentDescription = description }.clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        ConsoleIcon(icon)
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
    BackHandler(page != ConsolePage.DASHBOARD && page != ConsolePage.MENU) { back() }
    Column(Modifier.fillMaxSize().background(Paper)) {
        Row(Modifier.fillMaxWidth().height(68.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            val dashboard = page == ConsolePage.DASHBOARD || page == ConsolePage.MENU
            if (dashboard) IconAction("menu", stringResource(R.string.c30_open_menu)) { page = ConsolePage.MENU }
            else IconAction("back", stringResource(R.string.c30_back)) { back() }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Caption(when (page) {
                    ConsolePage.DASHBOARD -> "SOUNDPEATS C30"
                    ConsolePage.MENU -> "SOUNDPEATS C30"
                    ConsolePage.SETTINGS -> stringResource(R.string.c30_settings)
                    ConsolePage.QUICK -> stringResource(R.string.c30_quick)
                    ConsolePage.SOUND -> stringResource(R.string.c30_sound)
                    ConsolePage.CONTROLS -> stringResource(R.string.c30_controls)
                    ConsolePage.DEVICE -> stringResource(R.string.c30_device_settings)
                    ConsolePage.SETUP -> stringResource(R.string.c30_connect_earbuds)
                }, size = 20, weight = FontWeight.SemiBold)
                if (dashboard) Caption(
                    if (live) listOfNotNull(stringResource(R.string.c30_connected), buds.codec).joinToString(" • ") else stringResource(R.string.c30_disconnected),
                    size = 13, color = Muted
                )
            }
            if (dashboard) {
                IconAction("settings", stringResource(R.string.c30_settings)) { page = ConsolePage.SETTINGS }
                IconAction("bluetooth", stringResource(R.string.c30_bluetooth_settings)) { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
            } else Spacer(Modifier.width(48.dp))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Edge))
        when (page) {
            ConsolePage.DASHBOARD, ConsolePage.MENU -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                C30Hero(buds.leftBattery, buds.caseBattery, buds.rightBattery)
                if (device == null) {
                    ConsoleCard {
                        Caption(stringResource(R.string.c30_connect_title), size = 18, weight = FontWeight.SemiBold)
                        Caption(stringResource(R.string.c30_connect_hint), color = Muted)
                        ConsoleRow(stringResource(R.string.c30_choose)) { page = ConsolePage.SETUP }
                    }
                } else {
                    ConsoleCard {
                        Caption(stringResource(R.string.c30_noise), size = 18, weight = FontWeight.SemiBold)
                        Caption(if (live) stringResource(R.string.c30_active_noise) else stringResource(R.string.c30_connect_settings), color = Muted)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                Triple(stringResource(R.string.c30_anc), "anc", buds.ancMode == BudsAncMode.ANC),
                                Triple(stringResource(R.string.c30_ambient), "ambient", buds.ancMode == BudsAncMode.AMBIENT),
                                Triple(stringResource(R.string.c30_off), "off", buds.ancMode == BudsAncMode.OFF),
                                Triple(stringResource(R.string.c30_game), "game", buds.gameMode == true)
                            ).forEachIndexed { index, (label, icon, selected) ->
                                val enabled = live && (index != 3 || state.supports(Command.GAME_MODE))
                                Column(
                                    Modifier.weight(1f).height(72.dp)
                                        .background(if (selected) Slate else Surface, RoundedCornerShape(10.dp))
                                        .border(1.dp, if (selected) Slate else Edge, RoundedCornerShape(10.dp))
                                        .clickable(enabled = enabled, role = Role.Button) {
                                            when (index) {
                                                0 -> vm.set(Command.ANC_MODE, 1)
                                                1 -> vm.set(Command.ANC_MODE, 2)
                                                2 -> vm.set(Command.ANC_MODE, 0)
                                                3 -> vm.set(Command.GAME_MODE, if (selected) 0 else 1)
                                            }
                                        },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    ConsoleIcon(icon, color = if (selected) Look.colors.onAccent else if (enabled) Muted else Edge)
                                    Spacer(Modifier.height(4.dp))
                                    Caption(label, size = 12, color = if (selected) Look.colors.onAccent else Ink, align = TextAlign.Center)
                                }
                            }
                        }
                        val levels = state.levels(Command.TRANSPARENCY_LEVEL)
                        if (buds.ancMode == BudsAncMode.AMBIENT && levels.isNotEmpty()) {
                            ConsoleLevel(levels.indexOfFirst { it.active }.coerceAtLeast(0), levels.size, live) { index ->
                                vm.set(Command.TRANSPARENCY_LEVEL, levels[index].code)
                            }
                        }
                    }
                    ConsoleCard {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Caption(stringResource(R.string.c30_equalizer), Modifier.weight(1f), 18, Ink, FontWeight.SemiBold)
                            if (eq != null) ConsoleChoice(stringResource(R.string.c30_custom_eq), false, true) { page = ConsolePage.SOUND }
                        }
                        val equalizer = eq
                        if (equalizer != null) {
                            ConsoleRow(currentProfileName(equalizer)) { presets = !presets }
                            ConsoleCurve(equalizer)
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
                    if (state.supports(Command.MULTIPOINT) || state.supports(Command.LDAC)) {
                        ConsoleCard {
                            Caption(stringResource(R.string.c30_connections), size = 18, weight = FontWeight.SemiBold)
                            if (state.supports(Command.MULTIPOINT)) {
                                val on = state.switch(Command.MULTIPOINT) == true
                                ConsoleToggle(stringResource(R.string.c30_multipoint), on, live) {
                                    if (!on && state.switch(Command.LDAC) == true) vm.set(Command.LDAC, 0)
                                    vm.set(Command.MULTIPOINT, if (on) 0 else 1)
                                }
                            }
                            Caption(stringResource(R.string.c30_multipoint_note), color = Muted, size = 13)
                            if (state.supports(Command.LDAC)) {
                                val on = state.switch(Command.LDAC) == true
                                ConsoleToggle(stringResource(R.string.c30_ldac), on, live) {
                                    if (!on) {
                                        if (state.switch(Command.MULTIPOINT) == true) vm.set(Command.MULTIPOINT, 0)
                                        ldacDialog = true
                                    }
                                    vm.set(Command.LDAC, if (on) 0 else 1)
                                }
                            }
                        }
                    }
                    ConsoleCard {
                        Caption(stringResource(R.string.c30_more), size = 18, weight = FontWeight.SemiBold)
                        ConsoleRow(stringResource(R.string.c30_touch)) { page = ConsolePage.CONTROLS }
                        ConsoleRow(stringResource(R.string.c30_device_settings)) { page = ConsolePage.DEVICE }
                    }
                }
                MediaCard { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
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
private fun ConsoleCard(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(Surface, RoundedCornerShape(16.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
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
private fun ConsoleChoice(label: String, selected: Boolean, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.background(if (selected) Slate else Soft, RoundedCornerShape(8.dp))
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center) {
        Caption(label, size = 13, color = if (selected) Look.colors.onAccent else Ink, weight = FontWeight.Medium)
    }
}

@Composable
private fun ConsoleToggle(label: String, on: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = on, enabled = enabled, role = Role.Switch) { onClick() },
        verticalAlignment = Alignment.CenterVertically) {
        Caption(label, Modifier.weight(1f), weight = FontWeight.Medium)
        Box(Modifier.size(46.dp, 26.dp).background(if (on) Slate else Edge, RoundedCornerShape(16.dp)).padding(3.dp)) {
            Box(Modifier.align(if (on) Alignment.CenterEnd else Alignment.CenterStart).size(20.dp).background(Color.White, RoundedCornerShape(12.dp)))
        }
    }
}

@Composable
private fun ConsoleLevel(active: Int, count: Int, enabled: Boolean, onChange: (Int) -> Unit) {
    var preview by remember(active, count) { mutableFloatStateOf(active.toFloat()) }
    val accent = Slate
    val edge = Edge
    val label = stringResource(R.string.c30_ambient_level)
    val index = { x: Float, width: Int ->
        ((x / width.coerceAtLeast(1)) * (count - 1)).roundToInt().coerceIn(0, count - 1)
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Caption(label, Modifier.weight(1f), 15, Ink, FontWeight.SemiBold)
        Caption((preview.roundToInt() + 1).toString() + " / " + count, color = Muted)
    }
    if (count > 1) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(48.dp)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(preview, 0f..(count - 1).toFloat(), (count - 2).coerceAtLeast(0))
                if (enabled) setProgress { value ->
                    val next = value.roundToInt().coerceIn(0, count - 1)
                    preview = next.toFloat()
                    onChange(next)
                    true
                }
            }
            .pointerInput(count, enabled) {
                if (enabled) detectTapGestures { offset ->
                    val next = index(offset.x, size.width)
                    preview = next.toFloat()
                    onChange(next)
                }
            }
            .pointerInput(count, enabled) {
                if (enabled) detectHorizontalDragGestures(
                    onDragEnd = { onChange(preview.roundToInt()) },
                    onDragCancel = { preview = active.toFloat() }
                ) { change, _ ->
                    preview = index(change.position.x, size.width).toFloat()
                    change.consume()
                }
            }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val y = size.height / 2
                val x = size.width * preview / (count - 1)
                drawLine(edge, Offset(0f, y), Offset(size.width, y), 4.dp.toPx(), StrokeCap.Round)
                drawLine(accent, Offset(0f, y), Offset(x, y), 4.dp.toPx(), StrokeCap.Round)
                drawCircle(accent, 8.dp.toPx(), Offset(x, y))
            }
        }
        if (enabled) {
            IconAction("minus", stringResource(R.string.c30_decrease)) { onChange((preview.roundToInt() - 1).coerceAtLeast(0)) }
            IconAction("plus", stringResource(R.string.c30_increase)) { onChange((preview.roundToInt() + 1).coerceAtMost(count - 1)) }
        }
    }
}

@Composable
private fun C30Hero(left: Int?, case: Int?, right: Int?) {
    Column(Modifier.fillMaxWidth().border(1.dp, Edge, RoundedCornerShape(16.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            C30MediaAssets.ConsolePlaceholder(C30MediaAssets.Image.LEFT, Modifier.weight(1f).height(104.dp))
            C30MediaAssets.ConsolePlaceholder(C30MediaAssets.Image.CASE_OPEN, Modifier.weight(1.45f).height(124.dp))
            C30MediaAssets.ConsolePlaceholder(C30MediaAssets.Image.RIGHT, Modifier.weight(1f).height(104.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            listOf("L" to left, "Case" to case, "R" to right).forEach { (label, value) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    val edge = Edge
                    val accent = Slate
                    Canvas(Modifier.size(17.dp)) {
                        val stroke = 2.dp.toPx()
                        drawCircle(edge, (size.width - stroke) / 2, style = Stroke(stroke)
                        )
                        if (value != null) drawArc(accent, -90f, value.coerceIn(0, 100) * 3.6f, false,
                            topLeft = Offset(stroke / 2, stroke / 2),
                            size = Size(size.width - stroke, size.height - stroke), style = Stroke(stroke, cap = StrokeCap.Round))
                    }
                    Caption(label + " · " + (value?.let { it.toString() + "%" } ?: "—"), size = 14, color = Muted, weight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun MediaCard(onEnable: () -> Unit) {
    val media by C30MediaListener.state.collectAsStateWithLifecycle()
    ConsoleCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Caption(media.title ?: stringResource(R.string.c30_media), size = 16, weight = FontWeight.SemiBold)
                Caption(media.artist ?: if (media.available) stringResource(R.string.c30_active_media) else if (media.accessGranted) stringResource(R.string.c30_no_media) else stringResource(R.string.c30_media_access_note),
                    size = 13, color = Muted)
            }
            if (media.available) {
                IconAction(if (media.playing) "pause" else "play", if (media.playing) stringResource(R.string.c30_pause) else stringResource(R.string.c30_play)) { C30MediaListener.playPause() }
                IconAction("next", stringResource(R.string.c30_next)) { C30MediaListener.next() }
            }
        }
        if (!media.accessGranted) ConsoleRow(stringResource(R.string.c30_enable_media)) { onEnable() }
    }
}

@Composable
private fun ConsoleCurve(eq: io.github.omegadestroyer.pairfree.eq.EqState) {
    val gains = eq.curve
    val soft = Soft
    val edge = Edge
    val accent = Slate
    val surface = Surface
    Canvas(Modifier.fillMaxWidth().height(96.dp).background(soft.copy(alpha = 0.45f), RoundedCornerShape(8.dp))) {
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
            drawPath(path, accent, style = Stroke(2.dp.toPx()))
            gains.indices.forEach { i ->
                drawCircle(surface, 3.dp.toPx(), point(i))
                drawCircle(accent, 3.dp.toPx(), point(i), style = Stroke(1.5.dp.toPx()))
            }
        }
    }
}
