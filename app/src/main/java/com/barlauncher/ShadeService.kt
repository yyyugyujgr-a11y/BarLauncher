package com.barlauncher

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout

class ShadeService : AccessibilityService() {
    companion object {
        var instance: ShadeService? = null
    }

    private var strip: View? = null
    private var shadePanel: View? = null
    private var receiverOn = false
    private val handler = Handler(Looper.getMainLooper())

    private val lockReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            updateLock()
            handler.postDelayed({ updateLock() }, 600)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun realMetrics(): DisplayMetrics {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(dm)
        return dm
    }

    private fun updateLock() {
        val km = getSystemService(KEYGUARD_SERVICE) as KeyguardManager
        val locked = km.isKeyguardLocked
        strip?.visibility = if (locked) View.GONE else View.VISIBLE
        if (locked) hideShade()
    }

    fun hideShade() {
        val s = shadePanel ?: return
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        try {
            wm.removeView(s)
        } catch (e: Exception) {
        }
        shadePanel = null
    }

    private fun showShade(controlCenter: Boolean) {
        if (shadePanel != null) return
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val dm = realMetrics()
        val topM = dp(36)
        val maxH = dm.heightPixels - topM - dp(24)
        val panel = ShadePanel(this) { hideShade() }
        panel.setMode(controlCenter)
        val sv = object : android.widget.ScrollView(this) {
            override fun onMeasure(w: Int, h: Int) {
                super.onMeasure(w, View.MeasureSpec.makeMeasureSpec(maxH, View.MeasureSpec.AT_MOST))
            }
        }
        sv.isVerticalScrollBarEnabled = false
        sv.overScrollMode = View.OVER_SCROLL_NEVER
        sv.addView(panel)
        val root = FrameLayout(this)
        root.setBackgroundColor(Color.parseColor("#66000000"))
        val slp: FrameLayout.LayoutParams
        if (controlCenter) {
            val w = minOf(dm.widthPixels * 78 / 100, dp(380))
            slp = FrameLayout.LayoutParams(w, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.RIGHT)
            slp.rightMargin = dp(8)
        } else {
            val w = minOf(dm.widthPixels - dp(16), dp(520))
            slp = FrameLayout.LayoutParams(w, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL)
        }
        slp.topMargin = topM
        root.addView(sv, slp)
        root.setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_UP) hideShade()
            true
        }
        val lp = WindowManager.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP
        wm.addView(root, lp)
        shadePanel = root
    }

    private fun addTopStrip() {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val v = View(this)
        var startY = 0f
        var startX = 0f
        var done = false
        v.setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_DOWN) {
                startY = e.rawY
                startX = e.rawX
                done = false
            } else if (e.actionMasked == MotionEvent.ACTION_MOVE) {
                if (!done && e.rawY - startY > dp(40)) {
                    done = true
                    val w = realMetrics().widthPixels
                    showShade(startX > w * 0.6f)
                }
            }
            true
        }
        val lp = WindowManager.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(26),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP
        wm.addView(v, lp)
        strip = v
    }

    override fun onServiceConnected() {
        instance = this
        addTopStrip()
        if (!receiverOn) {
            val f = IntentFilter()
            f.addAction(Intent.ACTION_SCREEN_OFF)
            f.addAction(Intent.ACTION_SCREEN_ON)
            f.addAction(Intent.ACTION_USER_PRESENT)
            registerReceiver(lockReceiver, f)
            receiverOn = true
        }
        updateLock()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        updateLock()
    }

    override fun onInterrupt() {
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        if (receiverOn) {
            try {
                unregisterReceiver(lockReceiver)
            } catch (e: Exception) {
            }
            receiverOn = false
        }
        hideShade()
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        strip?.let {
            try {
                wm.removeView(it)
            } catch (e: Exception) {
            }
        }
        strip = null
        return super.onUnbind(intent)
    }
}
