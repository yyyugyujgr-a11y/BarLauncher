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

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#4D3A3A3C")
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F2FFFFFF")
    }

    private val path = Path()

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val r = 28f * d

        path.reset()
        path.addRoundRect(
            RectF(0f, 0f, w, h),
            r,
            r,
            Path.Direction.CW
        )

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
        Ico.draw(
            c,
            icon,
            26f * d,
            if (over) Color.parseColor("#1C1C1E") else Color.WHITE
        )
        c.restore()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (height <= 0) return false

        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN,
            MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)

                val p = (100f * (1f - e.y / height))
                    .toInt()
                    .coerceIn(0, 100)

                if (p != value) {
                    value = p
                    invalidate()
                    onChange(p)
                }
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> {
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

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#4D3A3A3C")
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = 24f * d
        isFakeBoldText = true
        setShadowLayer(
            4f * d,
            0f,
            0f,
            Color.parseColor("#66000000")
        )
    }

    private val clip = Path()
    private val wave = Path()

    private var phase = 0f
    private var amp = 3f * d
    private var ampTarget = 3f * d
    private var musicLevel = 0f
    private var touching = false

    fun setMusicLevel(level: Float) {
        musicLevel = if (level.isFinite()) level.coerceIn(0f, 1f) else 0f
        updateAmplitudeTarget()
        postInvalidateOnAnimation()
    }

    private fun updateAmplitudeTarget() {
        val base = if (touching) 7f else 3f
        ampTarget = (base + musicLevel * 15f) * d
    }

    init {
        value = value.coerceIn(0, 100)
    }

    override fun onSizeChanged(
        w: Int,
        h: Int,
        oldw: Int,
        oldh: Int
    ) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (h <= 0) return

        val top = Color.parseColor(
            if (warm) "#FFD60A" else "#64D2FF"
        )
        val bottom = Color.parseColor(
            if (warm) "#FF9F0A" else "#0A84FF"
        )

        fillPaint.shader = android.graphics.LinearGradient(
            0f,
            0f,
            0f,
            h.toFloat(),
            top,
            bottom,
            android.graphics.Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val r = 28f * d

        clip.reset()
        clip.addRoundRect(
            RectF(0f, 0f, w, h),
            r,
            r,
            Path.Direction.CW
        )

        c.save()
        c.clipPath(clip)
        c.drawRect(0f, 0f, w, h, bgPaint)

        amp += (ampTarget - amp) * 0.1f
        val top = h * (1f - value / 100f)

        if (value >= 100) {
            c.drawRect(0f, 0f, w, h, fillPaint)
        } else if (value > 0) {
            wave.reset()
            wave.moveTo(0f, h)

            val steps = 32
            for (i in 0..steps) {
                val x = w * i / steps
                val y = top + Math.sin(
                    x / w * 2.4 * Math.PI + phase
                ).toFloat() * amp
                wave.lineTo(x, y)
            }

            wave.lineTo(w, h)
            wave.close()
            c.drawPath(wave, fillPaint)
        }

        c.restore()

        c.drawText(
            value.toString(),
            w / 2f,
            h * 0.2f,
            textPaint
        )

        c.save()
        c.translate(w / 2f - 13f * d, h - 44f * d)
        Ico.draw(c, icon, 26f * d, Color.WHITE)
        c.restore()

        phase += 0.05f + musicLevel * 0.12f
        postInvalidateOnAnimation()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (height <= 0) return false

        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN,
            MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                touching = true
                updateAmplitudeTarget()

                val p = (100f * (1f - e.y / height))
                    .toInt()
                    .coerceIn(0, 100)

                if (p != value) {
                    value = p
                    onChange(p)
                }

                invalidate()
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                touching = false
                updateAmplitudeTarget()
                invalidate()
            }
        }

        return true
    }
}

