package io.github.omegadestroyer.pairfree.status

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.content.res.ColorStateList
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import io.github.omegadestroyer.pairfree.R
import io.github.omegadestroyer.pairfree.hub
import io.github.omegadestroyer.pairfree.ui.C30MediaAssets

private fun Context.dp(value: Int) = (value * resources.displayMetrics.density + 0.5f).toInt()

/** Shared card for the service overlay and the dialog fallback. */
internal class C30PopupCard(context: Context, private val dismiss: () -> Unit) : LinearLayout(context) {
    private val look = io.github.omegadestroyer.pairfree.look.Looks.chosen(context)
    private val night = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
        android.content.res.Configuration.UI_MODE_NIGHT_YES
    private val palette = look.palette(night)
    private val surface = palette.panel.resolve(context)
    private val tile = palette.raised.resolve(context)
    private val ink = palette.text.resolve(context)
    private val muted = palette.secondaryText.resolve(context)
    private val accent = palette.accent.resolve(context)
    private val onAccent = palette.onAccent.resolve(context)
    private val connection = TextView(context)
    private val batteries = mutableListOf<BatteryGauge>()
    private val modeButtons = mutableMapOf<BudsAncMode, LinearLayout>()
    private val reconnect: TextView

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = context.dp(radius).toFloat()
    }

    private fun label(value: String, size: Float, color: Int, medium: Boolean = false) = TextView(context).apply {
        text = value
        textSize = size
        setTextColor(color)
        gravity = Gravity.CENTER
        if (medium) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private fun action(value: String, run: () -> Unit) = label(value, 15f, accent, true).apply {
        background = RippleDrawable(ColorStateList.valueOf(0x33888888), rounded(tile, 22), null)
        setOnClickListener { run() }
    }

    init {
        orientation = VERTICAL
        background = android.graphics.drawable.InsetDrawable(rounded(surface, 32),
            context.dp(12), 0, context.dp(12), context.dp(12))
        setPadding(context.dp(28), context.dp(22), context.dp(28), context.dp(28))
        elevation = context.dp(4).toFloat()
        isClickable = true
        val header = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(label("SOUNDPEATS C30", 23f, ink, true).apply { gravity = Gravity.START or Gravity.CENTER_VERTICAL },
                LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
            addView(action("Done", dismiss), LayoutParams(context.dp(64), context.dp(44)))
        }
        addView(header)
        connection.apply { textSize = 14f; setTextColor(muted); gravity = Gravity.START }
        addView(connection, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        val art = LinearLayout(context).apply {
            gravity = Gravity.CENTER
            for ((index, image) in listOf(C30MediaAssets.Image.LEFT, C30MediaAssets.Image.RIGHT, C30MediaAssets.Image.CASE_OPEN).withIndex()) {
                val group = LinearLayout(context).apply {
                    orientation = VERTICAL
                    gravity = Gravity.CENTER
                    addView(ImageView(context).apply {
                        setImageResource(C30MediaAssets.drawable(image))
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    }, LayoutParams(LayoutParams.MATCH_PARENT, context.dp(112)))
                    val gauge = BatteryGauge(context, muted, accent)
                    batteries.add(gauge)
                    addView(gauge, LayoutParams(context.dp(48), context.dp(48)).apply { topMargin = context.dp(8) })
                    addView(label(listOf("Left", "Right", "Case")[index], 13f, muted))
                }
                addView(group, LayoutParams(0, LayoutParams.WRAP_CONTENT, if (index == 2) 1.55f else 1f))
            }
        }
        addView(art, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = context.dp(16) })

        val modes = LinearLayout(context)
        for ((name, choice) in listOf(
            context.getString(R.string.c30_off) to BudsAncMode.OFF,
            context.getString(R.string.c30_ambient) to BudsAncMode.AMBIENT,
            context.getString(R.string.c30_anc) to BudsAncMode.ANC,
        )) {
            val item = LinearLayout(context).apply {
                orientation = VERTICAL
                gravity = Gravity.CENTER
                addView(ModeGlyph(context, choice, ink), LayoutParams(context.dp(26), context.dp(26)))
                addView(label(name, 12f, ink, true).apply { setPadding(0, context.dp(4), 0, 0) })
                setOnClickListener { context.hub.c30Repository.setMode(choice) }
            }
            modeButtons[choice] = item
            modes.addView(item, LayoutParams(0, context.dp(68), 1f).apply {
                setMargins(context.dp(3), 0, context.dp(3), 0)
            })
        }
        addView(modes, LayoutParams(LayoutParams.MATCH_PARENT, context.dp(68)).apply { topMargin = context.dp(20) })
        reconnect = action("Reconnect") {
            context.startService(Intent(context, StatusService::class.java).setAction(StatusService.ACTION_RECONNECT))
            dismiss()
        }
        addView(reconnect, LayoutParams(LayoutParams.MATCH_PARENT, context.dp(48)).apply { topMargin = context.dp(8) })
    }

    fun render(state: BudsUiState) {
        connection.text = if (state.isConnected) {
            listOfNotNull(context.getString(R.string.c30_connected), state.codec).joinToString(" · ")
        } else context.getString(R.string.c30_disconnected)
        listOf(state.leftBattery, state.rightBattery, state.caseBattery).forEachIndexed { index, value ->
            batteries[index].update(value, state.isConnected)
        }
        modeButtons.forEach { (choice, item) ->
            val selected = state.isConnected && state.ancMode == choice
            item.background = RippleDrawable(ColorStateList.valueOf(0x33888888),
                rounded(if (selected) accent else tile, 20), null)
            for (i in 0 until item.childCount) {
                val child = item.getChildAt(i)
                if (child is TextView) child.setTextColor(if (selected) onAccent else ink)
                if (child is ModeGlyph) child.tint = if (selected) onAccent else ink
            }
            item.isSelected = selected
            item.isEnabled = state.isConnected
            item.alpha = if (state.isConnected) 1f else 0.5f
        }
        reconnect.visibility = if (state.isConnected) View.GONE else View.VISIBLE
    }
}

