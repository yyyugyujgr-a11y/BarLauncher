package com.barlauncher

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

class SettingsActivity : Activity() {

    private val accent = Color.parseColor("#4DD0C4")
    private lateinit var box: LinearLayout
    private var card: LinearLayout? = null

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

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
        addSlider("شفافية الموسيقى واللوحة (%)", "panelOpacity", 30, 100, Prefs.panelOpacity(this))

        section("الستار")
        addSlider("شفافية الستار (%)", "shadeOpacity", 10, 100, Prefs.shadeOpacity(this))

        section("الموسيقى")
        addSlider("مدة الظهور (ثوانٍ)", "musicSeconds", 2, 20, Prefs.musicSeconds(this))

        section("الشريط السفلي")
        addSlider("عدد التطبيقات الأخيرة", "appsCount", 3, 8, Prefs.appsCount(this))
        addSlider("مسافة سحب الخط الأبيض", "swipeDistance", 10, 100, Prefs.swipeDistance(this))
        addSwitch("إظهار الخط الأبيض", "handleVisible", Prefs.handleVisible(this))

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
                Prefs.setInt(c, "shadeOpacity", 90)
                Prefs.setBool(c, "handleVisible", true)
                Prefs.setBool(c, "showLabels", true)
                Prefs.setBool(c, "circleIcons", false)
                Prefs.setBool(c, "showSearch", true)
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
        card?.addView(b)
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