class QuickPanel(
    context: Context,
    private val onClose: () -> Unit
) : LinearLayout(context) {

    private var torchOn = false

    private val cm =
        context.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    private val am =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val nm =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private val msm =
        context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager

    private val comp = ComponentName(context, MediaListener::class.java)
    private val handler = Handler(Looper.getMainLooper())

    private var mediaTitle: TextView? = null
    private var mediaPlay: IconView? = null
    private var askedWrite = false
    private var brightnessSlider: LiquidSlider? = null
    private var volumeSlider: LiquidSlider? = null
    private var panelAttached = false
    private var lastMusicLevel = 0f

    private val panelPulse = QuickPanelAudioPulse(context) { level ->
        lastMusicLevel = level
        brightnessSlider?.setMusicLevel(level)
        volumeSlider?.setMusicLevel(level)
    }

    private val ticker = object : Runnable {
        override fun run() {
            refreshMedia()
            updateMusicPulse()
            if (panelAttached) handler.postDelayed(this, 1000)
        }
    }

    private fun dp(v: Int): Int {
        return (v * resources.displayMetrics.density).toInt()
    }

    init {
        orientation = VERTICAL
        setPadding(dp(2), dp(2), dp(2), dp(2))
        build()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        panelAttached = true
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    override fun onDetachedFromWindow() {
        panelAttached = false
        handler.removeCallbacks(ticker)
        panelPulse.stop()
        super.onDetachedFromWindow()
    }

    private fun updateMusicPulse() {
        val playing = try {
            am.isMusicActive
        } catch (_: Exception) {
            false
        }
        if (panelAttached && playing) {
            panelPulse.start()
        } else {
            panelPulse.stop()
        }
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
                val fallback = Intent(Settings.ACTION_SETTINGS)
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(fallback)
            } catch (ignored: Exception) {
            }
        }

        onClose()
    }

    private fun open(action: String) {
        launch(Intent(action))
    }

    private fun global(action: Int) {
        onClose()
        handler.postDelayed({
            BarService.instance?.performGlobalAction(action)
        }, 400)
    }

    private fun openCalculator() {
        val pm = context.packageManager

        val main = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)

        val found = try {
            pm.queryIntentActivities(main, 0).firstOrNull {
                val p = it.activityInfo.packageName.lowercase()
                val n = it.loadLabel(pm).toString().lowercase()

                p.contains("calc") ||
                    n.contains("calc") ||
                    n.contains("حاسب")
            }
        } catch (e: Exception) {
            null
        }

        if (found != null) {
            val i = Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)

            i.setClassName(
                found.activityInfo.packageName,
                found.activityInfo.name
            )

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
            val wifi = context.applicationContext
                .getSystemService(Context.WIFI_SERVICE) as WifiManager
            wifi.isWifiEnabled
        } catch (e: Exception) {
            false
        }
    }

    private fun airplaneOn(): Boolean {
        return try {
            Settings.Global.getInt(
                context.contentResolver,
                Settings.Global.AIRPLANE_MODE_ON,
                0
            ) == 1
        } catch (e: Exception) {
            false
        }
    }

    private fun toggleBt() {
        try {
            val adapter = BluetoothAdapter.getDefaultAdapter()
            if (adapter != null) {
                if (adapter.isEnabled) {
                    adapter.disable()
                } else {
                    adapter.enable()
                }
            }
        } catch (e: Exception) {
        }

        handler.postDelayed({ build() }, 700)
    }

    private fun connectBt(device: BluetoothDevice) {
        try {
            device.javaClass.getMethod("connect").invoke(device)
            say("جارٍ الاتصال بـ " + (device.name ?: ""))
        } catch (e: Exception) {
            say("النظام يمنع الاتصال من هنا، سأفتح إعدادات البلوتوث")
            open(Settings.ACTION_BLUETOOTH_SETTINGS)
        }
    }

    private fun showWifiCard() {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val ui = Handler(Looper.getMainLooper())
        val root = FrameLayout(context)
        root.setBackgroundColor(Color.parseColor("#66000000"))
        var added = false
        var task: Runnable? = null
        fun closeCard() {
            task?.let { ui.removeCallbacks(it) }
            if (!added) return
            added = false
            try { wm.removeView(root) } catch (_: Exception) { }
        }
        fun systemWifi() {
            closeCard()
            open(Settings.ACTION_WIFI_SETTINGS)
        }
        fun text(size: Float, color: Int = Color.WHITE): TextView {
            return TextView(context).apply {
                textSize = size
                setTextColor(color)
                gravity = Gravity.CENTER_VERTICAL
            }
        }
        val accent = Color.parseColor("#4DD0C4")
        val box = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F01C1C1E"))
                cornerRadius = dp(24).toFloat()
                setStroke(dp(1), Color.parseColor("#33FFFFFF"))
            }
            isClickable = true
        }
        val header = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = text(17f).apply { text = "واي فاي" }
        val toggle = text(14f, accent).apply {
            setPadding(dp(12), dp(8), dp(12), dp(8))
            contentDescription = "فتح إعدادات تشغيل الواي فاي أو إيقافه"
            setOnClickListener { systemWifi() }
        }
        header.addView(title, LayoutParams(0, dp(44), 1f))
        header.addView(toggle)
        box.addView(header)
        val list = LinearLayout(context).apply { orientation = VERTICAL }
        val maxHeight = (resources.displayMetrics.heightPixels * 0.55f).toInt()
        val scroll = object : ScrollView(context) {
            override fun onMeasure(w: Int, h: Int) {
                super.onMeasure(w, View.MeasureSpec.makeMeasureSpec(maxHeight, View.MeasureSpec.AT_MOST))
            }
        }.apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(list)
        }
        box.addView(scroll, LayoutParams(-1, -2))
        val note = text(12f, Color.parseColor("#B3FFFFFF")).apply {
            text = "اختيار شبكة يفتح إعدادات أندرويد لإتمام الاتصال."
            setPadding(dp(4), dp(12), dp(4), dp(6))
        }
        box.addView(note, LayoutParams(-1, -2))
        val footer = LinearLayout(context).apply { orientation = HORIZONTAL }
        val refresh = text(14f, accent).apply {
            text = "تحديث"
            gravity = Gravity.CENTER
        }
        val settings = text(14f, accent).apply {
            text = "إعدادات الواي فاي"
            gravity = Gravity.CENTER
            setOnClickListener { systemWifi() }
        }
        footer.addView(refresh, LayoutParams(0, dp(44), 1f))
        footer.addView(settings, LayoutParams(0, dp(44), 1f))
        box.addView(footer)

        fun hasLocationPermission(): Boolean {
            return context.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        }
        fun locationEnabled(): Boolean {
            return try {
                val lm = context.getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager
                lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) ||
                    lm.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER)
            } catch (_: Exception) { false }
        }
        fun message(value: String, action: (() -> Unit)? = null) {
            val row = text(14f, Color.parseColor("#B3FFFFFF")).apply {
                text = value
                setPadding(dp(12), dp(16), dp(12), dp(16))
            }
            if (action != null) row.setOnClickListener { action() }
            list.addView(row, LayoutParams(-1, -2))
        }
        fun requestLocation() {
            closeCard()
            try {
                val intent = Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra("request_wifi_permission", true)
                context.startActivity(intent)
            } catch (_: Exception) {
                say("افتح أذونات BarLauncher واسمح بالموقع الدقيق لعرض الشبكات")
            }
        }
        fun updateList() {
            list.removeAllViews()
            val enabled = try { wifi.isWifiEnabled } catch (_: Exception) { false }
            toggle.text = if (enabled) "إيقاف ↗" else "تشغيل ↗"
            if (!enabled) {
                message("الواي فاي مطفأ — اضغط لفتح إعدادات التشغيل") { systemWifi() }
                return
            }
            if (!hasLocationPermission()) {
                message("لعرض الشبكات القريبة، اضغط لمنح إذن الموقع الدقيق") { requestLocation() }
                return
            }
            if (!locationEnabled()) {
                message("فعّل خدمة الموقع لعرض الشبكات — اضغط لفتح إعداداتها") {
                    closeCard()
                    open(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                }
                return
            }
            val networks = try {
                wifi.scanResults.filter { it.SSID.isNotBlank() }
                    .sortedByDescending { it.level }
                    .distinctBy { it.SSID }
            } catch (_: Exception) {
                message("تعذّر قراءة الشبكات. تحقق من الأذونات أو افتح إعدادات الواي فاي.")
                return
            }
            @Suppress("DEPRECATION")
            val current = try { wifi.connectionInfo?.ssid?.trim('"') } catch (_: Exception) { null }
            if (networks.isEmpty()) {
                message("لا توجد نتائج متاحة بعد. اضغط تحديث، أو افتح إعدادات الواي فاي.")
                return
            }
            for (network in networks) {
                val connected = network.SSID == current
                val row = LinearLayout(context).apply {
                    orientation = HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(12), dp(14), dp(12), dp(14))
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#26FFFFFF"))
                        cornerRadius = dp(14).toFloat()
                    }
                }
                val info = LinearLayout(context).apply { orientation = VERTICAL }
                val name = text(15f).apply {
                    text = network.SSID
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                }
                val secure = network.capabilities.contains("WEP") ||
                    network.capabilities.contains("PSK") || network.capabilities.contains("EAP") ||
                    network.capabilities.contains("SAE") || network.capabilities.contains("WAPI")
                val status = text(12f, if (connected) accent else Color.parseColor("#B3FFFFFF")).apply {
                    text = if (connected) "متصل" else "${network.level} dBm · ${if (secure) "محمية" else "شبكة مفتوحة أو محسّنة"}"
                }
                info.addView(name, LayoutParams(-1, -2))
                info.addView(status, LayoutParams(-1, -2).apply { topMargin = dp(4) })
                row.addView(info, LayoutParams(0, -2, 1f))
                row.addView(text(13f, accent).apply {
                    text = "إعداد ↗"
                    setPadding(dp(10), 0, 0, 0)
                })
                row.contentDescription = "${network.SSID}، فتح إعدادات الاتصال"
                row.setOnClickListener { systemWifi() }
                list.addView(row, LayoutParams(-1, -2).apply { topMargin = dp(8) })
            }
        }
        fun requestScan() {
            if (!hasLocationPermission() || !locationEnabled()) return
            try {
                @Suppress("DEPRECATION")
                val accepted = wifi.startScan()
                if (!accepted) note.text = "يعرض آخر نتائج متاحة؛ أندرويد قد يؤخّر تحديث البحث."
                else note.text = "جارٍ تحديث النتائج. الاتصال يتم من إعدادات أندرويد."
            } catch (_: Exception) {
                note.text = "تعذّر بدء بحث جديد؛ يعرض آخر نتائج متاحة."
            }
        }
        refresh.setOnClickListener {
            requestScan()
            updateList()
        }
        root.addView(box, FrameLayout.LayoutParams(
            minOf(resources.displayMetrics.widthPixels - dp(48), dp(360)),
            FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER
        ))
        root.setOnClickListener { closeCard() }
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) { }
            override fun onViewDetachedFromWindow(view: View) {
                added = false
                task?.let { ui.removeCallbacks(it) }
            }
        })
        try {
            updateList()
            wm.addView(root, WindowManager.LayoutParams(
                -1, -1, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ))
            added = true
        } catch (_: Exception) {
            say("تعذّر فتح بطاقة الواي فاي")
            return
        }
        onClose()
        requestScan()
        task = object : Runnable {
            override fun run() {
                if (!added) return
                val locked = (context.getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager).isKeyguardLocked
                if (locked || (ShadeService.instance == null && BarService.instance == null)) {
                    closeCard()
                    return
                }
                try { updateList() } catch (_: Exception) { }
                if (added) ui.postDelayed(this, 3000L)
            }
        }
        task?.let { ui.postDelayed(it, 1500L) }
    }

    private fun showBtList() {
        onClose()

        val wm = context.getSystemService(
            Context.WINDOW_SERVICE
        ) as WindowManager

        val adapter = try {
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

        val box = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }

        box.background = GradientDrawable().apply {
            setColor(Color.parseColor("#F01C1C1E"))
            cornerRadius = dp(24).toFloat()
            setStroke(dp(1), Color.parseColor("#33FFFFFF"))
        }

        box.setOnClickListener { }

        val head = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val title = TextView(context).apply {
            text = "بلوتوث"
            textSize = 17f
            setTextColor(Color.WHITE)
        }

        head.addView(
            title,
            LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        )

        val sw = TextView(context).apply {
            text = if (btOn()) "إيقاف" else "تشغيل"
            textSize = 14f
            setTextColor(Color.parseColor("#4DD0C4"))
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }

        sw.setOnClickListener {
            toggleBt()
            close()
        }

        head.addView(sw)
        box.addView(head)

        val list = LinearLayout(context).apply {
            orientation = VERTICAL
        }

        val devices = try {
            adapter?.bondedDevices?.toList() ?: emptyList()
        } catch (e: Exception) {
            emptyList<BluetoothDevice>()
        }

        if (!btOn()) {
            val t = TextView(context).apply {
                text = "البلوتوث مطفأ"
                setTextColor(Color.parseColor("#B3FFFFFF"))
                setPadding(0, dp(12), 0, dp(12))
            }
            list.addView(t)
        } else if (devices.isEmpty()) {
            val t = TextView(context).apply {
                text = "لا توجد أجهزة مقترنة"
                setTextColor(Color.parseColor("#B3FFFFFF"))
                setPadding(0, dp(12), 0, dp(12))
            }
            list.addView(t)
        } else {
            for (device in devices) {
                val row = LinearLayout(context).apply {
                    orientation = HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(12), dp(12), dp(12), dp(12))
                }

                row.background = GradientDrawable().apply {
                    setColor(Color.parseColor("#26FFFFFF"))
                    cornerRadius = dp(14).toFloat()
                }

                val name = TextView(context).apply {
                    text = device.name ?: device.address
                    setTextColor(Color.WHITE)
                    textSize = 15f
                }

                row.addView(
                    name,
                    LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
                )

                val connect = TextView(context).apply {
                    text = "اتصال"
                    textSize = 13f
                    setTextColor(Color.parseColor("#4DD0C4"))
                }

                row.addView(connect)

                row.setOnClickListener {
                    connectBt(device)
                    close()
                }

                list.addView(
                    row,
                    LayoutParams(
                        LayoutParams.MATCH_PARENT,
                        LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = dp(8)
                    }
                )
            }
        }

        val sv = ScrollView(context)
        sv.addView(list)

        box.addView(
            sv,
            LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT
            )
        )

        root.addView(
            box,
            FrameLayout.LayoutParams(
                minOf(
                    context.resources.displayMetrics.widthPixels - dp(48),
                    dp(360)
                ),
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )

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
                cm.getCameraCharacteristics(it)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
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
                AudioManager.RINGER_MODE_NORMAL ->
                    AudioManager.RINGER_MODE_VIBRATE

                AudioManager.RINGER_MODE_VIBRATE ->
                    AudioManager.RINGER_MODE_SILENT

                else -> AudioManager.RINGER_MODE_NORMAL
            }
        } catch (e: Exception) {
        }

        build()
    }

    private fun dndOn(): Boolean {
        return try {
            nm.currentInterruptionFilter !=
                NotificationManager.INTERRUPTION_FILTER_ALL
        } catch (e: Exception) {
            false
        }
    }

    private fun toggleDnd() {
        if (nm.isNotificationPolicyAccessGranted) {
            try {
                nm.setInterruptionFilter(
                    if (dndOn()) {
                        NotificationManager.INTERRUPTION_FILTER_ALL
                    } else {
                        NotificationManager.INTERRUPTION_FILTER_PRIORITY
                    }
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
            Settings.System.getInt(
                context.contentResolver,
                Settings.System.ACCELEROMETER_ROTATION,
                0
            ) == 1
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
        return context.getSharedPreferences(
            "barvib",
            Context.MODE_PRIVATE
        ).getInt(key, 2)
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

        context.getSharedPreferences("barvib", Context.MODE_PRIVATE)
            .edit()
            .putInt(key, next)
            .apply()

        try {
            val vib = context.getSystemService(
                Context.VIBRATOR_SERVICE
            ) as Vibrator

            val amp = vib.hasAmplitudeControl()
            val attrs = AudioAttributes.Builder()
                .setUsage(usage)
                .build()

            val effect = if (next == 3) {
                val timings = longArrayOf(
                    0, 500, 100, 500, 100, 500
                )

                if (amp) {
                    VibrationEffect.createWaveform(
                        timings,
                        intArrayOf(0, 255, 0, 255, 0, 255),
                        -1
                    )
                } else {
                    VibrationEffect.createWaveform(timings, -1)
                }
            } else if (amp) {
                VibrationEffect.createOneShot(
                    400,
                    if (next == 1) 60 else 140
                )
            } else {
                VibrationEffect.createOneShot(
                    if (next == 1) 80L else 250L,
                    VibrationEffect.DEFAULT_AMPLITUDE
                )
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

            list.firstOrNull {
                it.playbackState?.state == PlaybackState.STATE_PLAYING
            } ?: list.firstOrNull()
        } catch (e: Exception) {
            null
        }
    }

    private fun sendKey(code: Int) {
        am.dispatchMediaKeyEvent(
            KeyEvent(KeyEvent.ACTION_DOWN, code)
        )
        am.dispatchMediaKeyEvent(
            KeyEvent(KeyEvent.ACTION_UP, code)
        )
    }

    private fun refreshMedia() {
        val title = mediaTitle ?: return
        val play = mediaPlay ?: return
        val c = controller()

        if (c == null) {
            title.text = "لا يوجد تشغيل"
            play.setName("play")
        } else {
            title.text = c.metadata?.getString(
                MediaMetadata.METADATA_KEY_TITLE
            ) ?: "موسيقى"

            play.setName(
                if (c.playbackState?.state == PlaybackState.STATE_PLAYING) {
                    "pause"
                } else {
                    "play"
                }
            )
        }
    }

    private fun openPlayer() {
        if (controller() == null) {
            say("شغّل أغنية أولاً لعرض بطاقة الموسيقى")
            return
        }
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val ui = Handler(Looper.getMainLooper())
        val root = FrameLayout(context)
        root.setBackgroundColor(Color.parseColor("#99000000"))
        var added = false
        var dragging = false
        var currentDuration = 0L
        var refreshTask: Runnable? = null

        fun closeCard() {
            refreshTask?.let { ui.removeCallbacks(it) }
            if (!added) return
            added = false
            try {
                wm.removeView(root)
            } catch (_: Exception) {
            }
        }

        fun rounded(radius: Int, fill: String): GradientDrawable {
            return GradientDrawable().apply {
                setColor(Color.parseColor(fill))
                cornerRadius = dp(radius).toFloat()
                setStroke(dp(1), Color.parseColor("#33FFFFFF"))
            }
        }

        fun label(size: Float, color: Int = Color.WHITE): TextView {
            return TextView(context).apply {
                textSize = size
                setTextColor(color)
                gravity = Gravity.CENTER
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
            }
        }

        fun formatTime(millis: Long): String {
            val seconds = millis.coerceAtLeast(0L) / 1000L
            return java.lang.String.format(
                java.util.Locale.getDefault(), "%d:%02d", seconds / 60L, seconds % 60L
            )
        }

        val accent = Color.parseColor("#67DED0")
        val muted = Color.parseColor("#B3FFFFFF")
        val card = LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(14), dp(20), dp(22))
            background = rounded(30, "#FA1C1C1E")
            isClickable = true
        }
        val header = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val heading = label(14f, muted).apply { text = "قيد التشغيل" }
        val close = label(24f, muted).apply {
            text = "×"
            contentDescription = "إغلاق بطاقة الموسيقى"
            setOnClickListener { closeCard() }
        }
        header.addView(heading, LayoutParams(0, dp(40), 1f))
        header.addView(close, LayoutParams(dp(40), dp(40)))
        card.addView(header, LayoutParams(LayoutParams.MATCH_PARENT, dp(40)))

        val artBox = FrameLayout(context).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#254B51"), Color.parseColor("#282438"))
            ).apply { cornerRadius = dp(24).toFloat() }
            clipToOutline = true
        }
        val fallback = label(72f, accent).apply { text = "♫" }
        artBox.addView(fallback, FrameLayout.LayoutParams(-1, -1))
        val artwork = android.widget.ImageView(context).apply {
            scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
        }
        artBox.addView(artwork, FrameLayout.LayoutParams(-1, -1))
        val artSize = minOf(dp(224), (resources.displayMetrics.widthPixels - dp(96)).coerceAtLeast(dp(80)))
        card.addView(artBox, LayoutParams(artSize, artSize).apply {
            topMargin = dp(10)
            bottomMargin = dp(18)
        })

        val title = label(21f).apply { setTypeface(typeface, android.graphics.Typeface.BOLD) }
        val artist = label(14f, muted)
        card.addView(title, LayoutParams(-1, -2))
        card.addView(artist, LayoutParams(-1, -2).apply { topMargin = dp(6) })

        val seek = android.widget.SeekBar(context).apply {
            max = 1000
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            progressTintList = android.content.res.ColorStateList.valueOf(accent)
            thumbTintList = android.content.res.ColorStateList.valueOf(accent)
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#40FFFFFF"))
            contentDescription = "موضع تشغيل الأغنية"
        }
        card.addView(seek, LayoutParams(-1, dp(44)).apply { topMargin = dp(14) })
        val times = LinearLayout(context).apply {
            orientation = HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        val elapsed = label(12f, muted).apply { gravity = Gravity.LEFT }
        val duration = label(12f, muted).apply { gravity = Gravity.RIGHT }
        times.addView(elapsed, LayoutParams(0, -2, 1f))
        times.addView(duration, LayoutParams(0, -2, 1f))
        card.addView(times, LayoutParams(-1, -2))

        val controls = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        val previous = IconView(context, "prev").apply { contentDescription = "الأغنية السابقة" }
        val play = IconView(context, "play", accent).apply { contentDescription = "تشغيل أو إيقاف مؤقت" }
        val next = IconView(context, "next").apply { contentDescription = "الأغنية التالية" }
        controls.addView(previous, LayoutParams(dp(52), dp(52)))
        controls.addView(play, LayoutParams(dp(70), dp(70)).apply {
            setMargins(dp(22), 0, dp(22), 0)
        })
        controls.addView(next, LayoutParams(dp(52), dp(52)))
        card.addView(controls, LayoutParams(-1, dp(78)).apply { topMargin = dp(10) })

        fun updateCard() {
            val c = controller()
            val metadata = c?.metadata
            val state = c?.playbackState
            title.text = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "لا يوجد تشغيل"
            artist.text = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: ""
            val bitmap = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            artwork.setImageBitmap(bitmap)
            fallback.visibility = if (bitmap == null) View.VISIBLE else View.INVISIBLE
            val playing = state?.state == PlaybackState.STATE_PLAYING
            play.setName(if (playing) "pause" else "play")
            currentDuration = (metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)
            var position = (state?.position ?: 0L).coerceAtLeast(0L)
            if (playing && state != null && state.lastPositionUpdateTime > 0L) {
                val delta = (android.os.SystemClock.elapsedRealtime() - state.lastPositionUpdateTime).coerceAtLeast(0L)
                position = (position + (delta * state.playbackSpeed).toLong()).coerceAtLeast(0L)
            }
            if (currentDuration > 0L) position = position.coerceAtMost(currentDuration)
            val canSeek = state != null &&
                (state.actions and PlaybackState.ACTION_SEEK_TO) != 0L && currentDuration > 0L
            seek.isEnabled = canSeek
            if (!dragging) {
                seek.progress = if (currentDuration > 0L) {
                    (position.toDouble() / currentDuration * 1000.0).toInt().coerceIn(0, 1000)
                } else 0
                elapsed.text = formatTime(position)
            }
            duration.text = if (currentDuration > 0L) formatTime(currentDuration) else "--:--"
        }

        previous.setOnClickListener {
            try {
                controller()?.transportControls?.skipToPrevious()
            } catch (_: Exception) {
            }
        }
        next.setOnClickListener {
            try {
                controller()?.transportControls?.skipToNext()
            } catch (_: Exception) {
            }
        }
        play.setOnClickListener {
            try {
                val c = controller()
                if (c?.playbackState?.state == PlaybackState.STATE_PLAYING) {
                    c.transportControls.pause()
                } else {
                    c?.transportControls?.play()
                }
            } catch (_: Exception) {
            }
        }
        seek.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onStartTrackingTouch(bar: android.widget.SeekBar?) {
                dragging = true
            }
            override fun onProgressChanged(bar: android.widget.SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) elapsed.text = formatTime((currentDuration * (progress / 1000.0)).toLong())
            }
            override fun onStopTrackingTouch(bar: android.widget.SeekBar?) {
                try {
                    if (currentDuration > 0L && bar != null) {
                        controller()?.transportControls?.seekTo(
                            (currentDuration * (bar.progress / 1000.0)).toLong()
                        )
                    }
                } catch (_: Exception) {
                }
                dragging = false
            }
        })

        val maxHeight = (resources.displayMetrics.heightPixels * 0.85f).toInt()
        val scroll = object : ScrollView(context) {
            override fun onMeasure(w: Int, h: Int) {
                super.onMeasure(w, View.MeasureSpec.makeMeasureSpec(maxHeight, View.MeasureSpec.AT_MOST))
            }
        }.apply {
            isFillViewport = false
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(card)
            isClickable = true
        }
        root.addView(scroll, FrameLayout.LayoutParams(
            minOf(resources.displayMetrics.widthPixels - dp(32), dp(380)),
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        ))
        root.setOnClickListener { closeCard() }
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) {
            }
            override fun onViewDetachedFromWindow(view: View) {
                added = false
                refreshTask?.let { ui.removeCallbacks(it) }
            }
        })
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        try {
            updateCard()
            wm.addView(root, lp)
            added = true
        } catch (_: Exception) {
            say("تعذّر فتح بطاقة الموسيقى")
            return
        }
        onClose()
        refreshTask = object : Runnable {
            override fun run() {
                if (!added) return
                if (ShadeService.instance == null && BarService.instance == null) {
                    closeCard()
                    return
                }
                val locked = (context.getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager).isKeyguardLocked
                if (locked) {
                    closeCard()
                    return
                }
                try {
                    updateCard()
                } catch (_: Exception) {
                }
                if (added) ui.postDelayed(this, 500L)
            }
        }
        refreshTask?.let { ui.post(it) }
        scroll.alpha = 0f
        scroll.scaleX = 0.94f
        scroll.scaleY = 0.94f
        scroll.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(220L).start()
    }

    private fun maxBrightness(): Int {
        return try {
            val id = Resources.getSystem().getIdentifier(
                "config_screenBrightnessSettingMaximum",
                "integer",
                "android"
            )

            if (id > 0) {
                Resources.getSystem().getInteger(id).coerceAtLeast(1)
            } else {
                255
            }
        } catch (e: Exception) {
            255
        }
    }

    private fun setBrightnessPercent(p: Int) {
        if (Settings.System.canWrite(context)) {
            val maxB = maxBrightness()
            val minB = maxB / 50 + 1
            val v = maxOf(minB, p * maxB / 100)

            try {
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                )

                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS,
                    v
                )
            } catch (e: Exception) {
            }
        } else if (!askedWrite) {
            askedWrite = true

            val i = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS)
            i.data = Uri.parse("package:" + context.packageName)
            launch(i)
        }
    }

    private fun cardBg(
        r: Int = 28,
        fill: String = "#4D3A3A3C"
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(fill))
            cornerRadius = dp(r).toFloat()
            setStroke(dp(1), Color.parseColor("#22FFFFFF"))
        }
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
        val container = LinearLayout(context).apply {
            gravity = Gravity.CENTER
            layoutParams = LayoutParams(0, dp(h), 1f)
        }

        val circle = FrameLayout(context)

        circle.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(
                if (active) color else Color.parseColor("#40FFFFFF")
            )
        }

        val iconColor = if (active && color == Color.WHITE) {
            Color.parseColor("#1C1C1E")
        } else {
            Color.WHITE
        }

        val iv = IconView(context, icon, iconColor)
        val iconSize = dp((size * 0.48f).toInt())

        circle.addView(
            iv,
            FrameLayout.LayoutParams(
                iconSize,
                iconSize,
                Gravity.CENTER
            )
        )

        circle.setOnClickListener { click() }

        if (long != null) {
            circle.setOnLongClickListener {
                open(long)
                true
            }
        }

        container.addView(
            circle,
            LayoutParams(dp(size), dp(size))
        )

        return container
    }

    private fun weightLp(h: Int): LayoutParams {
        return LayoutParams(0, h, 1f).apply {
            setMargins(dp(4), dp(4), dp(4), dp(4))
        }
    }

    private fun rowOf(vararg cells: View): LinearLayout {
        return LinearLayout(context).apply {
            orientation = HORIZONTAL
            for (cell in cells) addView(cell)
        }
    }

    private fun connectivityCard(): LinearLayout {
        fun capsule(
            icon: String,
            label: String,
            active: Boolean,
            accent: String,
            longAction: String? = null,
            click: () -> Unit
        ): LinearLayout {
            val tint = Color.parseColor(accent)

            val button = LinearLayout(context).apply {
                orientation = VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(2), dp(5), dp(2), dp(5))
                contentDescription = label
            }

            val colors = if (active) {
                intArrayOf(
                    Color.argb(
                        150,
                        Color.red(tint),
                        Color.green(tint),
                        Color.blue(tint)
                    ),
                    Color.argb(
                        65,
                        Color.red(tint),
                        Color.green(tint),
                        Color.blue(tint)
                    )
                )
            } else {
                intArrayOf(
                    Color.parseColor("#353D4A"),
                    Color.parseColor("#202630")
                )
            }

            button.background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                colors
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(
                    dp(1),
                    if (active) tint else Color.parseColor("#334F6075")
                )
            }

            val symbol = IconView(
                context,
                icon,
                if (active) Color.WHITE else Color.parseColor("#C4D0DE")
            )

            button.addView(
                symbol,
                LayoutParams(dp(22), dp(22))
            )

            val labelView = TextView(context).apply {
                text = label
                textSize = 9f
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(
                    if (active) Color.WHITE
                    else Color.parseColor("#B5C2D3")
                )
            }

            button.addView(
                labelView,
                LayoutParams(
                    LayoutParams.MATCH_PARENT,
                    LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp(4)
                }
            )

            button.setOnClickListener { click() }

            if (longAction != null) {
                button.setOnLongClickListener {
                    open(longAction)
                    true
                }
            }

            return button
        }

        fun capsuleRow(
            first: View,
            second: View
        ): LinearLayout {
            return LinearLayout(context).apply {
                orientation = HORIZONTAL

                addView(
                    first,
                    LayoutParams(0, dp(58), 1f).apply {
                        setMargins(dp(2), dp(2), dp(2), dp(2))
                    }
                )

                addView(
                    second,
                    LayoutParams(0, dp(58), 1f).apply {
                        setMargins(dp(2), dp(2), dp(2), dp(2))
                    }
                )
            }
        }

        return LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(3), dp(3), dp(3), dp(3))
            background = cardBg(26, "#B3151C26")

            addView(
                capsuleRow(
                    capsule(
                        icon = "wifi",
                        label = "واي فاي",
                        active = wifiOn(),
                        accent = "#40CFFF",
                        longAction = Settings.ACTION_WIFI_SETTINGS
                    ) {
                        showWifiCard()
                    },
                    capsule(
                        icon = "bluetooth",
                        label = "بلوتوث",
                        active = btOn(),
                        accent = "#8E9CFF",
                        longAction = Settings.ACTION_BLUETOOTH_SETTINGS
                    ) {
                        showBtList()
                    }
                ),
                LayoutParams(
                    LayoutParams.MATCH_PARENT,
                    LayoutParams.WRAP_CONTENT
                )
            )

            addView(
                capsuleRow(
                    capsule(
                        icon = "airplane",
                        label = "طيران",
                        active = airplaneOn(),
                        accent = "#FFB547"
                    ) {
                        open(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
                    },
                    capsule(
                        icon = "hotspot",
                        label = "نقطة اتصال",
                        active = false,
                        accent = "#48DDB1"
                    ) {
                        open("android.settings.TETHER_SETTINGS")
                    }
                ),
                LayoutParams(
                    LayoutParams.MATCH_PARENT,
                    LayoutParams.WRAP_CONTENT
                )
            )
        }
    }

    private fun mediaCard(): LinearLayout {
        val card = LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(8), dp(8), dp(8))
            background = cardBg()
        }

        val title = TextView(context).apply {
            text = "لا يوجد تشغيل"
            textSize = 13f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }

        title.setOnClickListener { openPlayer() }
        mediaTitle = title

        card.addView(
            title,
            LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f)
        )

        val prev = IconView(context, "prev")
        val play = IconView(context, "play")
        val next = IconView(context, "next")
        mediaPlay = play

        prev.setOnClickListener {
            val c = controller()
            if (c != null) {
                c.transportControls.skipToPrevious()
            } else {
                sendKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            }
        }

        play.setOnClickListener {
            val c = controller()

            if (c != null) {
                if (c.playbackState?.state == PlaybackState.STATE_PLAYING) {
                    c.transportControls.pause()
                } else {
                    c.transportControls.play()
                }
            } else {
                sendKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            }

            handler.postDelayed({ refreshMedia() }, 300)
        }

        next.setOnClickListener {
            val c = controller()

            if (c != null) {
                c.transportControls.skipToNext()
            } else {
                sendKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            }
        }

        val row = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
        }

        for (v in listOf(prev, play, next)) {
            row.addView(
                v,
                LayoutParams(0, dp(38), 1f).apply {
                    setMargins(dp(8), 0, dp(8), 0)
                }
            )
        }

        card.addView(
            row,
            LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT
            )
        )

        refreshMedia()
        return card
    }

    private fun focusPill(): LinearLayout {
        val on = dndOn()

        val foreground = if (on) {
            Color.parseColor("#1C1C1E")
        } else {
            Color.WHITE
        }

        val pill = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(10), 0, dp(10), 0)
            background = cardBg(
                36,
                if (on) "#FFFFFFFF" else "#4D3A3A3C"
            )
        }

        val icon = IconView(context, "moon", foreground)

        val text = TextView(context).apply {
            this.text = "عدم الإزعاج"
            textSize = 13f
            maxLines = 1
            setTextColor(foreground)
            setPadding(dp(8), 0, 0, 0)
        }

        pill.addView(
            icon,
            LayoutParams(dp(24), dp(24))
        )
        pill.addView(text)

        pill.setOnClickListener { toggleDnd() }

        pill.setOnLongClickListener {
            open(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            true
        }

        return pill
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

        val top = LinearLayout(context).apply {
            orientation = HORIZONTAL
        }

        top.addView(connectivityCard(), weightLp(dp(140)))
        top.addView(mediaCard(), weightLp(dp(140)))
        addView(top)

        val mid = LinearLayout(context).apply {
            orientation = HORIZONTAL
        }

        val leftCol = LinearLayout(context).apply {
            orientation = VERTICAL
        }

        leftCol.addView(
            rowOf(
                cell(
                    "rotate",
                    rotateOn(),
                    h = 74
                ) {
                    toggleRotate()
                },
                cell(
                    bellName,
                    mode != AudioManager.RINGER_MODE_NORMAL,
                    h = 74
                ) {
                    cycleSound()
                }
            ),
            LayoutParams(LayoutParams.MATCH_PARENT, dp(74))
        )

        leftCol.addView(
            focusPill(),
            LayoutParams(LayoutParams.MATCH_PARENT, dp(66))
        )

        mid.addView(leftCol, weightLp(dp(150)))

        val sliders = LinearLayout(context).apply {
            orientation = HORIZONTAL
        }

        val maxB = maxBrightness()

        val curB = try {
            Settings.System.getInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS
            )
        } catch (e: Exception) {
            maxB / 2
        }

        val brightness = LiquidSlider(
            context,
            "sun",
            (curB * 100 / maxB).coerceIn(0, 100),
            true
        ) { p ->
            setBrightnessPercent(p)
        }

        val maxV = am.getStreamMaxVolume(
            AudioManager.STREAM_MUSIC
        ).coerceAtLeast(1)

        val curV = am.getStreamVolume(AudioManager.STREAM_MUSIC)

        val volume = LiquidSlider(
            context,
            "speaker",
            (curV * 100 / maxV).coerceIn(0, 100),
            false
        ) { p ->
            am.setStreamVolume(
                AudioManager.STREAM_MUSIC,
                Math.round(p * maxV / 100f),
                0
            )
        }

        brightnessSlider = brightness
        volumeSlider = volume
        brightness.setMusicLevel(lastMusicLevel)
        volume.setMusicLevel(lastMusicLevel)

        sliders.addView(
            brightness,
            LayoutParams(
                0,
                LayoutParams.MATCH_PARENT,
                1f
            ).apply {
                setMargins(dp(4), 0, dp(4), 0)
            }
        )

        sliders.addView(
            volume,
            LayoutParams(
                0,
                LayoutParams.MATCH_PARENT,
                1f
            ).apply {
                setMargins(dp(4), 0, dp(4), 0)
            }
        )

        mid.addView(sliders, weightLp(dp(150)))
        addView(mid)

        addView(
            rowOf(
                cell("torch", torchOn) {
                    toggleTorch()
                },
                cell("timer", false) {
                    open(AlarmClock.ACTION_SHOW_TIMERS)
                },
                cell("calc", false) {
                    openCalculator()
                },
                cell("camera", false) {
                    launch(
                        Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                    )
                }
            )
        )

        addView(
            rowOf(
                cell("shot", false) {
                    global(
                        android.accessibilityservice.AccessibilityService
                            .GLOBAL_ACTION_TAKE_SCREENSHOT
                    )
                },
                cell("qr", false) {
                    onClose()
                    BarService.instance?.readQr()
                },
                cell("lock", false) {
                    global(
                        android.accessibilityservice.AccessibilityService
                            .GLOBAL_ACTION_LOCK_SCREEN
                    )
                },
                cell("alarm", false) {
                    open(AlarmClock.ACTION_SHOW_ALARMS)
                }
            )
        )

        val more = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = cardBg(26)
        }

        more.addView(
            rowOf(
                cell("pin", false, 48, h = 60) {
                    open(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                },
                cell("globe", false, 48, h = 60) {
                    open(Settings.ACTION_WIRELESS_SETTINGS)
                },
                cell("battery", false, 48, h = 60) {
                    open(Settings.ACTION_BATTERY_SAVER_SETTINGS)
                },
                cell("contrast", false, 48, h = 60) {
                    open(Settings.ACTION_DISPLAY_SETTINGS)
                }
            )
        )

        more.addView(
            rowOf(
                cell("font", false, 48, h = 60) {
                    open(Settings.ACTION_DISPLAY_SETTINGS)
                },
                cell("phone", false, 48, h = 60) {
                    cycleVib(
                        "ring",
                        AudioAttributes.USAGE_NOTIFICATION_RINGTONE
                    )
                },
                cell("chat", false, 48, h = 60) {
                    cycleVib(
                        "notif",
                        AudioAttributes.USAGE_NOTIFICATION
                    )
                },
                cell("gear", false, 48, h = 60) {
                    open(Settings.ACTION_SETTINGS)
                }
            )
        )

        addView(
            more,
            LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(dp(4), dp(6), dp(4), dp(4))
            }
        )
    }
}


