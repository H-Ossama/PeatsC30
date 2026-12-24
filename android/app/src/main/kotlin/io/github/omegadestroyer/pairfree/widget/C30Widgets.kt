package io.github.omegadestroyer.pairfree.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import io.github.omegadestroyer.pairfree.MainActivity
import io.github.omegadestroyer.pairfree.DashboardNavigation
import io.github.omegadestroyer.pairfree.R
import io.github.omegadestroyer.pairfree.hub
import io.github.omegadestroyer.pairfree.status.BudsAncMode

/** Compact battery glance and expanded sound controls. */
class C30BatteryWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        C30Widgets.update(context, manager, ids, false)
}

class C30SoundWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        C30Widgets.update(context, manager, ids, true)
}

internal object C30Widgets {
    private fun batteryRing(context: Context, level: Int?): android.graphics.Bitmap {
        val size = (56 * context.resources.displayMetrics.density).toInt().coerceAtLeast(1)
        val bitmap = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        val look = io.github.omegadestroyer.pairfree.look.Looks.chosen(context)
        val night = (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val palette = look.palette(night)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        val center = size / 2f
        val radius = size * 0.40f
        paint.style = android.graphics.Paint.Style.STROKE
        paint.strokeWidth = size * 0.065f
        paint.strokeCap = android.graphics.Paint.Cap.ROUND
        paint.color = palette.hairline.resolve(context)
        canvas.drawCircle(center, center, radius, paint)
        if (level != null) {
            paint.color = when {
                level <= 20 -> android.graphics.Color.rgb(218, 65, 65)
                level <= 50 -> android.graphics.Color.rgb(200, 125, 20)
                else -> android.graphics.Color.rgb(36, 155, 85)
            }
            canvas.drawArc(center-radius, center-radius, center+radius, center+radius,
                -90f, level.coerceIn(0, 100) * 3.6f, false, paint)
        }
        paint.style = android.graphics.Paint.Style.FILL
        paint.color = palette.text.resolve(context)
        paint.typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        paint.textAlign = android.graphics.Paint.Align.CENTER
        paint.textSize = size * 0.23f
        canvas.drawText(level?.let { "$it%" } ?: "—", center, center - (paint.ascent() + paint.descent()) / 2, paint)
        return bitmap
    }

    fun refresh(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        for ((provider, controls) in listOf(C30BatteryWidget::class.java to false, C30SoundWidget::class.java to true)) {
            val ids = manager.getAppWidgetIds(ComponentName(context, provider))
            if (ids.isNotEmpty()) update(context, manager, ids, controls)
        }
    }

    fun update(context: Context, manager: AppWidgetManager, ids: IntArray, controls: Boolean) {
        val state = context.hub.c30Repository.uiState.value
        val look = WidgetLook(context)
        for (id in ids) {
            val views = RemoteViews(context.packageName, if (controls) R.layout.c30_widget_controls else R.layout.c30_widget_compact)
            look.fill(views, R.id.c30_widget_root) { it.panel }
            look.text(views, R.id.w_title) { it.text }
            look.text(views, R.id.w_status) { it.secondaryText }
            views.setTextViewText(R.id.w_title, if (controls) "Sound controls" else "SOUNDPEATS C30")
            views.setTextViewText(R.id.w_status, if (controls && state.isConnected) {
                when (state.ancMode) {
                    BudsAncMode.OFF -> context.getString(R.string.c30_off)
                    BudsAncMode.AMBIENT -> context.getString(R.string.c30_ambient)
                    BudsAncMode.ANC -> context.getString(R.string.c30_anc)
                    else -> context.getString(R.string.c30_connected)
                }
            } else context.getString(if (state.isConnected) R.string.c30_connected else R.string.c30_disconnected))
            val batteries = listOf(
                Triple(R.id.w_left_label, R.id.w_left_value, R.id.w_left_bar) to ("L" to state.leftBattery),
                Triple(R.id.w_case_label, R.id.w_case_value, R.id.w_case_bar) to (context.getString(R.string.c30_case) to state.caseBattery),
                Triple(R.id.w_right_label, R.id.w_right_value, R.id.w_right_bar) to ("R" to state.rightBattery),
            )
            if (!controls) for ((idsForBattery, reading) in batteries) {
                val (label, value, bar) = idsForBattery
                val level = reading.second.takeIf { state.isConnected }
                views.setTextViewText(label, reading.first)
                views.setTextViewText(value, level?.let { "$it%" } ?: "—")
                views.setImageViewBitmap(bar, batteryRing(context, level))
                views.setContentDescription(bar, level?.let { "$it%" } ?: "Battery unknown")
                look.text(views, label) { it.secondaryText }
                look.text(views, value) { it.text }
            }
            val open = Intent(context, MainActivity::class.java)
                .putExtra(DashboardNavigation.OPEN_DASHBOARD, !controls)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            views.setOnClickPendingIntent(R.id.c30_widget_root, PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            if (controls) {
                for ((view, mode, name) in listOf(
                    Triple(R.id.w_mode_off, BudsAncMode.OFF, R.string.c30_off),
                    Triple(R.id.w_mode_ambient, BudsAncMode.AMBIENT, R.string.c30_ambient),
                    Triple(R.id.w_mode_anc, BudsAncMode.ANC, R.string.c30_anc),
                )) {
                    views.setTextViewText(view, context.getString(name))
                    val selected = state.isConnected && state.ancMode == mode
                    look.fill(views, view) { if (selected) it.accent else it.highlight }
                    look.text(views, view) { if (selected) it.onAccent else it.text }
                    val intent = Intent(context, C30WidgetAction::class.java).setAction(mode.name)
                    views.setOnClickPendingIntent(view, PendingIntent.getBroadcast(context, mode.ordinal, intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
                }
            }
            manager.updateAppWidget(id, views)
        }
    }
}

class C30WidgetAction : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val mode = BudsAncMode.entries.firstOrNull { it.name == intent.action } ?: return
        if (context.hub.c30Repository.uiState.value.isConnected) context.hub.c30Repository.setMode(mode)
    }
}
