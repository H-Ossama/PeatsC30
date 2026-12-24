package io.github.omegadestroyer.pairfree.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.omegadestroyer.pairfree.*
import io.github.omegadestroyer.pairfree.ui.theme.Look
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private fun duration(seconds: Long): String {
    val minutes = seconds / 60
    return if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m"
}

private fun shortDate(date: LocalDate) = date.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
private val modeColors @Composable get() = listOf(Look.colors.accent, Color(0xFF219889), Color(0xFFBD8435), Look.colors.outline)

@Composable
internal fun UsageScreen() {
    val days by LocalContext.current.hub.usage.days.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    var weeksBack by rememberSaveable { mutableIntStateOf(0) }
    var selected by rememberSaveable { mutableIntStateOf(today.dayOfWeek.value - 1) }
    var metric by rememberSaveable { mutableIntStateOf(0) }
    val monday = thisMonday.minusWeeks(weeksBack.toLong())
    val week = (0..6).map { offset ->
        val date = monday.plusDays(offset.toLong()).toString()
        days.firstOrNull { it.date == date } ?: UsageDay(date)
    }
    val day = week[selected.coerceIn(week.indices)]
    val connected = week.sumOf { it.connectedSeconds }
    val volumeSeconds = week.sumOf { it.volumeSeconds }
    val average = if (volumeSeconds > 0) (week.sumOf { it.volumeWeight } / volumeSeconds).toInt() else null
    val modeTotals = listOf(week.sumOf { it.ancSeconds }, week.sumOf { it.ambientSeconds }, week.sumOf { it.offSeconds })
    val unknown = (connected - modeTotals.sum()).coerceAtLeast(0)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Panel {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Listening activity", style = Look.type.title)
                    Text("${shortDate(monday)} – ${shortDate(monday.plusDays(6))}", style = Look.type.small, color = Look.colors.secondaryText)
                }
                WeekArrow("‹", "Previous week", true) { weeksBack++; selected = 0 }
                WeekArrow("›", "Next week", weeksBack > 0) { weeksBack--; selected = 0 }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Metric("Connected", duration(connected))
                Metric("Avg. volume", average?.let { "$it%" } ?: "—")
                Metric("Sessions", week.sumOf { it.sessions }.toString())
            }
        }
        Panel {
            Text("Daily activity", style = Look.type.heading)
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Look.colors.raised).padding(3.dp)) {
                listOf("Time", "Volume", "Modes").forEachIndexed { index, label ->
                    Box(Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(11.dp))
                        .background(if (metric == index) Look.colors.panel else Color.Transparent)
                        .clickable(role = Role.Button) { metric = index }, contentAlignment = Alignment.Center) {
                        Text(label, color = if (metric == index) Look.colors.accent else Look.colors.secondaryText)
                    }
                }
            }
            val value = when (metric) {
                0 -> duration(day.connectedSeconds)
                1 -> day.averageVolume?.let { "$it%" } ?: "No volume data"
                else -> duration(day.ancSeconds + day.ambientSeconds + day.offSeconds) + " reported"
            }
            Text("${shortDate(LocalDate.parse(day.date))} · $value", style = Look.type.heading)
            val maximum = when (metric) {
                0 -> week.maxOf { it.connectedSeconds }.coerceAtLeast(1).toFloat()
                1 -> 100f
                else -> week.maxOf { it.connectedSeconds }.coerceAtLeast(1).toFloat()
            }
            Box(Modifier.fillMaxWidth().height(158.dp)) {
                if (metric == 1) {
                    val lineColor = Look.colors.accent
                    Canvas(Modifier.fillMaxSize()) {
                        val gap = 4.dp.toPx()
                        val column = (size.width - gap * 6) / 7
                        val bottom = size.height - 27.dp.toPx()
                        fun point(index: Int): Offset {
                            val value = week[index].averageVolume ?: 0
                            return Offset(column / 2 + index * (column + gap), bottom * (1f - value / 100f))
                        }
                        for (index in 0..6) {
                            if (week[index].averageVolume != null) {
                                if (index > 0 && week[index - 1].averageVolume != null)
                                    drawLine(lineColor, point(index - 1), point(index), 2.dp.toPx())
                                drawCircle(lineColor, if (index == selected) 5.dp.toPx() else 3.dp.toPx(), point(index))
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEachIndexed { index, entry ->
                    val date = LocalDate.parse(entry.date)
                    val amount = when (metric) {
                        0 -> entry.connectedSeconds.toFloat()
                        1 -> entry.averageVolume?.toFloat() ?: 0f
                        else -> entry.connectedSeconds.toFloat()
                    }
                    val detail = when (metric) {
                        0 -> duration(entry.connectedSeconds)
                        1 -> entry.averageVolume?.let { "$it%" } ?: "No volume data"
                        else -> "ANC ${duration(entry.ancSeconds)}, ambient ${duration(entry.ambientSeconds)}, off ${duration(entry.offSeconds)}"
                    }
                    ChartColumn(Modifier.weight(1f), date, amount / maximum, entry, metric, selected == index, detail) { selected = index }
                }
            }
            }
            Text("Tap or hold a day to see its value.", style = Look.type.small, color = Look.colors.secondaryText)
            if (metric == 2) ModeLegend(modeColors)
        }
        Panel {
            Text("Listening modes", style = Look.type.heading)
            Text("Time in each reported mode this week", style = Look.type.small, color = Look.colors.secondaryText)
            val values = modeTotals + unknown
            val colors = modeColors
            Row(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(8.dp)).background(Look.colors.raised)) {
                if (connected > 0) values.forEachIndexed { index, seconds ->
                    if (seconds > 0) Box(Modifier.fillMaxHeight().weight(seconds.toFloat()).background(colors[index]))
                }
            }
            listOf("ANC", "Ambient", "Off", "Unreported").forEachIndexed { index, label ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(colors[index]))
                    Spacer(Modifier.width(10.dp))
                    Text(label, Modifier.weight(1f), style = Look.type.body)
                    Text(duration(values[index]), style = Look.type.small, color = Look.colors.secondaryText)
                }
            }
        }
        Panel {
            Text(LocalDate.parse(day.date).format(DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)), style = Look.type.heading)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Metric("Connected", duration(day.connectedSeconds))
                Metric("Playing", duration(day.playingSeconds))
                Metric("Volume", day.averageVolume?.let { "$it%" } ?: "—")
            }
            Text("${day.sessions} sessions · Peak volume ${if (day.volumeSeconds > 0) "${day.peakVolume}%" else "—"}",
                style = Look.type.small, color = Look.colors.secondaryText)
            Text("ANC ${duration(day.ancSeconds)} · Ambient ${duration(day.ambientSeconds)} · Off ${duration(day.offSeconds)}",
                style = Look.type.small, color = Look.colors.secondaryText)
        }
        WeekendPanel(days)
        Text("Estimates sampled every 30 seconds while Peats C30 is running. Playing time uses Android's music activity signal. Volume is the phone's media setting, not sound pressure. Mode time is recorded when the earbuds report it.",
            style = Look.type.small, color = Look.colors.secondaryText)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChartColumn(modifier: Modifier, date: LocalDate, fraction: Float, day: UsageDay, metric: Int, selected: Boolean, detail: String, select: () -> Unit) {
    val colors = modeColors
    Column(modifier.fillMaxHeight().clip(RoundedCornerShape(8.dp))
        .semantics { contentDescription = "$date, $detail" }
        .combinedClickable(role = Role.Button, onClick = select, onLongClick = select),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 4.dp), contentAlignment = Alignment.BottomCenter) {
            if (fraction > 0 && metric != 1) {
                if (metric == 2) {
                    val parts = listOf(day.ancSeconds, day.ambientSeconds, day.offSeconds,
                        (day.connectedSeconds - day.ancSeconds - day.ambientSeconds - day.offSeconds).coerceAtLeast(0))
                    Column(Modifier.fillMaxWidth(0.76f).fillMaxHeight(fraction.coerceIn(0f, 1f)).clip(RoundedCornerShape(5.dp)),
                        verticalArrangement = Arrangement.Bottom) {
                        parts.forEachIndexed { index, seconds ->
                            if (seconds > 0) Box(Modifier.fillMaxWidth().weight(seconds.toFloat()).background(colors[index]))
                        }
                    }
                } else Box(Modifier.fillMaxWidth(0.76f).fillMaxHeight(fraction.coerceIn(0f, 1f))
                    .clip(RoundedCornerShape(5.dp)).background(Look.colors.accent.copy(alpha = if (selected) 1f else 0.52f)))
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()), style = Look.type.small,
            color = if (selected) Look.colors.accent else Look.colors.secondaryText)
        Box(Modifier.padding(top = 3.dp).size(5.dp).clip(RoundedCornerShape(3.dp))
            .background(if (selected) Look.colors.accent else Color.Transparent))
    }
}

