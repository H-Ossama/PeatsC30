package io.github.omegadestroyer.pairfree.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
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
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private fun duration(seconds: Long): String {
    val minutes = seconds / 60
    return if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m"
}

private fun shortDate(date: LocalDate) =
    date.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))

private fun dateRange(start: LocalDate, end: LocalDate): String =
    "${shortDate(start)} – ${shortDate(end)}"

@Composable
internal fun UsageScreen() {
    val days by LocalContext.current.hub.usage.days.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val firstMonday = days.mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }
        .minOrNull()?.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) ?: thisMonday
    val maxBack = ChronoUnit.WEEKS.between(firstMonday, thisMonday).toInt().coerceAtLeast(0)
    var savedBack by rememberSaveable { mutableIntStateOf(0) }
    val weeksBack = savedBack.coerceIn(0, maxBack)
    var selected by rememberSaveable { mutableIntStateOf(today.dayOfWeek.value - 1) }
    var metric by rememberSaveable { mutableIntStateOf(0) }
    val monday = thisMonday.minusWeeks(weeksBack.toLong())
    val week = (0..6).map { offset ->
        val date = monday.plusDays(offset.toLong()).toString()
        days.firstOrNull { it.date == date } ?: UsageDay(date)
    }
    val selectedIndex = selected.coerceIn(0, 6)
    val day = week[selectedIndex]
    val connected = week.sumOf { it.connectedSeconds }
    val volumeSeconds = week.sumOf { it.volumeSeconds }
    val average = if (volumeSeconds > 0) (week.sumOf { it.volumeWeight } / volumeSeconds).toInt() else null
    val modes = listOf(week.sumOf { it.ancSeconds }, week.sumOf { it.ambientSeconds }, week.sumOf { it.offSeconds })
    val unknown = (connected - modes.sum()).coerceAtLeast(0)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Listening activity", style = Look.type.title)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(dateRange(monday, monday.plusDays(6)), style = Look.type.heading)
                    Text(if (weeksBack == 0) "This week" else "Past week",
                        style = Look.type.small, color = Look.colors.secondaryText)
                }
                WeekArrow(false, "Previous week", weeksBack < maxBack) {
                    savedBack = weeksBack + 1
                    selected = 6
                }
                WeekArrow(true, "Next week", weeksBack > 0) {
                    savedBack = weeksBack - 1
                    selected = if (weeksBack == 1) today.dayOfWeek.value - 1 else 6
                }
            }
            UsageRule()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                UsageMetric("Connected", if (connected > 0) duration(connected) else "—", Modifier.weight(1f))
                UsageMetric("Playing", if (connected > 0) duration(week.sumOf { it.playingSeconds }) else "—", Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                UsageMetric("Avg. volume", average?.let { "${it}%" } ?: "—", Modifier.weight(1f))
                UsageMetric("Sessions", if (week.any { it.sessions > 0 || it.connectedSeconds > 0 })
                    week.sumOf { it.sessions }.toString() else "—", Modifier.weight(1f))
            }
        }

        Panel {
            Text("Daily activity", style = Look.type.title)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Look.colors.raised)
                    .selectableGroup().padding(3.dp),
            ) {
                listOf("Time", "Volume", "Modes").forEachIndexed { index, label ->
                    Box(
                        Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(9.dp))
                            .background(if (metric == index) Look.colors.panel else Color.Transparent)
                            .selectable(selected = metric == index, role = Role.Tab) { metric = index }
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(label, style = Look.type.heading,
                            color = if (metric == index) Look.colors.accent else Look.colors.secondaryText)
                    }
                }
            }
            val maxLabel = when (metric) {
                0 -> duration(week.maxOf { it.connectedSeconds })
                1 -> "100%"
                else -> duration(week.maxOf { it.connectedSeconds })
            }
            val hasChartData = if (metric == 1) volumeSeconds > 0 else connected > 0
            if (hasChartData) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(when (metric) { 0 -> "Connected time"; 1 -> "Media volume"; else -> "Time by mode" },
                    style = Look.type.small, color = Look.colors.secondaryText)
                Text("Scale max · $maxLabel", style = Look.type.small, color = Look.colors.secondaryText)
            }
            if (hasChartData) {
                WeekChart(week, metric, selectedIndex, today) { selected = it }
                if (metric == 2) ModeLegend()
            } else {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(Look.colors.raised).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(if (metric == 1) "No volume samples" else "No activity recorded",
                        style = Look.type.heading)
                    Text("Recorded activity will appear here when your C30 is connected.",
                        style = Look.type.small, color = Look.colors.secondaryText)
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Selected day", style = Look.type.title)
            Text(LocalDate.parse(day.date).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)),
                style = Look.type.body, color = Look.colors.secondaryText)
            UsageRule()
            if (day.connectedSeconds == 0L && day.sessions == 0 && day.volumeSeconds == 0L) {
                Text("No activity recorded for this day.", style = Look.type.body, color = Look.colors.secondaryText)
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    UsageMetric("Connected", duration(day.connectedSeconds), Modifier.weight(1f))
                    UsageMetric("Playing", duration(day.playingSeconds), Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    UsageMetric("Avg. volume", day.averageVolume?.let { "${it}%" } ?: "—", Modifier.weight(1f))
                    UsageMetric("Sessions", day.sessions.toString(), Modifier.weight(1f))
                }
                Text("Peak volume · ${if (day.volumeSeconds > 0) "${day.peakVolume}%" else "—"}",
                    style = Look.type.small, color = Look.colors.secondaryText)
                Text("ANC ${duration(day.ancSeconds)} · Ambient ${duration(day.ambientSeconds)} · Off ${duration(day.offSeconds)}",
                    style = Look.type.small, color = Look.colors.secondaryText)
            }
        }

        Panel {
            Text("Listening modes", style = Look.type.title)
            Text("Time by reported mode · selected week", style = Look.type.small, color = Look.colors.secondaryText)
            val values = modes + unknown
            val colors = modeColors()
            Row(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(Look.colors.raised)) {
                values.forEachIndexed { index, seconds ->
                    if (seconds > 0) Box(Modifier.fillMaxHeight().weight(seconds.toFloat()).background(colors[index]))
                }
            }
            listOf("ANC", "Ambient", "Off", "Unreported").forEachIndexed { index, label ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    ModeDot(colors[index])
                    Spacer(Modifier.width(10.dp))
                    Text(label, Modifier.weight(1f), style = Look.type.body)
                    Text(duration(values[index]), style = Look.type.heading)
                }
            }
        }
        val comparisons = remember(days, today) { availableWeekendComparisons(days, today) }
        if (comparisons.isNotEmpty()) WeekendPanel(days, comparisons)
        Text("Estimates sampled every 30 seconds while Peats C30 is running. Playing time uses Android's music activity signal. Volume is the phone's media setting, not sound pressure. Mode time is recorded when the earbuds report it.",
            style = Look.type.small, color = Look.colors.secondaryText)
    }
}

