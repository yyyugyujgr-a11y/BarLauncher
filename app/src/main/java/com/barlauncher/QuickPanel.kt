package com.barlauncher

import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.graphics.Color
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
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class QuickPanel(context: Context, private val onClose: () -> Unit) : LinearLayout(context) {
    private var torchOn = false
    private val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val handler = Handler(Looper.getMainLooper())

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    init {
        orientation = VERTICAL
        setPadding(dp(10), dp(10), dp(10), dp(10))
        val bg = GradientDrawable()
        bg.setColor(Color.argb(Prefs.panelOpacity(context) * 255 / 100, 20, 20, 20))
        bg.cornerRadius = dp(28).toFloat()
        bg.setStroke(dp(1), Color.parseColor("#33FFFFFF"))
        background = bg
        build()
    }

    private fun say(msg: String) {
        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
    }

    private fun open(action: String) {
        try {
            val i = Intent(action)
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(i)
        } catch (e: Exception) {
        }
        onClose()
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

    private fun vibLevel(key: String): Int {
        return try {
            Settings.System.getInt(context.contentResolver, key, 2)
        } catch (e: Exception) {
            2
        }
    }

    private fun levelName(v: Int): String {
        return when (v) {
            0 -> "إيقاف"
            1 -> "ضعيف"
            2 -> "متوسط"
            else -> "قوي"
        }
    }

    private fun cycleVib(key: String, usage: Int) {
        val can = Settings.System.canWrite(context)
        if (!can) {
            say("لا يوجد إذن تعديل الإعدادات")
            try {
                val i = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS)
                i.data = Uri.parse("package:" + context.packageName)
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(i)
            } catch (e: Exception) {
            }
            onClose()
            return
        }
        val cur = vibLevel(key)
        val next = if (cur >= 3 || cur < 1) 1 else cur + 1
        var ok = false
        var err = ""
        try {
            ok = Settings.System.putInt(context.contentResolver, key, next)
        } catch (e: Exception) {
            err = e.javaClass.simpleName + " " + (e.message ?: "")
        }
        val after = vibLevel(key)
        say("قبل=" + cur + " كتبت=" + next + " نجح=" + ok + " بعد=" + after + " " + err)
        try {
            val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            val attrs = AudioAttributes.Builder().setUsage(usage).build()
            vib.vibrate(VibrationEffect.createOneShot(350, VibrationEffect.DEFAULT_AMPLITUDE), attrs)
        } catch (e: Exception) {
            say("خطأ اهتزاز: " + (e.message ?: ""))
        }
        build()
    }

    private fun tile(icon: String, label: String, active: Boolean, click: () -> Unit): LinearLayout {
        val t = LinearLayout(context)
        t.orientation = VERTICAL
        t.gravity = Gravity.CENTER
        val bg = GradientDrawable()
        bg.setColor(if (active) Color.parseColor("#994DD0C4") else Color.parseColor("#33FFFFFF"))
        bg.cornerRadius = dp(18).toFloat()
        t.background = bg
        val i = TextView(context)
        i.text = icon
        i.textSize = 22f
        i.gravity = Gravity.CENTER
        val l = TextView(context)
        l.text = label
        l.textSize = 10f
        l.setTextColor(Color.WHITE)
        l.gravity = Gravity.CENTER
        l.maxLines = 1
        t.addView(i)
        t.addView(l)
        t.setOnClickListener { click() }
        val lp = LayoutParams(0, dp(74), 1f)
        lp.setMargins(dp(4), dp(4), dp(4), dp(4))
        t.layoutParams = lp
        return t
    }

    private fun spacer(): View {
        val v = View(context)
        val lp = LayoutParams(0, dp(74), 1f)
        lp.setMargins(dp(4), dp(4), dp(4), dp(4))
        v.layoutParams = lp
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
        val ringKey = "ring_vibration_intensity"
        val notifKey = "notification_vibration_intensity"

        addView(
            row(
                tile("📶", "Wi-Fi", false) { open(Settings.Panel.ACTION_INTERNET_CONNECTIVITY) },
                tile("🔵", "بلوتوث", btOn()) { toggleBt() },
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
                spacer(),
                spacer()
            )
        )
    }
}
