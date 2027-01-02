package com.barlauncher

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Display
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
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader

class BarService : AccessibilityService() {
    companion object {
        var instance: BarService? = null
    }

    private val overlays = mutableListOf<View>()
    private var music: MediaBar? = null
    private var appsPanel: View? = null
    private var quickPanel: View? = null
    private var resultPanel: View? = null
    private var shadePanel: View? = null
    private var pill: View? = null
    private var receiverOn = false
    private val recent = mutableListOf<String>()
    private val handler = Handler(Looper.getMainLooper())
    private val hideTask = Runnable { hideMusic() }
    private val hideAppsTask = Runnable { hideApps() }
    private val hideQuickTask = Runnable { hideQuick() }
    private val hideResultTask = Runnable { hideResult() }

    private val lockReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            updateLock()
            handler.postDelayed({ updateLock() }, 600)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun updateLock() {
        val km = getSystemService(KEYGUARD_SERVICE) as KeyguardManager
        val locked = km.isKeyguardLocked
        for (v in overlays) {
            v.visibility = if (locked) View.GONE else View.VISIBLE
        }
        if (locked) {
            hideMusic()
            hideApps()
            hideQuick()
            hideResult()
            hideShade()
        }
    }

    private fun refreshHandle() {
        pill?.visibility = if (Prefs.handleVisible(this)) View.VISIBLE else View.INVISIBLE
    }

    private fun hideShade() {
        val s = shadePanel ?: return
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        try {
            wm.removeView(s)
        } catch (e: Exception) {
        }
        shadePanel = null
    }

