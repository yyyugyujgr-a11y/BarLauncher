package com.barlauncher

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.view.Gravity
import android.view.KeyEvent
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

class MediaBar(context: Context) : LinearLayout(context) {
    private val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val seek = SeekBar(context)

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun sendKey(code: Int) {
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    private fun button(text: String, code: Int): TextView {
        val b = TextView(context)
        b.text = text
        b.textSize = 22f
        b.setTextColor(Color.WHITE)
        b.setPadding(dp(12), dp(8), dp(12), dp(8))
        b.setOnClickListener { sendKey(code) }
        return b
    }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(12), dp(6), dp(12), dp(6))
        val bg = GradientDrawable()
        bg.setColor(Color.parseColor("#CC222222"))
        bg.cornerRadius = dp(24).toFloat()
        background = bg

        addView(button("⏮", KeyEvent.KEYCODE_MEDIA_PREVIOUS))
        addView(button("⏯", KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
        addView(button("⏭", KeyEvent.KEYCODE_MEDIA_NEXT))

        seek.max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        seek.progress = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) {
                if (fromUser) am.setStreamVolume(AudioManager.STREAM_MUSIC, p, 0)
            }
            override fun onStartTrackingTouch(s: SeekBar) {}
            override fun onStopTrackingTouch(s: SeekBar) {}
        })
        addView(seek, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
    }

    fun refresh() {
        seek.progress = am.getStreamVolume(AudioManager.STREAM_MUSIC)
    }
}
