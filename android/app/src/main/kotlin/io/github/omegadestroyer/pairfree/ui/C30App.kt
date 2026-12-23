package io.github.omegadestroyer.pairfree.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.Text as MText
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.omegadestroyer.pairfree.AppViewModel
import io.github.omegadestroyer.pairfree.brands.modelOf
import io.github.omegadestroyer.pairfree.hub
import io.github.omegadestroyer.pairfree.bluetooth.LinkStatus
import io.github.omegadestroyer.pairfree.bluetooth.Paired
import io.github.omegadestroyer.pairfree.protocol.Command
import io.github.omegadestroyer.pairfree.status.*
import kotlin.math.roundToInt

private val Surface = Color(0xffeef0f2)
private val CardColor = Color(0xfffafbfc)
private val Ink = Color(0xff202830)
private val Slate = Color(0xff71869a)
private val Muted = Color(0xff52606c)

@Composable
internal fun C30App(vm: AppViewModel, shown: Paired?, status: LinkStatus, permission: @Composable () -> Unit) {
    MaterialTheme(colorScheme = lightColorScheme(primary = Slate, secondary = Muted, background = Surface,
        surface = CardColor, onSurface = Ink, onPrimary = Color.White)) {
        C30AppContent(vm, shown, permission)
    }
}

@Composable
private fun C30AppContent(vm: AppViewModel, shown: Paired?, permission: @Composable () -> Unit) {
    val context = LocalContext.current
    val paired by vm.paired.collectAsStateWithLifecycle()
    val ui by context.hub.c30Repository.uiState.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableStateOf("home") }
    BackHandler(page != "home") { page = if (page == "diagnostics") "settings" else "home" }
    Column(Modifier.fillMaxSize().background(Surface)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            if (page != "home") TextButton(onClick = { page = if (page == "diagnostics") "settings" else "home" }) { MText("‹", color = Ink) }
            Column(Modifier.weight(1f)) {
                MText(when (page) { "home" -> "SoundBeats"; "settings" -> "SoundPEATS C30"; else -> "Diagnostics" },
                    color = Ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                if (page == "settings") MText(if (ui.isConnected) "Connected" + (ui.codec ?: "LDAC".takeIf { ui.ldacEnabled })?.let { " • $it" }.orEmpty() else "Disconnected", color = Muted)
            }
            if (page == "settings") TextButton(onClick = { page = "diagnostics" }) { MText("ⓘ", color = Ink) }
        }
        HorizontalDivider(color = Color(0xffd4d9dd))
        when (page) {
            "home" -> {
                val device = shown ?: paired.firstOrNull()
                if (!vm.hasPermission.collectAsStateWithLifecycle().value) permission()
                else Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Box(Modifier.fillMaxWidth().background(CardColor, RoundedCornerShape(20.dp)).clickable {
                        if (device != null && shown == null) vm.connect(device)
                        page = "settings"
                    }.padding(18.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            MText("SoundPEATS C30", color = Ink, fontWeight = FontWeight.SemiBold)
                            MText(if (ui.isConnected) "Connected" + (ui.codec ?: "LDAC".takeIf { ui.ldacEnabled })?.let { " • $it" }.orEmpty() else "Disconnected", color = Muted)
                            HeroBox(if (ui.isConnected) "OPEN" else "CLOSED", Modifier.fillMaxWidth().height(100.dp))
                        }
                    }
                    if (device == null) TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }) {
                        MText("Pair C30 in Bluetooth settings")
                    }
                }
            }
            "settings" -> C30Settings(vm, ui, shown ?: paired.firstOrNull(), onBack = { page = "home" })
            else -> DiagnosticsScreen(ui)
        }
    }
}

