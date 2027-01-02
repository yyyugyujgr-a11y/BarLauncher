package com.barlauncher

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.drawable.GradientDrawable
import android.media.ExifInterface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.io.File

class SettingsActivity : Activity() {

    private val accent = Color.parseColor("#4DD0C4")
    private lateinit var box: LinearLayout
    private var card: LinearLayout? = null

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun lockDir(): File {
        val d = File(filesDir, "lock")
        d.mkdirs()
        return d
    }

    private fun saveImage(u: Uri, name: String): Boolean {
        try {
            val o = BitmapFactory.Options()
            o.inJustDecodeBounds = true
            contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, o) }
            var s = 1
            val m = Math.max(o.outWidth, o.outHeight)
            while (m / s > 2000) s *= 2
            val o2 = BitmapFactory.Options()
            o2.inSampleSize = s
            var bmp = contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, o2) }
                ?: return false
            val ori = contentResolver.openInputStream(u)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)
            } ?: 1
            val deg = when (ori) {
                6 -> 90f
                3 -> 180f
                8 -> 270f
                else -> 0f
            }
            if (deg != 0f) {
                val mx = Matrix()
                mx.postRotate(deg)
                bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, mx, true)
            }
            File(lockDir(), name).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            return true
        } catch (e: Exception) {
            return false
        }
    }

    private fun pickPhotos() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE)
        i.type = "image/*"
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        startActivityForResult(i, 77)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 77 || resultCode != RESULT_OK || data == null) return
        val uris = mutableListOf<Uri>()
        val cd = data.clipData
        if (cd != null) {
            for (k in 0 until cd.itemCount) uris.add(cd.getItemAt(k).uri)
        } else if (data.data != null) {
            uris.add(data.data!!)
        }
        Toast.makeText(this, "جارٍ حفظ " + uris.size + " صورة...", Toast.LENGTH_SHORT).show()
        Thread {
            var ok = 0
            val stamp = System.currentTimeMillis()
            for ((idx, u) in uris.withIndex()) {
                if (saveImage(u, "p_" + stamp + "_" + idx + ".jpg")) ok++
            }
            runOnUiThread {
                Toast.makeText(this, "تم حفظ " + ok + " من " + uris.size, Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(40), dp(16), dp(32))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        box.addView(TextView(this).apply {
            text = "إعدادات اللانشر"
            textSize = 24f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(16))
        })

        section("الأيقونات")
        addSlider("حجم الأيقونة", "iconSize", 32, 72, Prefs.iconSize(this))
        addSlider("عدد الأعمدة", "columns", 3, 6, Prefs.columns(this))
        addSlider("المسافة من الأعلى", "topMargin", 90, 300, Prefs.topMargin(this))

        section("المظهر")
        addSwitch("إظهار أسماء التطبيقات", "showLabels", Prefs.showLabels(this))
        addSwitch("أيقونات دائرية", "circleIcons", Prefs.circleIcons(this))
        addSwitch("إظهار شريط البحث", "showSearch", Prefs.showSearch(this))

        section("الموسيقى")
        addSlider("مدة الظهور (ثوانٍ)", "musicSeconds", 2, 20, Prefs.musicSeconds(this))

        section("الشريط السفلي")
        addSlider("عدد التطبيقات الأخيرة", "appsCount", 3, 8, Prefs.appsCount(this))
        addSlider("مسافة سحب الخط الأبيض", "swipeDistance", 10, 100, Prefs.swipeDistance(this))
        addSwitch("إظهار الخط الأبيض", "handleVisible", Prefs.handleVisible(this))
        addSlider("شفافية الخط الأبيض (%)", "panelOpacity", 30, 100, Prefs.panelOpacity(this))

        section("شاشة القفل")
        addLockSwitch()
        addButton("اختيار صور لشاشة القفل") { pickPhotos() }
        addButton("حذف كل صور شاشة القفل") {
            val n = lockDir().listFiles()?.count { it.delete() } ?: 0
            Toast.makeText(this, "تم حذف " + n + " صورة", Toast.LENGTH_SHORT).show()
        }

        section("أدوات")
        addButton("📷 قارئ كلمة سر الواي فاي") {
            startActivity(Intent(this, WifiScanActivity::class.java))
        }

        box.addView(TextView(this).apply {
            text = "التغييرات تظهر عند الرجوع للشاشة الرئيسية"
            setTextColor(Color.GRAY)
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(0, dp(20), 0, dp(12))
        })

        val reset = TextView(this).apply {
            text = "استعادة الافتراضي"
            textSize = 15f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, dp(14))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#33FFFFFF"))
                cornerRadius = dp(16).toFloat()
            }
            setOnClickListener {
                val c = this@SettingsActivity
                Prefs.setInt(c, "iconSize", 46)
                Prefs.setInt(c, "columns", 4)
                Prefs.setInt(c, "topMargin", 110)
                Prefs.setInt(c, "musicSeconds", 6)
                Prefs.setInt(c, "appsCount", 5)
                Prefs.setInt(c, "swipeDistance", 30)
                Prefs.setInt(c, "panelOpacity", 90)
                Prefs.setBool(c, "handleVisible", true)
                Prefs.setBool(c, "showLabels", true)
                Prefs.setBool(c, "circleIcons", false)
                Prefs.setBool(c, "showSearch", true)
                getSharedPreferences("barlock", MODE_PRIVATE).edit().putBoolean("enabled", true).apply()
                recreate()
            }
        }
        box.addView(reset)

        setContentView(ScrollView(this).apply {
            setBackgroundColor(Color.BLACK)
            isFillViewport = true
            addView(box)
        })
    }

    private fun section(name: String) {
        box.addView(TextView(this).apply {
            text = name
            textSize = 13f
            setTextColor(accent)
            setPadding(dp(8), dp(16), dp(8), dp(6))
        })
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(12))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1C1C1E"))
                cornerRadius = dp(20).toFloat()
            }
        }
        card = c
        box.addView(c, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun addLockSwitch() {
        val sp = getSharedPreferences("barlock", MODE_PRIVATE)
        val sw = Switch(this).apply {
            text = "تفعيل شاشة القفل الخاصة"
            setTextColor(Color.WHITE)
            textSize = 15f
            isChecked = sp.getBoolean("enabled", true)
            setPadding(0, dp(12), 0, dp(4))
            setOnCheckedChangeListener { _, v ->
                sp.edit().putBoolean("enabled", v).apply()
            }
        }
        card?.addView(sw)
    }

    private fun addButton(label: String, action: () -> Unit) {
        val b = TextView(this).apply {
            text = label
            textSize = 15f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, dp(14))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#33FFFFFF"))
                cornerRadius = dp(16).toFloat()
            }
            setOnClickListener { action() }
        }
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = dp(6)
        card?.addView(b, lp)
    }

    private fun addSlider(label: String, key: String, min: Int, max: Int, current: Int) {
        val tv = TextView(this).apply {
            text = "$label: $current"
            setTextColor(Color.WHITE)
            textSize = 15f
            setPadding(0, dp(10), 0, dp(4))
        }
        val sb = SeekBar(this).apply {
            this.max = max - min
            progress = current.coerceIn(min, max) - min
            progressTintList = ColorStateList.valueOf(accent)
            thumbTintList = ColorStateList.valueOf(accent)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    tv.text = "$label: ${p + min}"
                    if (fromUser) Prefs.setInt(this@SettingsActivity, key, p + min)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        card?.addView(tv)
        card?.addView(sb)
    }

    private fun addSwitch(label: String, key: String, current: Boolean) {
        val sw = Switch(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 15f
            isChecked = current
            setPadding(0, dp(12), 0, dp(4))
            setOnCheckedChangeListener { _, v ->
                Prefs.setBool(this@SettingsActivity, key, v)
            }
        }
        card?.addView(sw)
    }
}
