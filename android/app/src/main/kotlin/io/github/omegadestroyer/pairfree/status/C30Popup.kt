package io.github.omegadestroyer.pairfree.status

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import io.github.omegadestroyer.pairfree.hub
import io.github.omegadestroyer.pairfree.ui.C30MediaAssets

private fun Context.dp(value: Int) = (value * resources.displayMetrics.density + 0.5f).toInt()

/** Shared card for the service overlay and the dialog fallback. */
internal class C30PopupCard(context: Context, private val dismiss: () -> Unit) : LinearLayout(context) {
    private val levels = TextView(context)
    private val mode = TextView(context)

    init {
        orientation = VERTICAL
        setPadding(context.dp(20), context.dp(16), context.dp(20), context.dp(16))
        background = GradientDrawable().apply {
            setColor(Color.rgb(246, 247, 248))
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
        addView(mode)
        addView(levels)
        val row = LinearLayout(context)
        for ((label, action) in listOf<Pair<String, () -> Unit>>(
            "ANC" to { context.hub.c30Repository.setMode(BudsAncMode.ANC) },
            "Ambient" to { context.hub.c30Repository.setMode(BudsAncMode.AMBIENT) },
            "Off" to { context.hub.c30Repository.setMode(BudsAncMode.OFF) },
            "Reconnect" to { context.startService(Intent(context, StatusService::class.java).setAction(StatusService.ACTION_RECONNECT)); dismiss() },
        )) {
            row.addView(Button(context).apply {
                text = label
                textSize = 11f
                minWidth = 0
                minimumWidth = 0
                setPadding(0, 0, 0, 0)
                setOnClickListener { action() }
            }, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        }
        addView(row)
    }

    fun render(state: BudsUiState) {
        fun level(value: Int?) = value?.let { "$it%" } ?: "—"
        mode.text = if (state.isConnected) "SoundPEATS C30 · ${state.ancMode}" else "SoundPEATS C30 · Disconnected"
        levels.text = "L ${level(state.leftBattery)}     Case ${level(state.caseBattery)}     R ${level(state.rightBattery)}"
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
