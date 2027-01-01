package com.barlauncher

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

class SettingsActivity : Activity() {

    private lateinit var box: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 80, 48, 48)
            setBackgroundColor(Color.BLACK)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        val title = TextView(this).apply {
            text = "إعدادات اللانشر"
            textSize = 24f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 40)
        }
        box.addView(title)

        addSlider("حجم الأيقونة", "iconSize", 32, 72, Prefs.iconSize(this))
        addSlider("عدد الأعمدة", "columns", 3, 6, Prefs.columns(this))
        addSlider("المسافة من الأعلى", "topMargin", 0, 300, Prefs.topMargin(this))
        addSlider("مدة ظهور الموسيقى (ثوانٍ)", "musicSeconds", 2, 20, Prefs.musicSeconds(this))
        addSlider("عدد التطبيقات في النافذة", "appsCount", 3, 8, Prefs.appsCount(this))
        addSlider("مسافة سحب الخط الأبيض", "swipeDistance", 10, 100, Prefs.swipeDistance(this))

        val sw = Switch(this).apply {
            text = "إظهار الخط الأبيض"
            setTextColor(Color.WHITE)
            textSize = 16f
            isChecked = Prefs.handleVisible(this@SettingsActivity)
            setPadding(0, 24, 0, 24)
            setOnCheckedChangeListener { _, v ->
                Prefs.setBool(this@SettingsActivity, "handleVisible", v)
            }
        }
        box.addView(sw)

        val note = TextView(this).apply {
            text = "بعض التغييرات تظهر بعد الرجوع للشاشة الرئيسية"
            setTextColor(Color.GRAY)
            textSize = 13f
            setPadding(0, 32, 0, 0)
        }
        box.addView(note)

        setContentView(ScrollView(this).apply { addView(box) })
    }

    private fun addSlider(label: String, key: String, min: Int, max: Int, current: Int) {
        val tv = TextView(this).apply {
            text = "$label: $current"
            setTextColor(Color.WHITE)
            textSize = 16f
            setPadding(0, 24, 0, 8)
        }
        val sb = SeekBar(this).apply {
            this.max = max - min
            progress = current.coerceIn(min, max) - min
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    tv.text = "$label: ${p + min}"
                    if (fromUser) Prefs.setInt(this@SettingsActivity, key, p + min)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        box.addView(tv)
        box.addView(sb)
    }
}
