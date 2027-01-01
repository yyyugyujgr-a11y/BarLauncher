package com.barlauncher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

class MediaBar(context: Context) : LinearLayout(context) {
    private val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val msm = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val comp = ComponentName(context, MediaListener::class.java)
    private val seek = SeekBar(context)
    private val title = TextView(context)
    private val playBtn = TextView(context)
    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, 1000)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun granted(): Boolean {
        val list = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        return list?.contains(context.packageName) == true
    }

    private fun controller(): MediaController? {
        return try {
            val list = msm.getActiveSessions(comp)
            list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
                ?: list.firstOrNull()
        } catch (e: SecurityException) {
            null
        }
    }

    private fun sendKey(code: Int) {
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    private fun button(text: String): TextView {
        val b = TextView(context)
        b.text = text
        b.textSize = 22f
        b.setTextColor(Color.WHITE)
        b.setPadding(dp(12), dp(6), dp(12), dp(6))
        return b
    }

    init {
        orientation = VERTICAL
        setPadding(dp(12), dp(8), dp(12), dp(6))
        val bg = GradientDrawable()
        bg.setColor(Color.parseColor("#CC222222"))
        bg.cornerRadius = dp(24).toFloat()
        background = bg

        title.textSize = 12f
        title.setTextColor(Color.WHITE)
        title.gravity = Gravity.CENTER
        title.maxLines = 1
        title.ellipsize = TextUtils.TruncateAt.END
        title.setOnClickListener {
            if (!granted()) {
                val i = Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(i)
            }
        }
        addView(title, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        val row = LinearLayout(context)
        row.orientation = HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL

        val prev = button("⏮")
        prev.setOnClickListener {
            val c = controller()
            if (c != null) c.transportControls.skipToPrevious() else sendKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }
        playBtn.text = "▶"
        playBtn.textSize = 22f
        playBtn.setTextColor(Color.WHITE)
        playBtn.setPadding(dp(12), dp(6), dp(12), dp(6))
        playBtn.setOnClickListener {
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
            handler.postDelayed({ refresh() }, 300)
        }
        val next = button("⏭")
        next.setOnClickListener {
            val c = controller()
            if (c != null) c.transportControls.skipToNext() else sendKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        }

        row.addView(prev)
        row.addView(playBtn)
        row.addView(next)

        seek.max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        seek.progress = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) {
                if (fromUser) am.setStreamVolume(AudioManager.STREAM_MUSIC, p, 0)
            }
            override fun onStartTrackingTouch(s: SeekBar) {}
            override fun onStopTrackingTouch(s: SeekBar) {}
        })
        row.addView(seek, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        handler.post(ticker)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        handler.removeCallbacks(ticker)
    }

    fun refresh() {
        seek.progress = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (!granted()) {
            title.text = "اضغط هنا لتفعيل صلاحية الإشعارات"
            return
        }
        val c = controller()
        if (c == null) {
            title.text = "لا توجد موسيقى"
            playBtn.text = "▶"
            return
        }
        val name = c.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
        val artist = c.metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
        title.text = when {
            name != null && artist != null -> "$name - $artist"
            name != null -> name
            else -> "موسيقى"
        }
        playBtn.text = if (c.playbackState?.state == PlaybackState.STATE_PLAYING) "⏸" else "▶"
    }
}