@Composable
private fun UsageRule() {
    Box(Modifier.fillMaxWidth().height(Look.shape.hairline).background(Look.colors.hairline))
}

@Composable
private fun UsageMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = Look.type.small, color = Look.colors.secondaryText)
        Text(value, style = Look.type.bigNumber)
    }
}

@Composable
private fun WeekArrow(forward: Boolean, description: String, enabled: Boolean, click: () -> Unit) {
    val ink = if (enabled) Look.colors.accent else Look.colors.outline
    Box(
        Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))
            .semantics { contentDescription = description }
            .clickable(enabled = enabled, role = Role.Button, onClick = click),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(20.dp)) {
            val x = if (forward) 1f else -1f
            val center = Offset(size.width / 2, size.height / 2)
            val tip = center + Offset(3.dp.toPx() * x, 0f)
            val dx = 3.dp.toPx() * x
            val dy = 6.dp.toPx()
            drawLine(ink, center + Offset(-dx, -dy), tip, 2.dp.toPx(), StrokeCap.Round)
            drawLine(ink, tip, center + Offset(-dx, dy), 2.dp.toPx(), StrokeCap.Round)
        }
    }
}

@Composable
private fun modeColors(): List<Color> {
    val c = Look.colors
    return listOf(c.accent, if (c.dark) Color(0xFF70CBB8) else Color(0xFF23796B),
        if (c.dark) Color(0xFFFFBD79) else Color(0xFF98601D), lerp(c.outline, c.secondaryText, 0.35f))
}

@Composable
private fun ModeDot(color: Color) {
    Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
}

@Composable
private fun ModeLegend() {
    val colors = modeColors()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        listOf("ANC", "Ambient", "Off", "Unknown").forEachIndexed { index, label ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                ModeDot(colors[index])
                Spacer(Modifier.width(4.dp))
                Text(label, style = Look.type.small, color = Look.colors.secondaryText)
            }
        }
    }
}