/** A battery ring with a distinct disconnected state and an accessible percentage. */
private class BatteryGauge(context: Context, private val muted: Int, private val accent: Int) : View(context) {
    private var level: Int? = null
    private var connected = false
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    fun update(value: Int?, live: Boolean) {
        level = value
        connected = live
        contentDescription = if (!live) "Disconnected" else value?.let { "$it%" } ?: "Battery unknown"
        invalidate()
    }
    override fun onDraw(canvas: android.graphics.Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height * 0.35f
        val radius = height * 0.26f
        paint.style = android.graphics.Paint.Style.STROKE
        paint.strokeWidth = context.dp(3).toFloat()
        paint.strokeCap = android.graphics.Paint.Cap.ROUND
        paint.color = muted
        paint.alpha = 85
        if (connected) canvas.drawCircle(cx, cy, radius, paint)
        val value = level
        if (connected && value != null) {
            paint.color = when {
                value <= 20 -> Color.rgb(218, 65, 65)
                value <= 50 -> Color.rgb(200, 125, 20)
                else -> Color.rgb(36, 155, 85)
            }
            paint.alpha = 255
            canvas.drawArc(cx-radius, cy-radius, cx+radius, cy+radius, -90f, value.coerceIn(0,100)*3.6f, false, paint)
        } else if (!connected) {
            val r = radius * 0.85f
            paint.color = muted
            paint.strokeWidth = context.dp(2).toFloat()
            val bluetooth = android.graphics.Path().apply {
                moveTo(cx-r*0.65f, cy-r*0.65f)
                lineTo(cx+r*0.6f, cy+r*0.45f)
                lineTo(cx, cy+r)
                lineTo(cx, cy-r)
                lineTo(cx+r*0.6f, cy-r*0.45f)
                lineTo(cx-r*0.65f, cy+r*0.65f)
            }
            canvas.drawPath(bluetooth, paint)
            paint.color = Color.rgb(218, 65, 65)
            canvas.drawLine(cx-r, cy-r, cx+r, cy+r, paint)
        }
        paint.style = android.graphics.Paint.Style.FILL
        paint.color = muted
        paint.textAlign = android.graphics.Paint.Align.CENTER
        paint.textSize = context.resources.displayMetrics.scaledDensity * 14
        canvas.drawText(if (connected && value != null) "$value%" else "—", cx, height * 0.94f, paint)
    }
}

private class ModeGlyph(context: Context, private val mode: BudsAncMode, tint: Int) : View(context) {
    var tint: Int = tint
        set(value) { field = value; invalidate() }
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas: android.graphics.Canvas) {
        super.onDraw(canvas)
        paint.color = tint
        paint.strokeWidth = width / 12f
        paint.strokeCap = android.graphics.Paint.Cap.ROUND
        val x = width / 2f
        val y = height / 2f
        if (mode == BudsAncMode.OFF) {
            canvas.drawLine(x * 0.55f, y, x * 1.45f, y, paint)
        } else {
            val bars = if (mode == BudsAncMode.ANC) listOf(.35f, .7f, 1f, .7f, .35f)
                else listOf(.8f, .4f, .95f, .4f, .8f)
            bars.forEachIndexed { i, h ->
                val bx = width * (0.18f + i * 0.16f)
                canvas.drawLine(bx, y-height*h/2, bx, y+height*h/2, paint)
            }
        }
    }
}

/** Owns the overlay window and removes it on timeout, outside touch or service teardown. */
internal class C30PopupOverlay(private val context: Context) {
    private val windows = context.getSystemService(WindowManager::class.java)
    private var card: C30PopupCard? = null

    fun show(state: BudsUiState) {
        if (!Settings.canDrawOverlays(context)) return
        hide()
        val view = C30PopupCard(context) { hide() }
        view.render(state)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.BOTTOM }
        try {
            windows.addView(view, params)
            card = view
            view.translationY = context.dp(80).toFloat()
            view.animate().translationY(0f).setDuration(220).start()
        } catch (_: WindowManager.BadTokenException) {
            // Permission may have changed while showing the card.
        } catch (_: SecurityException) {
        }
    }

    fun render(state: BudsUiState) { card?.render(state) }
    fun hide() {
        val view = card ?: return
        card = null
        windows.removeView(view)
    }
}

/** Notification entry point and permission-free dialog fallback. */
class C30PopupActivity : Activity() {
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val close = Runnable { finish() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!intent.getBooleanExtra("preview", false) && Settings.canDrawOverlays(this)) {
            startService(Intent(this, StatusService::class.java).setAction(StatusService.ACTION_POPUP))
            finish()
            return
        }
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.setGravity(Gravity.BOTTOM)
        val card = C30PopupCard(this) { finish() }
        card.render(hub.c30Repository.uiState.value)
        setContentView(card)
        window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
        setFinishOnTouchOutside(false)
    }

    override fun onDestroy() {
        handler.removeCallbacks(close)
        super.onDestroy()
    }
}
