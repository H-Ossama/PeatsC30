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
    private val dark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
        android.content.res.Configuration.UI_MODE_NIGHT_YES
    private val surface = if (dark) Color.rgb(28, 30, 35) else Color.rgb(250, 250, 252)
    private val tile = if (dark) Color.rgb(41, 44, 51) else Color.rgb(233, 233, 236)
    private val ink = if (dark) Color.rgb(241, 242, 246) else Color.rgb(24, 26, 31)
    private val muted = if (dark) Color.rgb(183, 188, 199) else Color.rgb(85, 91, 102)
    private val blue = if (dark) Color.rgb(169, 199, 255) else Color.rgb(40, 105, 237)
    private val onBlue = if (dark) Color.rgb(16, 47, 100) else Color.WHITE
    private val connection = TextView(context)
    private val levels = TextView(context)
    private val modeButtons = mutableMapOf<BudsAncMode, TextView>()
    private lateinit var reconnect: TextView

    private fun surface(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = context.dp(radius).toFloat()
    }

    private fun buttonSurface(selected: Boolean) = RippleDrawable(
        ColorStateList.valueOf(Color.argb(40, 100, 130, 180)),
        surface(if (selected) blue else tile, 18), null,
    )

    private fun button(label: String, action: () -> Unit) = TextView(context).apply {
        text = label
        textSize = 14f
        gravity = Gravity.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        background = buttonSurface(false)
        setTextColor(ink)
        setOnClickListener { action() }
    }

    init {
        orientation = VERTICAL
        background = android.graphics.drawable.InsetDrawable(surface(surface, 28),
            context.dp(12), 0, context.dp(12), context.dp(12))
        setPadding(context.dp(28), context.dp(16), context.dp(28), context.dp(28))
        elevation = context.dp(4).toFloat()
        isClickable = true
        val header = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(ImageView(context).apply {
                setImageResource(C30MediaAssets.drawable(C30MediaAssets.Image.CASE_OPEN))
                scaleType = ImageView.ScaleType.FIT_CENTER
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, LayoutParams(context.dp(76), context.dp(72)))
            addView(LinearLayout(context).apply {
                orientation = VERTICAL
                setPadding(context.dp(12), 0, 0, 0)
                addView(TextView(context).apply {
                    text = "SOUNDPEATS C30"
                    textSize = 18f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(ink)
                })
                addView(connection.apply { textSize = 14f; setTextColor(muted) })
                addView(levels.apply { textSize = 13f; setTextColor(muted) })
            }, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        }
        addView(header, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        val row = LinearLayout(context)
        for ((label, choice) in listOf(
            context.getString(R.string.c30_off) to BudsAncMode.OFF,
            context.getString(R.string.c30_ambient) to BudsAncMode.AMBIENT,
            context.getString(R.string.c30_anc) to BudsAncMode.ANC,
        )) {
            val view = button(label) { context.hub.c30Repository.setMode(choice) }
            modeButtons[choice] = view
            row.addView(view, LayoutParams(0, context.dp(48), 1f).apply {
                setMargins(context.dp(3), 0, context.dp(3), 0)
            })
        }
        addView(row, LayoutParams(LayoutParams.MATCH_PARENT, context.dp(48)).apply { topMargin = context.dp(12) })
        reconnect = button("Reconnect") {
            context.startService(Intent(context, StatusService::class.java).setAction(StatusService.ACTION_RECONNECT))
            dismiss()
        }
        addView(reconnect, LayoutParams(LayoutParams.MATCH_PARENT, context.dp(48)).apply { topMargin = context.dp(8) })
        addView(button("Done") { dismiss() }, LayoutParams(LayoutParams.MATCH_PARENT, context.dp(48)).apply { topMargin = context.dp(8) })
    }

    fun render(state: BudsUiState) {
        fun level(value: Int?) = value?.let { "$it%" } ?: "—"
        connection.text = if (state.isConnected) {
            listOfNotNull(context.getString(R.string.c30_connected), state.codec).joinToString(" · ")
        } else context.getString(R.string.c30_disconnected)
        val parts = listOf("L" to state.leftBattery, "Case" to state.caseBattery, "R" to state.rightBattery)
        val styled = android.text.SpannableStringBuilder()
        parts.forEachIndexed { index, (label, value) ->
            if (index > 0) styled.append("   ·   ")
            val start = styled.length
            styled.append("$label ${level(value)}")
            val color = when {
                value == null -> muted
                value <= 20 -> Color.rgb(218, 65, 65)
                value <= 50 -> Color.rgb(200, 125, 20)
                else -> Color.rgb(36, 155, 85)
            }
            styled.setSpan(android.text.style.ForegroundColorSpan(color), start, styled.length,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        levels.text = styled
        modeButtons.forEach { (choice, button) ->
            val selected = state.isConnected && state.ancMode == choice
            button.background = buttonSurface(selected)
            button.setTextColor(if (selected) onBlue else ink)
            button.isSelected = selected
            button.isEnabled = state.isConnected
            button.alpha = if (state.isConnected) 1f else 0.5f
        }
        reconnect.visibility = if (state.isConnected) View.GONE else View.VISIBLE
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