@Composable
private fun WeekChart(week: List<UsageDay>, metric: Int, selected: Int, today: LocalDate, select: (Int) -> Unit) {
    val max = when (metric) {
        1 -> 100L
        else -> week.maxOf { it.connectedSeconds }.coerceAtLeast(1)
    }
    val colors = modeColors()
    val grid = Look.colors.hairline
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(136.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                for (fraction in listOf(0f, 0.5f, 1f)) {
                    val y = size.height * fraction
                    drawLine(grid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                }
            }
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEachIndexed { index, day ->
                    val date = LocalDate.parse(day.date)
                    val available = !date.isAfter(today)
                    val amount = when (metric) {
                        1 -> day.averageVolume?.toLong() ?: 0L
                        else -> day.connectedSeconds
                    }
                    val fraction = (amount.toFloat() / max).coerceIn(0f, 1f)
                    val detail = when (metric) {
                        0 -> duration(day.connectedSeconds)
                        1 -> day.averageVolume?.let { "${it}%" } ?: "No volume data"
                        else -> "ANC ${duration(day.ancSeconds)}, ambient ${duration(day.ambientSeconds)}, off ${duration(day.offSeconds)}"
                    }
                    Box(
                        Modifier.weight(1f).fillMaxHeight()
                            .semantics { contentDescription = "$date, $detail" }
                            .selectable(selected = index == selected, enabled = available, role = Role.Button) { select(index) }
                            .padding(horizontal = 3.dp),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        if (fraction > 0f) {
                            val bar = Modifier.fillMaxWidth().fillMaxHeight(fraction)
                                .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                            if (metric == 2) {
                                val parts = listOf(day.ancSeconds, day.ambientSeconds, day.offSeconds,
                                    (day.connectedSeconds - day.ancSeconds - day.ambientSeconds - day.offSeconds).coerceAtLeast(0))
                                Column(bar, verticalArrangement = Arrangement.Bottom) {
                                    parts.forEachIndexed { part, seconds ->
                                        if (seconds > 0) Box(Modifier.fillMaxWidth().weight(seconds.toFloat()).background(colors[part]))
                                    }
                                }
                            } else {
                                Box(bar.background(Look.colors.accent.copy(alpha = if (index == selected) 1f else 0.55f)))
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            week.forEachIndexed { index, day ->
                val date = LocalDate.parse(day.date)
                Box(
                    Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (index == selected) Look.colors.raised else Color.Transparent)
                        .selectable(selected = index == selected, enabled = !date.isAfter(today), role = Role.Button) { select(index) }
                        .semantics { contentDescription = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                        style = Look.type.heading, color = if (index == selected) Look.colors.accent else Look.colors.secondaryText)
                }
            }
        }
    }
}

@Composable
private fun WeekendPanel(days: List<UsageDay>, comparisons: List<LocalDate>) {
    val maxBack = comparisons.lastIndex
    var savedBack by rememberSaveable { mutableIntStateOf(0) }
    val back = savedBack.coerceIn(0, maxBack)
    val start = comparisons[back]
    val current = weekendTotals(days, start)
    val previous = weekendTotals(days, start.minusWeeks(1))
    Panel {
        Text("Weekend report", style = Look.type.title)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(dateRange(start, start.plusDays(1)), Modifier.weight(1f), style = Look.type.heading)
            WeekArrow(false, "Earlier weekend", back < maxBack) { savedBack = back + 1 }
            WeekArrow(true, "Later weekend", back > 0) { savedBack = back - 1 }
        }
        if (current.hasData && previous.hasData) {
            Text(timeChange(current, previous), style = Look.type.body)
            Text(volumeChange(current, previous), style = Look.type.small, color = Look.colors.secondaryText)
        } else {
            Text("Both weekends need recorded listening time for a comparison.",
                style = Look.type.small, color = Look.colors.secondaryText)
        }
        UsageRule()
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(1f))
            Text("Selected", Modifier.weight(1f), style = Look.type.small, color = Look.colors.secondaryText)
            Text("Previous", Modifier.weight(1f), style = Look.type.small, color = Look.colors.secondaryText)
        }
        ReportRow("Connected", if (current.hasData) duration(current.connected) else "—",
            if (previous.hasData) duration(previous.connected) else "—")
        ReportRow("Playing", if (current.hasData) duration(current.playing) else "—",
            if (previous.hasData) duration(previous.playing) else "—")
        ReportRow("Avg. volume", current.volume?.let { "${it}%" } ?: "—", previous.volume?.let { "${it}%" } ?: "—")
        ReportRow("Sessions", if (current.hasData) current.sessions.toString() else "—",
            if (previous.hasData) previous.sessions.toString() else "—")
        ReportRow("ANC", if (current.anc > 0) duration(current.anc) else "—", if (previous.anc > 0) duration(previous.anc) else "—")
        ReportRow("Ambient", if (current.ambient > 0) duration(current.ambient) else "—", if (previous.ambient > 0) duration(previous.ambient) else "—")
        ReportRow("Off", if (current.off > 0) duration(current.off) else "—", if (previous.off > 0) duration(previous.off) else "—")
    }
}

@Composable
private fun ReportRow(label: String, current: String, previous: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = Look.type.body)
        Text(current, Modifier.weight(1f), style = Look.type.number)
        Text(previous, Modifier.weight(1f), style = Look.type.number, color = Look.colors.secondaryText)
    }
}
