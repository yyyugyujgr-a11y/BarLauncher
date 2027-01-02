package com.barlauncher

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Resources
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.provider.Settings
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextClock
import android.widget.TextView

class ShadePanel(context: Context, private val onClose: () -> Unit) : LinearLayout(context) {

    private val notifSection = LinearLayout(context)
    private val notifBox = LinearLayout(context)
    private val notifScroll = ScrollView(context)

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun gap(v: Int) = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
        topMargin = dp(v)
    }

    private fun refreshNotifs() {
        notifBox.removeAllViews()
        val l = MediaListener.instance
        val list = try {
            l?.activeNotifications?.toList()
        } catch (e: Exception) {
            null
        }
        val pm = context.packageManager
        var count = 0
        if (l != null && list != null) {
            val sorted = list.sortedByDescending { it.postTime }
            for (sbn in sorted) {
                val n = sbn.notification
                if (sbn.packageName == context.packageName) continue
                if (sbn.isOngoing) continue
                if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) continue
                if (n.category == Notification.CATEGORY_TRANSPORT) continue
                val title = n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
                val text = n.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
                if (title.isEmpty() && text.isEmpty()) continue

                val row = LinearLayout(context)
                row.orientation = HORIZONTAL
                row.gravity = Gravity.CENTER_VERTICAL
                row.setPadding(dp(10), dp(8), dp(6), dp(8))
                val rbg = GradientDrawable()
                rbg.setColor(Color.parseColor("#26FFFFFF"))
                rbg.cornerRadius = dp(16).toFloat()
                row.background = rbg

                val icon = ImageView(context)
                try {
                    icon.setImageDrawable(pm.getApplicationIcon(sbn.packageName))
                } catch (e: Exception) {
                }
                row.addView(icon, LayoutParams(dp(32), dp(32)))

                val col = LinearLayout(context)
                col.orientation = VERTICAL
                col.setPadding(dp(10), 0, dp(10), 0)
                val t1 = TextView(context)
                t1.text = title
                t1.setTextColor(Color.WHITE)
                t1.textSize = 14f
                t1.maxLines = 1
                t1.ellipsize = android.text.TextUtils.TruncateAt.END
                val t2 = TextView(context)
                t2.text = text
                t2.setTextColor(Color.parseColor("#B3FFFFFF"))
                t2.textSize = 12f
                t2.maxLines = 2
                t2.ellipsize = android.text.TextUtils.TruncateAt.END
                col.addView(t1)
                col.addView(t2)
                row.addView(col, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))

                val x = TextView(context)
                x.text = "✕"
                x.textSize = 16f
                x.setTextColor(Color.parseColor("#B3FFFFFF"))
                x.setPadding(dp(12), dp(8), dp(12), dp(8))
                x.setOnClickListener {
                    try {
                        l.cancelNotification(sbn.key)
                    } catch (e: Exception) {
                    }
                    postDelayed({ refreshNotifs() }, 250)
                }
                row.addView(x)

                row.setOnClickListener {
                    try {
                        n.contentIntent?.send()
                    } catch (e: Exception) {
                    }
                    onClose()
                }
                notifBox.addView(row, gap(6))
                count++
            }
        }
        notifSection.visibility = if (count == 0) GONE else VISIBLE
        val lp = notifScroll.layoutParams
        if (lp != null) {
            lp.height = if (count > 3) dp(240) else LayoutParams.WRAP_CONTENT
            notifScroll.layoutParams = lp
        }
    }

    init {
        orientation = VERTICAL
        setPadding(dp(10), dp(14), dp(10), dp(14))
        val bg = GradientDrawable()
        bg.setColor(Color.argb(Prefs.shadeOpacity(context) * 255 / 100, 0, 0, 0))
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

        notifSection.orientation = VERTICAL
        val head = LinearLayout(context)
        head.orientation = HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        head.setPadding(dp(8), 0, dp(8), 0)
        val title = TextView(context)
        title.text = "الإشعارات"
        title.textSize = 15f
        title.setTextColor(Color.WHITE)
        val clear = TextView(context)
        clear.text = "مسح الكل"
        clear.textSize = 13f
        clear.setTextColor(Color.parseColor("#7FB3FF"))
        clear.setPadding(dp(10), dp(6), dp(10), dp(6))
        clear.setOnClickListener {
            try {
                MediaListener.instance?.cancelAllNotifications()
            } catch (e: Exception) {
            }
            postDelayed({ refreshNotifs() }, 300)
        }
        head.addView(title, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        head.addView(clear)
        notifSection.addView(head, gap(0))
        notifBox.orientation = VERTICAL
        notifScroll.addView(notifBox)
        notifSection.addView(notifScroll, gap(4))
        addView(notifSection, gap(12))

        addView(QuickPanel(context, onClose), gap(10))
        addView(MediaBar(context, onClose), gap(8))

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

        val maxB = try {
            val id = Resources.getSystem().getIdentifier("config_screenBrightnessSettingMaximum", "integer", "android")
            if (id > 0) Resources.getSystem().getInteger(id) else 255
        } catch (e: Exception) {
            255
        }

        val sb = SeekBar(context)
        sb.max = maxB
        sb.progress = try {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        } catch (e: Exception) {
            maxB / 2
        }
        sb.progressTintList = ColorStateList.valueOf(Color.WHITE)
        sb.thumbTintList = ColorStateList.valueOf(Color.WHITE)
        sb.progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#55FFFFFF"))
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) {
                if (!fromUser) return
                if (Settings.System.canWrite(context)) {
                    val minB = maxB / 50 + 1
                    val v = if (p < minB) minB else p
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

        refreshNotifs()
    }

    fun setMode(controlCenter: Boolean) {
        for (i in 0..2) {
            getChildAt(i).visibility = if (controlCenter) GONE else VISIBLE
        }
        for (i in 3..5) {
            getChildAt(i).visibility = if (controlCenter) VISIBLE else GONE
        }
        if (!controlCenter) refreshNotifs()
    }
}
