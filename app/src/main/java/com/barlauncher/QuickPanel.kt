package com.barlauncher

import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class VSlider(
    context: Context,
    private val icon: String,
    private var value: Int,
    private val onChange: (Int) -> Unit
) : View(context) {
    private val d = context.resources.displayMetrics.density
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#4D3A3A3C") }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F2FFFFFF") }
    private val path = Path()

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val r = 28f * d
        path.reset()
        path.addRoundRect(RectF(0f, 0f, w, h), r, r, Path.Direction.CW)
        c.save()
        c.clipPath(path)
        c.drawRect(0f, 0f, w, h, bgPaint)
        val top = h * (1f - value / 100f)
        c.drawRect(0f, top, w, h, fillPaint)
        c.restore()
        val iconCenterY = h - 31f * d
        val over = top < iconCenterY
        c.save()
        c.translate(w / 2f - 13f * d, h - 44f * d)
        Ico.draw(c, icon, 26f * d, if (over) Color.parseColor("#1C1C1E") else Color.WHITE)
        c.restore()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                val p = (100f * (1f - e.y / height)).toInt().coerceIn(0, 100)
                if (p != value) {
                    value = p
                    invalidate()
                    onChange(p)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return true
    }
}

class LiquidSlider(
    context: Context,
    private val icon: String,
    private var value: Int,
    private val warm: Boolean,
    private val onChange: (Int) -> Unit
) : View(context) {
    private val d = context.resources.displayMetrics.density
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#4D3A3A3C") }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = 24f * d
        isFakeBoldText = true
        setShadowLayer(4f * d, 0f, 0f, Color.parseColor("#66000000"))
    }
    private val clip = Path()
    private val wave = Path()
    private var phase = 0f
    private var amp = 3f * d
    private var ampTarget = 3f * d

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val top = if (warm) Color.parseColor("#FFD60A") else Color.parseColor("#64D2FF")
        val bottom = if (warm) Color.parseColor("#FF9F0A") else Color.parseColor("#0A84FF")
        fillPaint.shader = android.graphics.LinearGradient(
            0f, 0f, 0f, h.toFloat(), top, bottom, android.graphics.Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val r = 28f * d
        clip.reset()
        clip.addRoundRect(RectF(0f, 0f, w, h), r, r, Path.Direction.CW)
        c.save()
        c.clipPath(clip)
        c.drawRect(0f, 0f, w, h, bgPaint)
        amp += (ampTarget - amp) * 0.1f
        val top = h * (1f - value / 100f)
        wave.reset()
        wave.moveTo(0f, h)
        wave.lineTo(0f, top)
        var x = 0f
        while (x <= w) {
            val y = top + Math.sin((x / w * 2.4f * Math.PI) + phase).toFloat() * amp
            wave.lineTo(x, y)
            x += 6f
        }
        wave.lineTo(w, h)
        wave.close()
        c.drawPath(wave, fillPaint)
        c.restore()
        c.drawText(value.toString(), w / 2f, h * 0.2f, textPaint)
        c.save()
        c.translate(w / 2f - 13f * d, h - 44f * d)
        Ico.draw(c, icon, 26f * d, Color.WHITE)
        c.restore()
        phase += 0.05f
        postInvalidateOnAnimation()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                ampTarget = 7f * d
                val p = (100f * (1f - e.y / height)).toInt().coerceIn(0, 100)
                if (p != value) {
                    value = p
                    onChange(p)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                ampTarget = 3f * d
            }
        }
        return true
    }
}

