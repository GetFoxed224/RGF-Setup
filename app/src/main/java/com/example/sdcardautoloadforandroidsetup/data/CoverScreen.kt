package com.example.sdcardautoloadforandroidsetup.data

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

/**
 * The "hands off" cover shown over the apps while Set Up drives them: a black screen with the
 * current step. It is the tap helper's own overlay window, so it needs no extra permission. It
 * passes every touch through (and the tap helper skips it when reading the screen). A small
 * "Hold to hide" tab in the corner takes it away. Views are only touched on the main thread, and
 * it removes itself if nothing updates it for [TIMEOUT_MS].
 */
@SuppressLint("StaticFieldLeak") // the views are dropped when the cover goes or the service changes
object CoverScreen {
    private const val TIMEOUT_MS = 45 * 60_000L
    private val main = Handler(Looper.getMainLooper())
    private var owner: TapHelperService? = null
    private var windows: WindowManager? = null
    private val views = mutableListOf<View>()
    private var label: TextView? = null
    private var tab: View? = null
    @Volatile private var active = false
    /** The tab's place on screen (left, top, right, bottom), or null. */
    @Volatile private var tabBounds: IntArray? = null
    private val timeout = Runnable { removeViews() }

    /** A run starts: the cover may be shown. */
    fun begin() { active = true }

    /** A run ended: nothing shows it again until [begin], even if a late [show] is still queued. */
    fun end() { active = false; hide() }

    fun show(text: String) {
        if (!active) return
        main.post {
            if (!active) return@post
            val s = TapHelper.service
            if (s == null) { removeViews(); return@post }
            if (owner !== s) removeViews()
            if (views.isEmpty()) try { build(s) } catch (_: Exception) { removeViews() }
            label?.text = com.example.sdcardautoloadforandroidsetup.ui.Phrases.translate(s, text)
            main.removeCallbacks(timeout)
            main.postDelayed(timeout, TIMEOUT_MS)
        }
    }

    /** Takes the cover away for now (a step needs the user). */
    fun hide() { main.post { removeViews() } }

    @SuppressLint("SetTextI18n")
    private fun build(s: TapHelperService) {
        val w = s.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        owner = s
        windows = w
        val col = LinearLayout(s)
        col.orientation = LinearLayout.VERTICAL
        col.gravity = Gravity.CENTER
        col.setBackgroundColor(Color.argb(240, 0, 0, 0))
        col.setPadding(48, 48, 48, 48)
        col.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        val title = TextView(s)
        title.text = com.example.sdcardautoloadforandroidsetup.ui.Phrases.translate(s, "Hands off. Setting up your handheld")
        title.setTextColor(Color.rgb(0xF5, 0xC4, 0x51))
        title.textSize = 22f
        title.gravity = Gravity.CENTER
        col.addView(title)
        val l = TextView(s)
        l.setTextColor(Color.rgb(0xF2, 0xEA, 0xDA))
        l.textSize = 15f
        l.gravity = Gravity.CENTER
        l.setPadding(0, 24, 0, 0)
        col.addView(l)
        w.addView(col, params(false, WindowManager.LayoutParams.MATCH_PARENT))
        views.add(col)
        label = l
        val t = TextView(s)
        t.text = com.example.sdcardautoloadforandroidsetup.ui.Phrases.translate(s, "Hold to hide")
        t.setTextColor(Color.rgb(0xBF, 0xB2, 0x95))
        t.textSize = 12f
        t.setBackgroundColor(Color.argb(200, 0x22, 0x1D, 0x13))
        t.setPadding(20, 12, 20, 12)
        t.setOnLongClickListener { active = false; hide(); true }
        t.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        t.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            val at = IntArray(2)
            v.getLocationOnScreen(at)
            tabBounds = intArrayOf(at[0], at[1], at[0] + v.width, at[1] + v.height)
        }
        val p = params(true, WindowManager.LayoutParams.WRAP_CONTENT)
        p.gravity = Gravity.BOTTOM or Gravity.START
        w.addView(t, p)
        views.add(t)
        tab = t
    }

    private fun params(touchable: Boolean, size: Int) = WindowManager.LayoutParams(
        size, size, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or (if (touchable) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE),
        PixelFormat.TRANSLUCENT
    )

    private fun removeViews() {
        main.removeCallbacks(timeout)
        for (v in views) try { windows?.removeViewImmediate(v) } catch (_: Exception) {}
        views.clear()
        label = null; tab = null; tabBounds = null; owner = null; windows = null
    }

    /** True if the "Hold to hide" tab sits at this point (a tap there must not be swallowed by it). */
    fun tabContains(x: Float, y: Float): Boolean =
        tabBounds?.let { x >= it[0] && x <= it[2] && y >= it[1] && y <= it[3] } == true

    /** Lets touches through the tab for a moment, so a scripted tap at its spot reaches the app beneath. */
    fun clearTabFor(ms: Long) {
        main.post { setTabTouchable(false) }
        main.postDelayed({ setTabTouchable(true) }, ms)
    }

    private fun setTabTouchable(on: Boolean) {
        val t = tab ?: return
        val p = t.layoutParams as? WindowManager.LayoutParams ?: return
        val f = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        p.flags = if (on) p.flags and f.inv() else p.flags or f
        try { windows?.updateViewLayout(t, p) } catch (_: Exception) {}
    }
}