@Composable
private fun HeroBox(label: String, modifier: Modifier = Modifier) {
    Box(modifier.background(Color(0xffe1e5e9), RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
        MText(label, color = Muted, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun C30Card(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(CardColor, RoundedCornerShape(18.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MText(title, color = Ink, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
private fun C30Settings(vm: AppViewModel, ui: BudsUiState, device: Paired?, onBack: () -> Unit) {
    val context = LocalContext.current
    val scroll = rememberScrollState()
    val intro = remember { Animatable(0f) }
    LaunchedEffect(ui.isConnected, ui.visualState) {
        when {
            !ui.isConnected || ui.visualState == BudsVisualState.CLOSED -> intro.snapTo(0f)
            ui.visualState == BudsVisualState.CASE_OPEN_BUDS_IN -> intro.snapTo(0.5f)
            else -> intro.animateTo(1f, tween(1400, easing = FastOutSlowInEasing))
        }
    }
    val eq by vm.equalizer.state.collectAsStateWithLifecycle()
    val raw by vm.connection.state.collectAsStateWithLifecycle()
    LaunchedEffect(device?.address, raw.firmware?.code, ui.isConnected) {
        if (device != null && ui.isConnected) vm.openEqualizer(device, modelOf(device, raw))
    }
    val prompt by vm.statusPrompt.collectAsStateWithLifecycle()
    if (device != null) StatusPrompts(prompt, device.address, vm::statusPromptDone)
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Spacer(Modifier.height(2.dp))
        val shrink = (scroll.value / 420f).coerceIn(0f, 1f)
        Box(Modifier.fillMaxWidth().height(190.dp).graphicsLayer {
            scaleX = 1f - .45f * shrink
            scaleY = 1f - .45f * shrink
            translationY = -36.dp.toPx() * shrink
            alpha = 1f - shrink
        }, contentAlignment = Alignment.Center) {
            HeroBox("Animation Frame ${(intro.value * 60).roundToInt()}/60", Modifier.fillMaxWidth().height(140.dp).graphicsLayer {
                alpha = (1f - (intro.value - .8f).coerceIn(0f, .2f) * 5f).coerceIn(0f, 1f)
            })
            Row(Modifier.fillMaxWidth().graphicsLayer { alpha = ((intro.value - .8f) * 5f).coerceIn(0f, 1f) },
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((image, level) in listOf(C30MediaAssets.Image.LEFT to ui.leftBattery,
                    C30MediaAssets.Image.CASE_OPEN to ui.caseBattery, C30MediaAssets.Image.RIGHT to ui.rightBattery)) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        HeroBox(C30MediaAssets.slotLabel(image), Modifier.fillMaxWidth().height(110.dp))
                        Spacer(Modifier.height(8.dp))
                        Box(contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(progress = { (level ?: 0) / 100f }, modifier = Modifier.size(38.dp), color = Slate, strokeWidth = 3.dp)
                            MText(level?.let { "$it%" } ?: "—", color = Ink, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        C30Card("Noise Control") {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for ((label, mode) in listOf("ANC" to BudsAncMode.ANC, "Ambient" to BudsAncMode.AMBIENT, "Off" to BudsAncMode.OFF)) {
                    FilterChip(selected = ui.ancMode == mode, onClick = { context.hub.c30Repository.setMode(mode) },
                        label = { MText(label, style = MaterialTheme.typography.labelSmall) }, enabled = ui.isConnected)
                }
                FilterChip(selected = ui.gameMode == true, onClick = { vm.set(Command.GAME_MODE, if (ui.gameMode == true) 0 else 1) },
                    label = { MText("Game Mode", style = MaterialTheme.typography.labelSmall) }, enabled = ui.isConnected && ui.gameMode != null)
            }
            MText("Ambient Sound Volume", color = Ink)
            Slider(value = 0f, onValueChange = {}, enabled = false)
            MText("Unavailable on C30", color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        C30Card("Equalizer") {
            val current = eq
            if (current == null || current.setting.gains.isEmpty()) MText("Connect to load EQ", color = Muted)
            else {
                var selected by remember { mutableIntStateOf(0) }
                var menu by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick = { menu = true }) { MText(current.selected?.let { profileName(it) } ?: "Select preset") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        current.profiles.forEach { profile ->
                            DropdownMenuItem(text = { MText(profileName(profile)) }, onClick = { vm.equalizer.select(profile); menu = false })
                        }
                        if (current.target.hasCustom) DropdownMenuItem(text = { MText("Custom EQ") }, onClick = { vm.equalizer.startNew(); menu = false })
                    }
                }
                EqGraph(current, selected.coerceIn(current.setting.gains.indices), current.target.hasCustom,
                    { selected = it }, { band, gain -> vm.equalizer.setGain(band, gain) })
            }
        }
        C30Card("Connection") {
            for ((command, label, other) in listOf(Triple(Command.LDAC, "LDAC", Command.MULTIPOINT), Triple(Command.MULTIPOINT, "Multipoint", Command.LDAC))) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MText(label, Modifier.weight(1f), color = Ink)
                    Switch(checked = raw.switch(command) == true, enabled = ui.isConnected && raw.switch(command) != null,
                        onCheckedChange = { on ->
                            if (on && raw.switch(other) == true) vm.set(other, 0)
                            vm.set(command, if (on) 1 else 0)
                        })
                }
            }
            MText("Enabling multipoint disables LDAC. The earbuds may reconnect.", color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        NowPlaying()
        if (device != null) C30PopupSetup(device.address)
        TextButton(onClick = { vm.switchEarbuds(); onBack() }) { MText("Disconnect") }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun NowPlaying() {
    val track by C30MediaListener.track.collectAsStateWithLifecycle()
    val context = LocalContext.current
    C30Card("Now Playing") {
        val current = track
        if (current == null) TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) {
            MText("Enable media session access")
        } else {
            MText(current.title + if (current.artist.isNotEmpty()) " · " + current.artist else "", color = Ink)
            Row {
                TextButton(onClick = C30MediaListener::toggle) { MText(if (current.playing) "Pause" else "Play") }
                TextButton(onClick = C30MediaListener::next) { MText("Next") }
            }
        }
    }
}

@Composable
private fun DiagnosticsScreen(ui: BudsUiState) {
    val lines by C30Diagnostics.lines.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val summary = "Connected: ${ui.isConnected} | L: ${ui.leftBattery} | Case: ${ui.caseBattery} | R: ${ui.rightBattery}\nCharging/in-case: unavailable"
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MText(summary, color = Ink)
        Button(onClick = { clipboard.setText(AnnotatedString(summary + "\n" + lines.joinToString("\n"))) }) { MText("Copy Log") }
        val scroll = rememberScrollState()
        LaunchedEffect(lines.size, lines.lastOrNull()) { scroll.scrollTo(scroll.maxValue) }
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            lines.forEach { MText(it, color = Muted, style = MaterialTheme.typography.bodySmall) }
        }
    }
}
