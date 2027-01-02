package com.barlauncher

import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.AlarmClock
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class QuickPanel(context: Context, private val onClose: () -> Unit) : LinearLayout(context) {
    private var torchOn = false
    private val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val handler = Handler(Looper.getMainLooper())

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    init {
        orientation = VERTICAL
        setPadding(dp(2), dp(2), dp(2), dp(2))
        build()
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
            say("القوة: " + levelName(next) + " | يدعم تغيير الشدة: " + amp)
        } catch (e: Exception) {
            say("خطأ اهتزاز: " + (e.message ?: ""))
        }
        build()
    }

    private fun tile(
        icon: String,
        label: String,
        active: Boolean,
        longAction: String? = null,
        click: () -> Unit
    ): LinearLayout {
        val t = LinearLayout(context)
        t.orientation = VERTICAL
        t.gravity = Gravity.CENTER_HORIZONTAL
        t.setPadding(0, dp(5), 0, dp(3))

        val sq = TextView(context)
        sq.text = icon
        sq.textSize = 23f
        sq.gravity = Gravity.CENTER
        sq.setTextColor(if (active) Color.BLACK else Color.WHITE)
        val bg = GradientDrawable()
        bg.shape = GradientDrawable.RECTANGLE
        bg.cornerRadius = dp(20).toFloat()
        bg.setColor(if (active) Color.WHITE else Color.parseColor("#4D3A3A3C"))
        bg.setStroke(dp(1), Color.parseColor("#22FFFFFF"))
        sq.background = bg
        t.addView(sq, LayoutParams(dp(60), dp(60)))

        val l = TextView(context)
        l.text = label
        l.textSize = 10f
        l.setTextColor(Color.parseColor("#CCFFFFFF"))
        l.gravity = Gravity.CENTER
        l.maxLines = 1
        l.ellipsize = TextUtils.TruncateAt.END
        val llp = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        llp.topMargin = dp(4)
        t.addView(l, llp)

        t.setOnClickListener { click() }
        if (longAction != null) {
            t.setOnLongClickListener {
                open(longAction)
                true
            }
        }
        t.layoutParams = LayoutParams(0, dp(92), 1f)
        return t
    }

    private fun spacer(): View {
        val v = View(context)
        v.layoutParams = LayoutParams(0, dp(92), 1f)
        return v
    }

    private fun row(vararg tiles: View): LinearLayout {
        val r = LinearLayout(context)
        r.orientation = HORIZONTAL
        for (t in tiles) r.addView(t)
        return r
    }

    private fun build() {
        removeAllViews()
        val mode = am.ringerMode
        val soundIcon = when (mode) {
            AudioManager.RINGER_MODE_NORMAL -> "🔔"
            AudioManager.RINGER_MODE_VIBRATE -> "📳"
            else -> "🔕"
        }
        val soundLabel = when (mode) {
            AudioManager.RINGER_MODE_NORMAL -> "رنين"
            AudioManager.RINGER_MODE_VIBRATE -> "اهتزاز"
            else -> "صامت"
        }
        val ringKey = "ring"
        val notifKey = "notif"

        addView(
            row(
                tile("📶", "Wi-Fi", false, Settings.ACTION_WIFI_SETTINGS) {
                    open("android.settings.panel.action.WIFI")
                },
                tile("🔵", "بلوتوث", btOn(), Settings.ACTION_BLUETOOTH_SETTINGS) { showBtList() },
                tile("🔦", "الكشاف", torchOn) { toggleTorch() },
                tile(soundIcon, soundLabel, mode != AudioManager.RINGER_MODE_NORMAL) { cycleSound() }
            )
        )
        addView(
            row(
                tile("✈", "الطيران", false) { open(Settings.ACTION_AIRPLANE_MODE_SETTINGS) },
                tile("📍", "الموقع", false) { open(Settings.ACTION_LOCATION_SOURCE_SETTINGS) },
                tile("🌐", "الشبكة", false) { open(Settings.ACTION_WIRELESS_SETTINGS) },
                tile("⚙", "الإعدادات", false) { open(Settings.ACTION_SETTINGS) }
            )
        )
        addView(
            row(
                tile("📞", "رنين: " + levelName(vibLevel(ringKey)), false) {
                    cycleVib(ringKey, AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                },
                tile("💬", "إشعار: " + levelName(vibLevel(notifKey)), false) {
                    cycleVib(notifKey, AudioAttributes.USAGE_NOTIFICATION)
                },
                tile("🔍", "قراءة QR", false) {
                    onClose()
                    BarService.instance?.readQr()
                },
                tile("🌙", "عدم الإزعاج", dndOn(), Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS) {
                    toggleDnd()
                }
            )
        )
        addView(
            row(
                tile("🔄", "التدوير", rotateOn()) { toggleRotate() },
                tile("🔋", "توفير الطاقة", false) { open(Settings.ACTION_BATTERY_SAVER_SETTINGS) },
                tile("📡", "النقطة الساخنة", false) { open("android.settings.TETHER_SETTINGS") },
                tile("🌓", "الوضع الداكن", false) { open(Settings.ACTION_DISPLAY_SETTINGS) }
            )
        )
        addView(
            row(
                tile("🔒", "قفل الشاشة", false) {
                    global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
                },
                tile("📷", "لقطة الشاشة", false) {
                    global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
                },
                tile("⏰", "المنبّه", false) { open(AlarmClock.ACTION_SHOW_ALARMS) },
                tile("⏱", "المؤقّت", false) { open(AlarmClock.ACTION_SHOW_TIMERS) }
            )
        )
        addView(
            row(
                tile("🧮", "الآلة الحاسبة", false) { openCalculator() },
                tile("🔠", "حجم الخط", false) { open(Settings.ACTION_DISPLAY_SETTINGS) },
                spacer(),
                spacer()
            )
        )
    }
}
