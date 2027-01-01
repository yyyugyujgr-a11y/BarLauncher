package com.barlauncher

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

class BarService : AccessibilityService() {
    companion object {
        var instance: BarService? = null
    }

    private val overlays = mutableListOf<View>()
    private var music: MediaBar? = null
    private var appsPanel: View? = null
    private var quickPanel: View? = null
    private var pill: View? = null
    private val recent = mutableListOf<String>()
    private val handler = Handler(Looper.getMainLooper())
    private val hideTask = Runnable { hideMusic() }
    private val hideAppsTask = Runnable { hideApps() }
    private val hideQuickTask = Runnable { hideQuick() }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun refreshHandle() {
        pill?.visibility = if (Prefs.handleVisible(this)) View.VISIBLE else View.INVISIBLE
    }

    private fun hideMusic() {
        handler.removeCallbacks(hideTask)
        val m = music ?: return
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        try {
            wm.removeView(m)
        } catch (e: Exception) {
        }
        music = null
    }

    private fun hideApps() {
        handler.removeCallbacks(hideAppsTask)
        val p = appsPanel ?: return
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        try {
            wm.removeView(p)
        } catch (e: Exception) {
        }
        appsPanel = null
    }

    private fun hideQuick() {
        handler.removeCallbacks(hideQuickTask)
        val q = quickPanel ?: return
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        try {
            wm.removeView(q)
        } catch (e: Exception) {
        }
        quickPanel = null
    }