private class QuickPanelAudioPulse(
    private val context: Context,
    private val onLevel: (Float) -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())
    private var visualizer: android.media.audiofx.Visualizer? = null
    private var samples = ByteArray(0)
    private var running = false
    private var smoothLevel = 0f
    private var retryAfter = 0L

    private val reader = object : Runnable {
        override fun run() {
            if (!running) return
            val source = visualizer ?: return
            try {
                val result = source.getWaveForm(samples)
                if (result != android.media.audiofx.Visualizer.SUCCESS) {
                    throw IllegalStateException("Waveform unavailable: $result")
                }
                var sum = 0.0
                for (sample in samples) {
                    val centered = ((sample.toInt() and 0xFF) - 128) / 128.0
                    sum += centered * centered
                }
                val rms = kotlin.math.sqrt(sum / samples.size).toFloat()
                val target = (rms * 3.5f).coerceIn(0f, 1f)
                val factor = if (target > smoothLevel) 0.45f else 0.18f
                smoothLevel += (target - smoothLevel) * factor
                onLevel(smoothLevel)
                if (running) handler.postDelayed(this, 40L)
            } catch (_: Exception) {
                stop()
                retryAfter = android.os.SystemClock.uptimeMillis() + 5000L
            }
        }
    }

    fun start() {
        if (running) return
        if (android.os.SystemClock.uptimeMillis() < retryAfter) return
        if (context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        var candidate: android.media.audiofx.Visualizer? = null
        try {
            val source = android.media.audiofx.Visualizer(0)
            candidate = source
            val range = android.media.audiofx.Visualizer.getCaptureSizeRange()
            val size = 256.coerceIn(range[0], range[1])
            check(source.setCaptureSize(size) == android.media.audiofx.Visualizer.SUCCESS)
            check(source.setEnabled(true) == android.media.audiofx.Visualizer.SUCCESS)
            samples = ByteArray(size)
            visualizer = source
            smoothLevel = 0f
            running = true
            handler.removeCallbacks(reader)
            handler.post(reader)
        } catch (_: Exception) {
            try {
                candidate?.release()
            } catch (_: Exception) {
            }
            visualizer = null
            running = false
            retryAfter = android.os.SystemClock.uptimeMillis() + 5000L
            onLevel(0f)
        }
    }

    fun stop() {
        running = false
        handler.removeCallbacks(reader)
        val source = visualizer
        visualizer = null
        try {
            source?.setEnabled(false)
        } catch (_: Exception) {
        }
        try {
            source?.release()
        } catch (_: Exception) {
        }
        smoothLevel = 0f
        onLevel(0f)
    }
}
