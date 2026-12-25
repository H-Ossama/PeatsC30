package io.github.omegadestroyer.pairfree

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class WeekendTotals(val start: LocalDate, val connected: Long, val volumeSeconds: Long, val weight: Long, val playing: Long, val sessions: Int, val anc: Long, val ambient: Long, val off: Long) {
    val volume: Int? get() = if (volumeSeconds > 0) (weight / volumeSeconds).toInt() else null
    val hasData: Boolean get() = connected > 0
}

fun latestCompletedWeekend(today: LocalDate): LocalDate =
    today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusDays(2)

fun weekendTotals(days: List<UsageDay>, start: LocalDate): WeekendTotals {
    val entries = days.filter { it.date == start.toString() || it.date == start.plusDays(1).toString() }
    return WeekendTotals(start, entries.sumOf { it.connectedSeconds }, entries.sumOf { it.volumeSeconds }, entries.sumOf { it.volumeWeight }, entries.sumOf { it.playingSeconds }, entries.sumOf { it.sessions }, entries.sumOf { it.ancSeconds }, entries.sumOf { it.ambientSeconds }, entries.sumOf { it.offSeconds })
}

/** Completed weekends with data on both sides of the comparison, newest first. */
internal fun availableWeekendComparisons(days: List<UsageDay>, today: LocalDate): List<LocalDate> {
    val recorded = days.filter { it.connectedSeconds > 0 }
        .mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }
        .filter { !it.isAfter(today) }
    val first = recorded.minOrNull() ?: return emptyList()
    if (today.isBefore(first.plusWeeks(2))) return emptyList()
    val latest = latestCompletedWeekend(today)
    return recorded.map { it.with(TemporalAdjusters.previousOrSame(DayOfWeek.SATURDAY)) }
        .distinct()
        .filter { !it.isAfter(latest) && weekendTotals(days, it).hasData && weekendTotals(days, it.minusWeeks(1)).hasData }
        .sortedDescending()
}

fun timeChange(current: WeekendTotals, previous: WeekendTotals): String {
    if (!current.hasData || !previous.hasData) return "Not enough recorded time to compare."
    val change = current.connected - previous.connected
    val percent = (kotlin.math.abs(change).toDouble() * 100 / previous.connected).toInt()
    return when {
        change > 0 -> "Connected $percent% longer than the previous weekend."
        change < 0 -> "Connected $percent% less than the previous weekend."
        else -> "Connected for the same amount of time."
    }
}

fun volumeChange(current: WeekendTotals, previous: WeekendTotals): String {
    val a = current.volume ?: return "No volume data for this weekend."
    val b = previous.volume ?: return "No volume data for the previous weekend."
    val diff = a - b
    return when {
        diff > 0 -> "Average volume was $diff percentage points higher."
        diff < 0 -> "Average volume was ${-diff} percentage points lower."
        else -> "Average volume was unchanged."
    }
}

@SuppressLint("MissingPermission")
fun publishWeeklyReport(context: Context, days: List<UsageDay>) {
    val today = LocalDate.now()
    val start = latestCompletedWeekend(today)
    if (start !in availableWeekendComparisons(days, today)) return
    val prefs = context.getSharedPreferences("c30_usage", Context.MODE_PRIVATE)
    if (prefs.getString("reportedWeekend", null) == start.toString()) return
    val current = weekendTotals(days, start)
    val previous = weekendTotals(days, start.minusWeeks(1))
    if (!current.hasData || !previous.hasData || !NotificationManagerCompat.from(context).areNotificationsEnabled()) return
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    manager.createNotificationChannel(NotificationChannel("usage_reports", "Weekly listening reports", NotificationManager.IMPORTANCE_DEFAULT))
    if (manager.getNotificationChannel("usage_reports")?.importance == NotificationManager.IMPORTANCE_NONE) return
    val report = timeChange(current, previous) + "\n" + volumeChange(current, previous)
    val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        .putExtra("openUsage", true)
    val pending = PendingIntent.getActivity(context, 417, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val notification = NotificationCompat.Builder(context, "usage_reports")
        .setSmallIcon(R.drawable.ic_status).setContentTitle("Weekend listening report")
        .setContentText(timeChange(current, previous))
        .setStyle(NotificationCompat.BigTextStyle().bigText(report))
        .setContentIntent(pending).setAutoCancel(true).build()
    try {
        manager.notify(417, notification)
        prefs.edit().putString("reportedWeekend", start.toString()).apply()
    } catch (_: SecurityException) { }
}
