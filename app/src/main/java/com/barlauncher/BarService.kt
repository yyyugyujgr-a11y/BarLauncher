package com.barlauncher

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout

class BarService : AccessibilityService() {
    companion object {
        var instance: BarService? = null
    }

    private val overlays = mutableListOf<View>()

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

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
        val pill = View(this)
        val bg = GradientDrawable()
        bg.setColor(Color.parseColor("#B3FFFFFF"))
        bg.cornerRadius = dp(3).toFloat()
        pill.background = bg
        box.addView(pill, FrameLayout.LayoutParams(dp(110), dp(5), Gravity.CENTER))

        var startY = 0f
        var done = false
        box.setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_DOWN) {
                startY = e.rawY
                done = false
            } else if (e.actionMasked == MotionEvent.ACTION_MOVE) {
                if (!done && (startY - e.rawY) > dp(50)) {
                    done = true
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
        addEdge(Gravity.LEFT, 1)
        addEdge(Gravity.RIGHT, -1)
        addHandle()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    }

    override fun onInterrupt() {
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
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