    private fun toggleQuick() {
        if (quickPanel != null) {
            hideQuick()
            return
        }
        hideMusic()
        hideApps()
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val panel = QuickPanel(this) { hideQuick() }
        panel.setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_OUTSIDE) hideQuick()
            false
        }
        val lp = WindowManager.LayoutParams(
            resources.displayMetrics.widthPixels - dp(32),
            ViewGroup.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        lp.y = dp(40)
        wm.addView(panel, lp)
        quickPanel = panel
        handler.postDelayed(hideQuickTask, 10000)
    }

    private fun toggleMusic() {
        if (music != null) {
            hideMusic()
            return
        }
        hideApps()
        hideQuick()
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val bar = MediaBar(this)
        val lp = WindowManager.LayoutParams(
            resources.displayMetrics.widthPixels - dp(32),
            ViewGroup.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        lp.y = dp(40)
        wm.addView(bar, lp)
        music = bar
        handler.postDelayed(hideTask, Prefs.musicSeconds(this) * 1000L)
    }

    private fun showApps() {
        hideMusic()
        hideApps()
        hideQuick()
        val pm = packageManager
        val circle = Prefs.circleIcons(this)
        val labels = Prefs.showLabels(this)
        val panel = LinearLayout(this)
        panel.orientation = LinearLayout.HORIZONTAL
        panel.gravity = Gravity.CENTER
        panel.setPadding(dp(12), dp(10), dp(12), dp(10))
        val bg = GradientDrawable()
        bg.setColor(Color.argb(Prefs.panelOpacity(this) * 255 / 100, 34, 34, 34))
        bg.cornerRadius = dp(24).toFloat()
        panel.background = bg

        var count = 0
        for (p in recent.take(Prefs.appsCount(this))) {
            try {
                val label = pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString()
                val icon = ImageView(this)
                icon.setImageDrawable(pm.getApplicationIcon(p))
                icon.outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: Outline) {
                        if (circle) {
                            outline.setOval(0, 0, view.width, view.height)
                        } else {
                            outline.setRoundRect(0, 0, view.width, view.height, dp(11).toFloat())
                        }
                    }
                }
                icon.clipToOutline = true
                val cell = LinearLayout(this)
                cell.orientation = LinearLayout.VERTICAL
                cell.gravity = Gravity.CENTER_HORIZONTAL
                cell.setPadding(dp(4), dp(2), dp(4), dp(2))
                cell.addView(icon, LinearLayout.LayoutParams(dp(46), dp(46)))
                if (labels) {
                    val name = TextView(this)
                    name.text = label
                    name.setTextColor(Color.WHITE)
                    name.textSize = 10f
                    name.maxLines = 1
                    name.ellipsize = TextUtils.TruncateAt.END
                    name.gravity = Gravity.CENTER
                    cell.addView(name, LinearLayout.LayoutParams(dp(56), ViewGroup.LayoutParams.WRAP_CONTENT))
                }
                cell.setOnClickListener {
                    val i = pm.getLaunchIntentForPackage(p)
                    hideApps()
                    if (i != null) {
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        startActivity(i)
                    }
                }
                panel.addView(cell)
                count++
            } catch (e: Exception) {
            }
        }
        if (count == 0) {
            val t = TextView(this)
            t.text = "لا توجد تطبيقات بعد"
            t.setTextColor(Color.WHITE)
            t.textSize = 13f
            panel.addView(t)
        }
        panel.setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_OUTSIDE) hideApps()
            false
        }

        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val lp = WindowManager.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        lp.y = dp(40)
        wm.addView(panel, lp)
        appsPanel = panel
        handler.postDelayed(hideAppsTask, 8000)
    }

    private fun addEdge(side: Int, inward: Int) {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val v = View(this)
        var startX = 0f
        var done = false
        v.setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_DOWN) {
                startX = e.rawX
                done = false
            } else if (e.actionMasked == MotionEvent.ACTION_MOVE) {
                if (!done && (e.rawX - startX) * inward > dp(60)) {
                    done = true
                    performGlobalAction(GLOBAL_ACTION_BACK)
                }
            }
            true
        }
        val lp = WindowManager.LayoutParams(
            dp(16),
            dp(300),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = side or Gravity.CENTER_VERTICAL
        wm.addView(v, lp)
        overlays.add(v)
    }

    private fun addHandle() {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val box = FrameLayout(this)
        val p = View(this)
        val bg = GradientDrawable()
        bg.setColor(Color.parseColor("#B3FFFFFF"))
        bg.cornerRadius = dp(3).toFloat()
        p.background = bg
        box.addView(p, FrameLayout.LayoutParams(dp(110), dp(5), Gravity.CENTER))
        pill = p
        refreshHandle()

        var startY = 0f
        var done = false
        var moved = false

        val detector = GestureDetector(
            this,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                    if (!done && !moved) toggleQuick()
                    return true
                }

                override fun onDoubleTap(e: MotionEvent): Boolean {
                    if (!done && !moved) toggleMusic()
                    return true
                }

                override fun onLongPress(e: MotionEvent) {
                    if (!done && !moved) showApps()
                }
            }
        )

        box.setOnTouchListener { _, e ->
            detector.onTouchEvent(e)
            if (e.actionMasked == MotionEvent.ACTION_DOWN) {
                startY = e.rawY
                done = false
                moved = false
            } else if (e.actionMasked == MotionEvent.ACTION_MOVE) {
                val up = startY - e.rawY
                if (Math.abs(up) > dp(8)) moved = true
                if (!done && up > dp(Prefs.swipeDistance(this))) {
                    done = true
                    hideMusic()
                    hideApps()
                    hideQuick()
                    performGlobalAction(GLOBAL_ACTION_HOME)
                }
            }
            true
        }
        val lp = WindowManager.LayoutParams(
            dp(200),
            dp(28),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        wm.addView(box, lp)
        overlays.add(box)
    }

    override fun onServiceConnected() {
        instance = this
        val info = serviceInfo
        info.eventTypes = info.eventTypes or AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        serviceInfo = info
        addEdge(Gravity.LEFT, 1)
        addEdge(Gravity.RIGHT, -1)
        addHandle()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        refreshHandle()
        val p = event.packageName?.toString() ?: return
        if (p == packageName) return
        if (packageManager.getLaunchIntentForPackage(p) == null) return
        recent.remove(p)
        recent.add(0, p)
        while (recent.size > 8) recent.removeAt(recent.size - 1)
    }

    override fun onInterrupt() {
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        pill = null
        hideMusic()
        hideApps()
        hideQuick()
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        for (v in overlays) {
            try {
                wm.removeView(v)
            } catch (e: Exception) {
            }
        }
        overlays.clear()
        return super.onUnbind(intent)
    }
}