class QuickPanel(context: Context, private val onClose: () -> Unit) : LinearLayout(context) {
    private var torchOn = false
    private val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val msm = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val comp = ComponentName(context, MediaListener::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var mediaTitle: TextView? = null
    private var mediaPlay: IconView? = null
    private var askedWrite = false

    private val ticker = object : Runnable {
        override fun run() {
            refreshMedia()
            handler.postDelayed(this, 1000)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    init {
        orientation = VERTICAL
        setPadding(dp(2), dp(2), dp(2), dp(2))
        build()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        handler.post(ticker)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        handler.removeCallbacks(ticker)
    }

    private fun say(msg: String) {
        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
    }

    private fun launch(i: Intent) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(i)
        } catch (e: Exception) {
            try {
                val s = Intent(Settings.ACTION_SETTINGS)
                s.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(s)
            } catch (e2: Exception) {
            }
        }
        onClose()
    }

    private fun open(action: String) {
        launch(Intent(action))
    }

    private fun global(action: Int) {
        onClose()
        handler.postDelayed({ BarService.instance?.performGlobalAction(action) }, 400)
    }

    private fun openCalculator() {
        val pm = context.packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val found = try {
            pm.queryIntentActivities(main, 0).firstOrNull {
                val p = it.activityInfo.packageName.lowercase()
                val n = it.loadLabel(pm).toString().lowercase()
                p.contains("calc") || n.contains("calc") || n.contains("حاسب")
            }
        } catch (e: Exception) {
            null
        }
        if (found != null) {
            val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            i.setClassName(found.activityInfo.packageName, found.activityInfo.name)
            launch(i)
        } else {
            say("لم أجد تطبيق الآلة الحاسبة")
            onClose()
        }
    }

    private fun btOn(): Boolean {
        return try {
            BluetoothAdapter.getDefaultAdapter()?.isEnabled == true
        } catch (e: Exception) {
            false
        }
    }

    private fun wifiOn(): Boolean {
        return try {
            (context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).isWifiEnabled
        } catch (e: Exception) {
            false
        }
    }

    private fun airplaneOn(): Boolean {
        return try {
            Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
        } catch (e: Exception) {
            false
        }
    }

    private fun toggleBt() {
        try {
            val a = BluetoothAdapter.getDefaultAdapter()
            if (a != null) {
                if (a.isEnabled) a.disable() else a.enable()
            }
        } catch (e: Exception) {
        }
        handler.postDelayed({ build() }, 700)
    }

    private fun connectBt(d: BluetoothDevice) {
        try {
            d.javaClass.getMethod("connect").invoke(d)
            say("جارٍ الاتصال بـ " + (d.name ?: ""))
        } catch (e: Exception) {
            say("النظام يمنع الاتصال من هنا، سأفتح إعدادات البلوتوث")
            open(Settings.ACTION_BLUETOOTH_SETTINGS)
        }
    }

    private fun showBtList() {
        onClose()
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val a = try {
            BluetoothAdapter.getDefaultAdapter()
        } catch (e: Exception) {
            null
        }
        val root = FrameLayout(context)
        root.setBackgroundColor(Color.parseColor("#66000000"))
        var added = true
        val close = {
            if (added) {
                added = false
                try {
                    wm.removeView(root)
                } catch (e: Exception) {
                }
            }
        }
        root.setOnClickListener { close() }

        val box = LinearLayout(context)
        box.orientation = VERTICAL
        box.setPadding(dp(16), dp(14), dp(16), dp(14))
        val bg = GradientDrawable()
        bg.setColor(Color.parseColor("#F01C1C1E"))
        bg.cornerRadius = dp(24).toFloat()
        bg.setStroke(dp(1), Color.parseColor("#33FFFFFF"))
        box.background = bg
        box.setOnClickListener { }

        val head = LinearLayout(context)
        head.orientation = HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        val title = TextView(context)
        title.text = "بلوتوث"
        title.textSize = 17f
        title.setTextColor(Color.WHITE)
        head.addView(title, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        val sw = TextView(context)
        sw.text = if (btOn()) "إيقاف" else "تشغيل"
        sw.textSize = 14f
        sw.setTextColor(Color.parseColor("#4DD0C4"))
        sw.setPadding(dp(12), dp(8), dp(12), dp(8))
        sw.setOnClickListener {
            toggleBt()
            close()
        }
        head.addView(sw)
        box.addView(head)

        val list = LinearLayout(context)
        list.orientation = VERTICAL
        val devices = try {
            a?.bondedDevices?.toList() ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
        if (!btOn()) {
            val t = TextView(context)
            t.text = "البلوتوث مطفأ"
            t.setTextColor(Color.parseColor("#B3FFFFFF"))
            t.setPadding(0, dp(12), 0, dp(12))
            list.addView(t)
        } else if (devices.isEmpty()) {
            val t = TextView(context)
            t.text = "لا توجد أجهزة مقترنة"
            t.setTextColor(Color.parseColor("#B3FFFFFF"))
            t.setPadding(0, dp(12), 0, dp(12))
            list.addView(t)
        } else {
            for (d in devices) {
                val r = LinearLayout(context)
                r.orientation = HORIZONTAL
                r.gravity = Gravity.CENTER_VERTICAL
                r.setPadding(dp(12), dp(12), dp(12), dp(12))
                val rb = GradientDrawable()
                rb.setColor(Color.parseColor("#26FFFFFF"))
                rb.cornerRadius = dp(14).toFloat()
                r.background = rb
                val n = TextView(context)
                n.text = d.name ?: d.address
                n.setTextColor(Color.WHITE)
                n.textSize = 15f
                r.addView(n, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
                val c = TextView(context)
                c.text = "اتصال"
                c.textSize = 13f
                c.setTextColor(Color.parseColor("#4DD0C4"))
                r.addView(c)
                r.setOnClickListener {
                    connectBt(d)
                    close()
                }
                val lp = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
                lp.topMargin = dp(8)
                list.addView(r, lp)
            }
        }
        val sv = ScrollView(context)
        sv.addView(list)
        box.addView(sv, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        val blp = FrameLayout.LayoutParams(
            minOf(context.resources.displayMetrics.widthPixels - dp(48), dp(360)),
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        )
        root.addView(box, blp)

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        try {
            wm.addView(root, lp)
        } catch (e: Exception) {
            open(Settings.ACTION_BLUETOOTH_SETTINGS)
        }
    }

    private fun toggleTorch() {
        try {
            val id = cm.cameraIdList.firstOrNull {
                cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (id != null) {
                torchOn = !torchOn
                cm.setTorchMode(id, torchOn)
            }
        } catch (e: Exception) {
            torchOn = false
        }
        build()
    }

    private fun cycleSound() {
        try {
            am.ringerMode = when (am.ringerMode) {
                AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
                AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
                else -> AudioManager.RINGER_MODE_NORMAL
            }
        } catch (e: Exception) {
        }
        build()
    }

    private fun dndOn(): Boolean {
        return try {
            nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        } catch (e: Exception) {
            false
        }
    }

    private fun toggleDnd() {
        if (nm.isNotificationPolicyAccessGranted) {
            try {
                nm.setInterruptionFilter(
                    if (dndOn()) NotificationManager.INTERRUPTION_FILTER_ALL
                    else NotificationManager.INTERRUPTION_FILTER_PRIORITY
                )
            } catch (e: Exception) {
            }
            handler.postDelayed({ build() }, 300)
        } else {
            say("فعّل الإذن لتطبيق BarLauncher ثم ارجع")
            open(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        }
    }

    private fun rotateOn(): Boolean {
        return try {
            Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
        } catch (e: Exception) {
            false
        }
    }

    private fun toggleRotate() {
        if (Settings.System.canWrite(context)) {
            try {
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.ACCELEROMETER_ROTATION,
                    if (rotateOn()) 0 else 1
                )
            } catch (e: Exception) {
            }
            build()
        } else {
            val i = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS)
            i.data = Uri.parse("package:" + context.packageName)
            launch(i)
        }
    }

    private fun vibLevel(key: String): Int {
        return context.getSharedPreferences("barvib", Context.MODE_PRIVATE).getInt(key, 2)
    }

    private fun levelName(v: Int): String {
        return when (v) {
            1 -> "ضعيف"
            2 -> "متوسط"
            else -> "قوي"
        }
    }

    private fun cycleVib(key: String, usage: Int) {
        val cur = vibLevel(key)
        val next = if (cur >= 3) 1 else cur + 1
        context.getSharedPreferences("barvib", Context.MODE_PRIVATE).edit().putInt(key, next).apply()
        try {
            val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            val amp = vib.hasAmplitudeControl()
            val attrs = AudioAttributes.Builder().setUsage(usage).build()
            val effect = if (next == 3) {
                val t = longArrayOf(0, 500, 100, 500, 100, 500)
                if (amp) {
                    VibrationEffect.createWaveform(t, intArrayOf(0, 255, 0, 255, 0, 255), -1)
                } else {
                    VibrationEffect.createWaveform(t, -1)
                }
            } else if (amp) {
                val a = if (next == 1) 60 else 140
                VibrationEffect.createOneShot(400, a)
            } else {
                val d = if (next == 1) 80L else 250L
                VibrationEffect.createOneShot(d, VibrationEffect.DEFAULT_AMPLITUDE)
            }
            vib.vibrate(effect, attrs)
            say("القوة: " + levelName(next))
        } catch (e: Exception) {
            say("خطأ اهتزاز: " + (e.message ?: ""))
        }
    }

    private fun controller(): MediaController? {
        return try {
            val list = msm.getActiveSessions(comp)
            list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
                ?: list.firstOrNull()
        } catch (e: Exception) {
            null
        }
    }

    private fun sendKey(code: Int) {
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    private fun refreshMedia() {
        val t = mediaTitle ?: return
        val p = mediaPlay ?: return
        val c = controller()
        if (c == null) {
            t.text = "لا يوجد تشغيل"
            p.setName("play")
        } else {
            t.text = c.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "موسيقى"
            p.setName(if (c.playbackState?.state == PlaybackState.STATE_PLAYING) "pause" else "play")
        }
    }

    private fun openPlayer() {
        val c = controller() ?: return
        var ok = false
        try {
            c.sessionActivity?.send()
            ok = c.sessionActivity != null
        } catch (e: Exception) {
        }
        if (!ok) {
            val i = context.packageManager.getLaunchIntentForPackage(c.packageName)
            if (i != null) {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(i)
            }
        }
        onClose()
    }

    private fun maxBrightness(): Int {
        return try {
            val id = Resources.getSystem().getIdentifier("config_screenBrightnessSettingMaximum", "integer", "android")
            if (id > 0) Resources.getSystem().getInteger(id) else 255
        } catch (e: Exception) {
            255
        }
    }

    private fun setBrightnessPercent(p: Int) {
        if (Settings.System.canWrite(context)) {
            val maxB = maxBrightness()
            val minB = maxB / 50 + 1
            val v = Math.max(minB, p * maxB / 100)
            try {
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                )
                Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, v)
            } catch (e: Exception) {
            }
        } else if (!askedWrite) {
            askedWrite = true
            val i = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS)
            i.data = Uri.parse("package:" + context.packageName)
            launch(i)
        }
    }

    private fun cardBg(r: Int = 28, fill: String = "#4D3A3A3C"): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(Color.parseColor(fill))
        g.cornerRadius = dp(r).toFloat()
        g.setStroke(dp(1), Color.parseColor("#22FFFFFF"))
        return g
    }

    private fun cell(
        icon: String,
        active: Boolean,
        size: Int = 56,
        color: Int = Color.WHITE,
        long: String? = null,
        h: Int = 68,
        click: () -> Unit
    ): LinearLayout {
        val c = LinearLayout(context)
        c.gravity = Gravity.CENTER
        c.layoutParams = LayoutParams(0, dp(h), 1f)
        val circle = FrameLayout(context)
        val bg = GradientDrawable()
        bg.shape = GradientDrawable.OVAL
        bg.setColor(if (active) color else Color.parseColor("#40FFFFFF"))
        circle.background = bg
        val iconColor = if (active && color == Color.WHITE) Color.parseColor("#1C1C1E") else Color.WHITE
        val iv = IconView(context, icon, iconColor)
        val isz = dp((size * 0.48f).toInt())
        circle.addView(iv, FrameLayout.LayoutParams(isz, isz, Gravity.CENTER))
        circle.setOnClickListener { click() }
        if (long != null) {
            circle.setOnLongClickListener {
                open(long)
                true
            }
        }
        c.addView(circle, LayoutParams(dp(size), dp(size)))
        return c
    }

    private fun weightLp(h: Int): LayoutParams {
        val lp = LayoutParams(0, h, 1f)
        lp.setMargins(dp(4), dp(4), dp(4), dp(4))
        return lp
    }

    private fun rowOf(vararg cells: View): LinearLayout {
        val r = LinearLayout(context)
        r.orientation = HORIZONTAL
        for (c in cells) r.addView(c)
        return r
    }

    private fun connectivityCard(): LinearLayout {
        val card = LinearLayout(context)
        card.orientation = VERTICAL
        card.gravity = Gravity.CENTER
        card.setPadding(dp(4), dp(4), dp(4), dp(4))
        card.background = cardBg()
        card.addView(
            rowOf(
                cell("airplane", airplaneOn(), 50, Color.parseColor("#FF9F0A"), h = 62) {
                    open(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
                },
                cell("hotspot", false, 50, Color.parseColor("#30D158"), h = 62) {
                    open("android.settings.TETHER_SETTINGS")
                }
            )
        )
        card.addView(
            rowOf(
                cell("wifi", wifiOn(), 50, Color.parseColor("#0A84FF"), Settings.ACTION_WIFI_SETTINGS, 62) {
                    open("android.settings.panel.action.WIFI")
                },
                cell("bluetooth", btOn(), 50, Color.parseColor("#0A84FF"), Settings.ACTION_BLUETOOTH_SETTINGS, 62) {
                    showBtList()
                }
            )
        )
        return card
    }

    private fun mediaCard(): LinearLayout {
        val card = LinearLayout(context)
        card.orientation = VERTICAL
        card.gravity = Gravity.CENTER
        card.setPadding(dp(8), dp(8), dp(8), dp(8))
        card.background = cardBg()

        val title = TextView(context)
        title.text = "لا يوجد تشغيل"
        title.textSize = 13f
        title.setTextColor(Color.WHITE)
        title.gravity = Gravity.CENTER
        title.maxLines = 2
        title.ellipsize = TextUtils.TruncateAt.END
        title.setOnClickListener { openPlayer() }
        mediaTitle = title
        card.addView(title, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))

        val prev = IconView(context, "prev")
        val play = IconView(context, "play")
        val next = IconView(context, "next")
        mediaPlay = play
        prev.setOnClickListener {
            val c = controller()
            if (c != null) c.transportControls.skipToPrevious() else sendKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }
        play.setOnClickListener {
            val c = controller()
            if (c != null) {
                if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause()
                else c.transportControls.play()
            } else {
                sendKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            }
            handler.postDelayed({ refreshMedia() }, 300)
        }
        next.setOnClickListener {
            val c = controller()
            if (c != null) c.transportControls.skipToNext() else sendKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        }
        val r = LinearLayout(context)
        r.orientation = HORIZONTAL
        r.gravity = Gravity.CENTER
        for (v in listOf(prev, play, next)) {
            val lp = LayoutParams(0, dp(38), 1f)
            lp.setMargins(dp(8), 0, dp(8), 0)
            r.addView(v, lp)
        }
        card.addView(r, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        refreshMedia()
        return card
    }

    private fun focusPill(): LinearLayout {
        val on = dndOn()
        val p = LinearLayout(context)
        p.orientation = HORIZONTAL
        p.gravity = Gravity.CENTER
        p.setPadding(dp(10), 0, dp(10), 0)
        p.background = cardBg(36, if (on) "#FFFFFFFF" else "#4D3A3A3C")
        val ic = IconView(context, "moon", if (on) Color.parseColor("#1C1C1E") else Color.WHITE)
        val tx = TextView(context)
        tx.text = "عدم الإزعاج"
        tx.textSize = 13f
        tx.maxLines = 1
        tx.setTextColor(if (on) Color.parseColor("#1C1C1E") else Color.WHITE)
        tx.setPadding(dp(8), 0, 0, 0)
        p.addView(ic, LayoutParams(dp(24), dp(24)))
        p.addView(tx)
        p.setOnClickListener { toggleDnd() }
        p.setOnLongClickListener {
            open(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            true
        }
        return p
    }

    private fun build() {
        removeAllViews()
        askedWrite = false
        val mode = am.ringerMode
        val bellName = when (mode) {
            AudioManager.RINGER_MODE_NORMAL -> "bell"
            AudioManager.RINGER_MODE_VIBRATE -> "vibrate"
            else -> "bell_off"
        }

        val top = LinearLayout(context)
        top.orientation = HORIZONTAL
        top.addView(connectivityCard(), weightLp(dp(140)))
        top.addView(mediaCard(), weightLp(dp(140)))
        addView(top)

        val mid = LinearLayout(context)
        mid.orientation = HORIZONTAL
        val leftCol = LinearLayout(context)
        leftCol.orientation = VERTICAL
        leftCol.addView(
            rowOf(
                cell("rotate", rotateOn(), h = 74) { toggleRotate() },
                cell(bellName, mode != AudioManager.RINGER_MODE_NORMAL, h = 74) { cycleSound() }
            ),
            LayoutParams(LayoutParams.MATCH_PARENT, dp(74))
        )
        leftCol.addView(focusPill(), LayoutParams(LayoutParams.MATCH_PARENT, dp(66)))
        mid.addView(leftCol, weightLp(dp(150)))

        val sliders = LinearLayout(context)
        sliders.orientation = HORIZONTAL
        val maxB = maxBrightness()
        val curB = try {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        } catch (e: Exception) {
            maxB / 2
        }
        val bs = LiquidSlider(context, "sun", curB * 100 / maxB, true) { p -> setBrightnessPercent(p) }
        val maxV = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val curV = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val vs = LiquidSlider(context, "speaker", curV * 100 / maxV, false) { p ->
            am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(p * maxV / 100f), 0)
        }
        val slp1 = LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)
        slp1.setMargins(dp(4), 0, dp(4), 0)
        val slp2 = LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)
        slp2.setMargins(dp(4), 0, dp(4), 0)
        sliders.addView(bs, slp1)
        sliders.addView(vs, slp2)
        mid.addView(sliders, weightLp(dp(150)))
        addView(mid)

        addView(
            rowOf(
                cell("torch", torchOn) { toggleTorch() },
                cell("timer", false) { open(AlarmClock.ACTION_SHOW_TIMERS) },
                cell("calc", false) { openCalculator() },
                cell("camera", false) { launch(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) }
            )
        )
        addView(
            rowOf(
                cell("shot", false) {
                    global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
                },
                cell("qr", false) {
                    onClose()
                    BarService.instance?.readQr()
                },
                cell("lock", false) {
                    global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
                },
                cell("alarm", false) { open(AlarmClock.ACTION_SHOW_ALARMS) }
            )
        )

        val more = LinearLayout(context)
        more.orientation = VERTICAL
        more.setPadding(dp(4), dp(4), dp(4), dp(4))
        more.background = cardBg(26)
        more.addView(
            rowOf(
                cell("pin", false, 48, h = 60) { open(Settings.ACTION_LOCATION_SOURCE_SETTINGS) },
                cell("globe", false, 48, h = 60) { open(Settings.ACTION_WIRELESS_SETTINGS) },
                cell("battery", false, 48, h = 60) { open(Settings.ACTION_BATTERY_SAVER_SETTINGS) },
                cell("contrast", false, 48, h = 60) { open(Settings.ACTION_DISPLAY_SETTINGS) }
            )
        )
        more.addView(
            rowOf(
                cell("font", false, 48, h = 60) { open(Settings.ACTION_DISPLAY_SETTINGS) },
                cell("phone", false, 48, h = 60) {
                    cycleVib("ring", AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                },
                cell("chat", false, 48, h = 60) {
                    cycleVib("notif", AudioAttributes.USAGE_NOTIFICATION)
                },
                cell("gear", false, 48, h = 60) { open(Settings.ACTION_SETTINGS) }
            )
        )
        val mlp = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        mlp.setMargins(dp(4), dp(6), dp(4), dp(4))
        addView(more, mlp)
    }
}
