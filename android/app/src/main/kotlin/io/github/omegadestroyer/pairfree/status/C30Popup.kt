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
    private val levels = TextView(context)
    private val mode = TextView(context)
    private val modeButtons = mutableMapOf<BudsAncMode, TextView>()

    private fun buttonSurface(selected: Boolean) = RippleDrawable(
        ColorStateList.valueOf(Color.argb(32, 82, 107, 128)),
        GradientDrawable().apply {
            setColor(if (selected) Color.rgb(82, 107, 128) else Color.rgb(250, 250, 251))
            cornerRadius = context.dp(10).toFloat()
            if (!selected) setStroke(context.dp(1), Color.rgb(208, 214, 220))
        },
        null,
    )

    init {
        orientation = VERTICAL
        setPadding(context.dp(20), context.dp(16), context.dp(20), context.dp(16))
        background = GradientDrawable().apply {
            setColor(Color.rgb(250, 250, 251))
            cornerRadius = context.dp(24).toFloat()
        }
        elevation = context.dp(6).toFloat()
        isClickable = true
        val art = LinearLayout(context).apply {
            gravity = Gravity.CENTER
            for (image in listOf(C30MediaAssets.Image.LEFT, C30MediaAssets.Image.CASE_OPEN, C30MediaAssets.Image.RIGHT)) {
                addView(ImageView(context).apply {
                    setImageResource(C30MediaAssets.drawable(image))
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }, LayoutParams(0, context.dp(80), if (image == C30MediaAssets.Image.CASE_OPEN) 1.4f else 1f))
            }
        }
        addView(art, LayoutParams(LayoutParams.MATCH_PARENT, context.dp(80)))
        mode.apply {
            textSize = 16f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(Color.rgb(32, 41, 50))
            setPadding(0, context.dp(6), 0, 0)
        }
        levels.apply {
            textSize = 13f
            setTextColor(Color.rgb(82, 97, 109))
            setPadding(0, context.dp(2), 0, context.dp(10))
        }
        addView(mode)
        addView(levels)
        val row = LinearLayout(context)
        for ((label, choice, action) in listOf<Triple<String, BudsAncMode, () -> Unit>>(
            Triple("ANC", BudsAncMode.ANC) { context.hub.c30Repository.setMode(BudsAncMode.ANC) },
            Triple("Ambient", BudsAncMode.AMBIENT) { context.hub.c30Repository.setMode(BudsAncMode.AMBIENT) },
            Triple("Off", BudsAncMode.OFF) { context.hub.c30Repository.setMode(BudsAncMode.OFF) },
            Triple("Reconnect", BudsAncMode.UNKNOWN) { context.startService(Intent(context, StatusService::class.java).setAction(StatusService.ACTION_RECONNECT)); dismiss() },
        )) {
            val button = TextView(context).apply {
                text = label
                textSize = 12f
                gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                background = buttonSurface(false)
                setTextColor(Color.rgb(32, 41, 50))
                setOnClickListener { action() }
            }
            if (choice != BudsAncMode.UNKNOWN) modeButtons[choice] = button
            row.addView(button, LayoutParams(0, context.dp(48), 1f).apply { setMargins(context.dp(3), 0, context.dp(3), 0) })
        }
        addView(row)
    }

    fun render(state: BudsUiState) {
        fun level(value: Int?) = value?.let { "$it%" } ?: "—"
        mode.text = if (state.isConnected) {
            listOfNotNull("SoundPEATS C30", context.getString(R.string.c30_connected), state.codec).joinToString(" • ")
        } else {
            "SoundPEATS C30 • " + context.getString(R.string.c30_disconnected)
        }
        levels.text = "L ${level(state.leftBattery)}     Case ${level(state.caseBattery)}     R ${level(state.rightBattery)}"
        modeButtons.forEach { (choice, button) ->
            val selected = state.isConnected && state.ancMode == choice
            button.background = buttonSurface(selected)
            button.setTextColor(if (selected) Color.WHITE else Color.rgb(32, 41, 50))
            button.isSelected = selected
            button.isEnabled = state.isConnected
        }
    }
}

/** Owns the overlay window and removes it on timeout, outside touch or service teardown. */
internal class C30PopupOverlay(private val context: Context) {
    private val windows = context.getSystemService(WindowManager::class.java)
    private var card: C30PopupCard? = null
    private val timeout = Runnable { hide() }

    fun show(state: BudsUiState) {
        if (!Settings.canDrawOverlays(context)) return
        hide()
        val view = C30PopupCard(context) { hide() }
        view.render(state)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.BOTTOM }
        view.setOnTouchListener { _, event ->
            if (event.action == android.view.MotionEvent.ACTION_OUTSIDE) { hide(); true } else false
        }
        try {
            windows.addView(view, params)
            card = view
            view.translationY = context.dp(80).toFloat()
            view.animate().translationY(0f).setDuration(220).start()
            view.postDelayed(timeout, 4_500)
        } catch (_: WindowManager.BadTokenException) {
            // Permission may have changed while showing the card.
        } catch (_: SecurityException) {
        }
    }

    fun render(state: BudsUiState) { card?.render(state) }
    fun hide() {
        val view = card ?: return
        card = null
        view.removeCallbacks(timeout)
        windows.removeView(view)
    }
}

/** Notification entry point and permission-free dialog fallback. */
class C30PopupActivity : Activity() {
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val close = Runnable { finish() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Settings.canDrawOverlays(this)) {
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
        setFinishOnTouchOutside(true)
        handler.postDelayed(close, 4_500)
    }

    override fun onDestroy() {
        handler.removeCallbacks(close)
        super.onDestroy()
    }
}