    private fun showShade() {
        if (shadePanel != null) return
        hideMusic()
        hideApps()
        hideQuick()
        hideResult()
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val dm = resources.displayMetrics
        val maxH = dm.heightPixels * 78 / 100
        val panel = ShadePanel(this) { hideShade() }
        val sv = object : android.widget.ScrollView(this) {
            override fun onMeasure(w: Int, h: Int) {
                super.onMeasure(w, View.MeasureSpec.makeMeasureSpec(maxH, View.MeasureSpec.AT_MOST))
            }
        }
        sv.isVerticalScrollBarEnabled = false
        sv.addView(panel)
        val root = FrameLayout(this)
        root.setBackgroundColor(Color.parseColor("#66000000"))
        val slp = FrameLayout.LayoutParams(
            dm.widthPixels - dp(16),
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.CENTER_HORIZONTAL
        )
        slp.topMargin = dp(36)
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
        var done = false
        v.setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_DOWN) {
                startY = e.rawY
                done = false
            } else if (e.actionMasked == MotionEvent.ACTION_MOVE) {
                if (!done && e.rawY - startY > dp(40)) {
                    done = true
                    showShade()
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
        overlays.add(v)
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

    private fun hideResult() {
        handler.removeCallbacks(hideResultTask)
        val r = resultPanel ?: return
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        try {
            wm.removeView(r)
        } catch (e: Exception) {
        }
        resultPanel = null
    }

    private fun showResult(text: String, pass: String?) {
        hideResult()
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val t = TextView(this)
        t.text = text
        t.textSize = 16f
        t.setTextColor(Color.WHITE)
        t.gravity = Gravity.CENTER
        t.setPadding(dp(20), dp(16), dp(20), dp(16))
        val bg = GradientDrawable()
        bg.setColor(Color.parseColor("#EE1C1C1E"))
        bg.cornerRadius = dp(24).toFloat()
        bg.setStroke(dp(1), Color.parseColor("#33FFFFFF"))
        t.background = bg
        t.setOnClickListener {
            if (pass != null && pass.isNotEmpty()) {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("wifi", pass))
            }
            hideResult()
        }
        val lp = WindowManager.LayoutParams(
            resources.displayMetrics.widthPixels - dp(32),
            ViewGroup.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.CENTER
        wm.addView(t, lp)
        resultPanel = t
        handler.postDelayed(hideResultTask, 20000)
    }

    private fun parseWifi(raw: String): Pair<String, String>? {
        if (!raw.startsWith("WIFI:")) return null
        val body = raw.substring(5)
        val map = HashMap<String, String>()
        val key = StringBuilder()
        val value = StringBuilder()
        var inValue = false
        var i = 0
        while (i < body.length) {
            val ch = body[i]
            if (ch == '\\' && i + 1 < body.length) {
                (if (inValue) value else key).append(body[i + 1])
                i += 2
                continue
            }
            if (!inValue && ch == ':') {
                inValue = true
            } else if (inValue && ch == ';') {
                map[key.toString()] = value.toString()
                key.clear()
                value.clear()
                inValue = false
            } else if (!inValue && ch == ';') {
                key.clear()
            } else {
                (if (inValue) value else key).append(ch)
            }
            i++
        }
        val name = map["S"] ?: return null
        return Pair(name, map["P"] ?: "")
    }

    private fun decodeQr(bmp: Bitmap): String? {
        return try {
            val w = bmp.width
            val h = bmp.height
            val px = IntArray(w * h)
            bmp.getPixels(px, 0, w, 0, 0, w, h)
            val src = RGBLuminanceSource(w, h, px)
            val bb = BinaryBitmap(HybridBinarizer(src))
            val hints = HashMap<DecodeHintType, Any>()
            hints[DecodeHintType.TRY_HARDER] = true
            QRCodeReader().decode(bb, hints).text
        } catch (e: Exception) {
            null
        }
    }

    fun readQr() {
        hideShade()
        hideQuick()
        hideMusic()
        hideApps()
        hideResult()
        if (Build.VERSION.SDK_INT < 30) {
            showResult("هذه الميزة تحتاج أندرويد 11 أو أحدث", null)
            return
        }
        handler.postDelayed({
            try {
                takeScreenshot(
                    Display.DEFAULT_DISPLAY,
                    mainExecutor,
                    object : TakeScreenshotCallback {
                        override fun onSuccess(result: ScreenshotResult) {
                            val hb = result.hardwareBuffer
                            val hw = Bitmap.wrapHardwareBuffer(hb, result.colorSpace)
                            val bmp = hw?.copy(Bitmap.Config.ARGB_8888, false)
                            hb.close()
                            if (bmp == null) {
                                showResult("تعذر التقاط الشاشة", null)
                                return
                            }
                            Thread {
                                val text = decodeQr(bmp)
                                handler.post {
                                    if (text == null) {
                                        showResult("لم أجد رمز QR على الشاشة", null)
                                    } else {
                                        val w = parseWifi(text)
                                        if (w != null) {
                                            val p = if (w.second.isEmpty()) "(بدون كلمة سر)" else w.second
                                            showResult(
                                                "الشبكة: " + w.first + "\nكلمة السر: " + p + "\n\n(اضغط لنسخ الكلمة وإغلاق النافذة)",
                                                w.second
                                            )
                                        } else {
                                            showResult(text, text)
                                        }
                                    }
                                }
                            }.start()
                        }

                        override fun onFailure(errorCode: Int) {
                            showResult("فشل التقاط الشاشة، رمز الخطأ: " + errorCode, null)
                        }
                    }
                )
            } catch (e: Exception) {
                showResult("خطأ: " + (e.message ?: ""), null)
            }
        }, 500)
    }

    private fun toggleQuick() {
        if (quickPanel != null) {
            hideQuick()
            return
        }
        hideShade()
        hideMusic()
        hideApps()
        hideResult()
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
        hideShade()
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
        hideShade()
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
                    hideShade()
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
        if (receiverOn) {
            try {
                unregisterReceiver(lockReceiver)
            } catch (e: Exception) {
            }
            receiverOn = false
        }
        hideShade()
        hideMusic()
        hideApps()
        hideQuick()
        hideResult()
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
