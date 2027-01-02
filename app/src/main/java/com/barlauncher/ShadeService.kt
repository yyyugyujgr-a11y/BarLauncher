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
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ScrollView

class ShadeService : AccessibilityService() {
    companion object {
        var instance: ShadeService? = null
    }

    private var strip: View? = null
    private var bottomStrip: View? = null
    private var shadePanel: View? = null
    private var animatedContent: View? = null
    private var receiverOn = false
    private var closing = false
    private var notificationsVisible = false
    private val handler = Handler(Looper.getMainLooper())
    private val autoHide = Runnable {
        if (notificationsVisible) hideShade()
    }

    private val lockReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            updateLock()
            handler.postDelayed({ updateLock() }, 600L)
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

    private fun isLocked(): Boolean {
        return (getSystemService(KEYGUARD_SERVICE) as KeyguardManager)
            .isKeyguardLocked
    }

    private fun updateLock() {
        val locked = isLocked()
        strip?.visibility = if (locked) View.GONE else View.VISIBLE
        bottomStrip?.visibility = if (locked) View.GONE else View.VISIBLE
        if (locked) removeShadeImmediately()
    }

    private fun scheduleHide() {
        handler.removeCallbacks(autoHide)
        if (notificationsVisible && !closing) {
            handler.postDelayed(autoHide, 5000L)
        }
    }

    private fun removeShadeImmediately() {
        handler.removeCallbacks(autoHide)
        val root = shadePanel
        shadePanel = null
        val content = animatedContent
        animatedContent = null
        notificationsVisible = false
        closing = false
        content?.animate()?.cancel()
        root?.animate()?.cancel()
        if (root != null) {
            try {
                (getSystemService(WINDOW_SERVICE) as WindowManager).removeView(root)
            } catch (_: Exception) {
            }
        }
    }

    fun hideShade() {
        val root = shadePanel ?: return
        if (closing) return
        val content = animatedContent
        if (!notificationsVisible || content == null) {
            removeShadeImmediately()
            return
        }
        closing = true
        handler.removeCallbacks(autoHide)
        content.animate().cancel()
        root.animate().alpha(0f).setDuration(320L).start()
        content.pivotX = content.width / 2f
        content.pivotY = content.height.toFloat()
        content.animate()
            .translationY((content.height + dp(56)).toFloat())
            .scaleX(0.9f)
            .scaleY(0.96f)
            .setDuration(360L)
            .setInterpolator(AccelerateInterpolator(1.5f))
            .withEndAction {
                if (shadePanel === root) removeShadeImmediately()
            }
            .start()
    }

    private fun showShade(controlCenter: Boolean) {
        if (shadePanel != null || isLocked()) return
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val dm = realMetrics()
        val topM = dp(36)
        val maxH = (dm.heightPixels - topM - dp(40)).coerceAtLeast(dp(80))
        val panel = ShadePanel(this) { hideShade() }
        panel.setMode(controlCenter)
        val sv = object : ScrollView(this) {
            override fun onMeasure(w: Int, h: Int) {
                super.onMeasure(
                    w,
                    View.MeasureSpec.makeMeasureSpec(maxH, View.MeasureSpec.AT_MOST)
                )
            }
        }
        sv.isVerticalScrollBarEnabled = false
        sv.overScrollMode = View.OVER_SCROLL_NEVER
        sv.addView(panel)

        val root = object : FrameLayout(this) {
            override fun dispatchTouchEvent(event: MotionEvent): Boolean {
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    handler.removeCallbacks(autoHide)
                }
                val result = super.dispatchTouchEvent(event)
                if (event.actionMasked == MotionEvent.ACTION_UP ||
                    event.actionMasked == MotionEvent.ACTION_CANCEL
                ) {
                    scheduleHide()
                }
                return result
            }
        }
        root.setBackgroundColor(Color.parseColor("#66000000"))
        val slp: FrameLayout.LayoutParams
        if (controlCenter) {
            val width = minOf(dm.widthPixels * 78 / 100, dp(380))
            slp = FrameLayout.LayoutParams(
                width, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.RIGHT
            )
            slp.rightMargin = dp(8)
            slp.topMargin = topM
        } else {
            val width = minOf(dm.widthPixels - dp(16), dp(520))
            slp = FrameLayout.LayoutParams(
                width, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            )
            slp.bottomMargin = dp(32)
        }
        root.addView(sv, slp)
        root.setOnClickListener { hideShade() }
        sv.isClickable = true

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
        try {
            wm.addView(root, lp)
        } catch (_: Exception) {
            return
        }
        shadePanel = root
        animatedContent = sv
        notificationsVisible = !controlCenter
        closing = false
        if (!controlCenter) {
            root.alpha = 0f
            sv.visibility = View.INVISIBLE
            sv.post {
                if (shadePanel === root && !closing) {
                    sv.translationY = (sv.height + dp(56)).toFloat()
                    sv.scaleX = 0.96f
                    sv.scaleY = 0.98f
                    sv.pivotX = sv.width / 2f
                    sv.pivotY = sv.height.toFloat()
                    sv.visibility = View.VISIBLE
                    root.animate().alpha(1f).setDuration(220L).start()
                    sv.animate()
                        .translationY(0f)
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(420L)
                        .setInterpolator(DecelerateInterpolator(1.8f))
                        .withEndAction { scheduleHide() }
                        .start()
                }
            }
        }
    }

    private fun addGestureStrip(bottom: Boolean) {
        if ((bottom && bottomStrip != null) || (!bottom && strip != null)) return
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val view = View(this)
        var startY = 0f
        var startX = 0f
        var done = false
        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startY = event.rawY
                    startX = event.rawX
                    done = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val vertical = if (bottom) startY - event.rawY else event.rawY - startY
                    val horizontal = kotlin.math.abs(event.rawX - startX)
                    if (!done && vertical > dp(40) && vertical > horizontal) {
                        done = true
                        showShade(!bottom)
                    }
                }
            }
            true
        }
        val lp = WindowManager.LayoutParams(
            if (bottom) realMetrics().widthPixels / 2 else ViewGroup.LayoutParams.MATCH_PARENT,
            dp(if (bottom) 14 else 26),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = if (bottom) Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL else Gravity.TOP
        try {
            wm.addView(view, lp)
            if (bottom) bottomStrip = view else strip = view
        } catch (_: Exception) {
        }
    }

    override fun onServiceConnected() {
        instance = this
        addGestureStrip(false)
        addGestureStrip(true)
        if (!receiverOn) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            registerReceiver(lockReceiver, filter)
            receiverOn = true
        }
        updateLock()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) updateLock()
    }

    override fun onInterrupt() {
        removeShadeImmediately()
    }

    private fun cleanUp() {
        if (instance === this) instance = null
        handler.removeCallbacksAndMessages(null)
        removeShadeImmediately()
        if (receiverOn) {
            try {
                unregisterReceiver(lockReceiver)
            } catch (_: Exception) {
            }
            receiverOn = false
        }
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        for (view in listOfNotNull(strip, bottomStrip)) {
            try {
                wm.removeView(view)
            } catch (_: Exception) {
            }
        }
        strip = null
        bottomStrip = null
    }

    override fun onUnbind(intent: Intent?): Boolean {
        cleanUp()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cleanUp()
        super.onDestroy()
    }
}