@Composable
private fun ModeLegend(colors: List<Color>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        listOf("ANC", "Ambient", "Off", "Unknown").forEachIndexed { index, label ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(colors[index]))
                Spacer(Modifier.width(4.dp))
                Text(label, style = Look.type.small, color = Look.colors.secondaryText)
            }
        }
    }
}

@Composable
private fun WeekArrow(symbol: String, description: String, enabled: Boolean, click: () -> Unit) {
    Box(Modifier.size(48.dp).semantics { contentDescription = description }
        .clickable(enabled = enabled, role = Role.Button, onClick = click), contentAlignment = Alignment.Center) {
        Text(symbol, style = Look.type.title, color = if (enabled) Look.colors.accent else Look.colors.outline)
    }
}

@Composable
private fun WeekendPanel(days: List<UsageDay>) {
    val latest = latestCompletedWeekend(LocalDate.now())
    var back by rememberSaveable { mutableIntStateOf(0) }
    val start = latest.minusWeeks(back.toLong())
    val current = weekendTotals(days, start)
    val previous = weekendTotals(days, start.minusWeeks(1))
    Panel {
        Text("Weekend report", style = Look.type.title)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${shortDate(start)} – ${shortDate(start.plusDays(1))}", Modifier.weight(1f),
                style = Look.type.small, color = Look.colors.secondaryText)
            WeekArrow("‹", "Earlier weekend", true) { back++ }
            WeekArrow("›", "Later weekend", back > 0) { back-- }
        }
        if (current.hasData && previous.hasData) {
            Text(timeChange(current, previous), style = Look.type.heading)
            Text(volumeChange(current, previous), style = Look.type.body, color = Look.colors.secondaryText)
        } else Text("Both weekends need recorded listening time for a comparison.", style = Look.type.body,
            color = Look.colors.secondaryText)
        Divider()
        ReportRow("Connected", if (current.hasData) duration(current.connected) else "—",
            if (previous.hasData) duration(previous.connected) else "—")
        ReportRow("Avg. volume", current.volume?.let { "$it%" } ?: "—", previous.volume?.let { "$it%" } ?: "—")
        Text("Selected weekend / Previous weekend", style = Look.type.small, color = Look.colors.secondaryText)
        ReportRow("Playing", if (current.hasData) duration(current.playing) else "—", if (previous.hasData) duration(previous.playing) else "—")
        ReportRow("Sessions", if (current.hasData) current.sessions.toString() else "—", if (previous.hasData) previous.sessions.toString() else "—")
        ReportRow("ANC", if (current.anc > 0) duration(current.anc) else "—", if (previous.anc > 0) duration(previous.anc) else "—")
        ReportRow("Ambient", if (current.ambient > 0) duration(current.ambient) else "—", if (previous.ambient > 0) duration(previous.ambient) else "—")
        ReportRow("Off", if (current.off > 0) duration(current.off) else "—", if (previous.off > 0) duration(previous.off) else "—")
    }
}

@Composable
private fun ReportRow(label: String, current: String, previous: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = Look.type.body)
        Text("$current  /  $previous", style = Look.type.heading)
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(value, style = Look.type.heading)
        Text(label, style = Look.type.small, color = Look.colors.secondaryText)
    }
}
