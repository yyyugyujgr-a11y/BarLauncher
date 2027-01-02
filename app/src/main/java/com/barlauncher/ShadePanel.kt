package com.barlauncher

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.provider.Settings
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextClock
import android.widget.TextView

class ShadePanel(context: Context, private val onClose: () -> Unit) : LinearLayout(context) {

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun gap(v: Int) = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
        topMargin = dp(v)
    }

    init {
        orientation = VERTICAL
        setPadding(dp(10), dp(14), dp(10), dp(14))
        val bg = GradientDrawable()
        bg.setColor(Color.parseColor("#E6000000"))
        bg.cornerRadius = dp(30).toFloat()
        bg.setStroke(dp(1), Color.parseColor("#33FFFFFF"))
        background = bg

        val time = TextClock(context)
        time.format12Hour = "hh:mm"
        time.format24Hour = "HH:mm"
        time.textSize = 44f
        time.setTextColor(Color.WHITE)
        time.gravity = Gravity.CENTER
        addView(time, gap(0))

        val date = TextClock(context)
        date.format12Hour = "EEEE، d MMMM"
        date.format24Hour = "EEEE، d MMMM"
        date.textSize = 14f
        date.setTextColor(Color.parseColor("#B3FFFFFF"))
        date.gravity = Gravity.CENTER
        addView(date, gap(0))

        addView(QuickPanel(context, onClose), gap(10))
        addView(MediaBar(context), gap(8))

        val row = LinearLayout(context)
        row.orientation = HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(dp(14), 0, dp(14), 0)
        val low = TextView(context)
        low.text = "🔅"
        low.textSize = 16f
        val high = TextView(context)
        high.text = "🔆"
        high.textSize = 16f

        val sb = SeekBar(context)
        sb.max = 255
        sb.progress = try {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        } catch (e: Exception) {
            128
        }
        sb.progressTintList = ColorStateList.valueOf(Color.WHITE)
        sb.thumbTintList = ColorStateList.valueOf(Color.WHITE)
        sb.progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#55FFFFFF"))
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) {
                if (!fromUser) return
                if (Settings.System.canWrite(context)) {
                    val v = if (p < 5) 5 else p
                    Settings.System.putInt(
                        context.contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                    )
                    Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, v)
                } else {
                    val i = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS)
                    i.data = Uri.parse("package:" + context.packageName)
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(i)
                    onClose()
                }
            }
            override fun onStartTrackingTouch(s: SeekBar) {}
            override fun onStopTrackingTouch(s: SeekBar) {}
        })
        row.addView(low)
        row.addView(sb, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        row.addView(high)
        addView(row, gap(10))
    }
}
