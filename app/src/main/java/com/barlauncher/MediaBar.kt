package com.barlauncher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

class MediaBar(context: Context, private val onClose: () -> Unit = {}) : LinearLayout(context) {
    private val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val msm = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val comp = ComponentName(context, MediaListener::class.java)
    private val seek = SeekBar(context)
    private val progress = SeekBar(context)
    private val art = ImageView(context)
    private val title = TextView(context)
    private val artistView = TextView(context)
    private val timeNow = TextView(context)
    private val timeEnd = TextView(context)
    private val playBtn = TextView(context)
    private val handler = Handler(Looper.getMainLooper())
    private var dragging = false
    private var lastRebind = 0L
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

    private fun openPlayer() {
        val c = controller() ?: return
        var ok = false
        try {
            c.sessionActivity?.send()
            ok = c.sessionActivity != null
        } catch (e: Exception) {
        }
        if (!ok) {
            val i = context.packageManager.getLaunchIntentForPackage(c.packageName)
            if (i != null) {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(i)
            }
        }
        onClose()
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
        b.gravity = Gravity.CENTER
        return b
    }

    private fun fmt(ms: Long): String {
        val s = (ms / 1000).coerceAtLeast(0)
        return String.format("%d:%02d", s / 60, s % 60)
    }

    private fun tint(s: SeekBar) {
        s.progressTintList = ColorStateList.valueOf(Color.WHITE)
        s.thumbTintList = ColorStateList.valueOf(Color.WHITE)
        s.progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#55FFFFFF"))
    }

    init {
        orientation = VERTICAL
        setPadding(dp(20), dp(16), dp(20), dp(14))
        val bg = GradientDrawable()
        bg.setColor(Color.argb(Prefs.panelOpacity(context) * 255 / 100, 20, 20, 20))
        bg.cornerRadius = dp(32).toFloat()
        bg.setStroke(dp(1), Color.parseColor("#33FFFFFF"))
        background = bg

        val artBg = GradientDrawable()
        artBg.setColor(Color.parseColor("#33FFFFFF"))
        artBg.cornerRadius = dp(20).toFloat()
        art.background = artBg
        art.scaleType = ImageView.ScaleType.CENTER_CROP
        art.clipToOutline = true
        art.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, o: Outline) {
                o.setRoundRect(0, 0, v.width, v.height, dp(20).toFloat())
            }
        }
        art.setOnClickListener { openPlayer() }
        val artLp = LayoutParams(dp(130), dp(130))
        artLp.gravity = Gravity.CENTER_HORIZONTAL
        addView(art, artLp)

        title.textSize = 15f
        title.setTypeface(null, Typeface.BOLD)
        title.setTextColor(Color.WHITE)
        title.gravity = Gravity.CENTER
        title.maxLines = 1
        title.ellipsize = TextUtils.TruncateAt.END
        title.setOnClickListener {
            if (!granted()) {
                val i = Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(i)
                onClose()
            } else {
                openPlayer()
            }
        }
        val tlp = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        tlp.topMargin = dp(10)
        addView(title, tlp)

        artistView.textSize = 12f
        artistView.setTextColor(Color.parseColor("#B3FFFFFF"))
        artistView.gravity = Gravity.CENTER
        artistView.maxLines = 1
        artistView.ellipsize = TextUtils.TruncateAt.END
        val alp = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        alp.topMargin = dp(2)
        addView(artistView, alp)

        val pRow = LinearLayout(context)
        pRow.orientation = HORIZONTAL
        pRow.gravity = Gravity.CENTER_VERTICAL
        timeNow.textSize = 11f
        timeNow.setTextColor(Color.parseColor("#B3FFFFFF"))
        timeNow.text = "0:00"
        timeEnd.textSize = 11f
        timeEnd.setTextColor(Color.parseColor("#B3FFFFFF"))
        timeEnd.text = "0:00"
        tint(progress)
        progress.max = 1
        progress.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) {
                if (fromUser) timeNow.text = fmt(p.toLong())
            }
            override fun onStartTrackingTouch(s: SeekBar) {
                dragging = true
            }
            override fun onStopTrackingTouch(s: SeekBar) {
                controller()?.transportControls?.seekTo(s.progress.toLong())
                dragging = false
            }
        })
        pRow.addView(timeNow)
        pRow.addView(progress, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        pRow.addView(timeEnd)
        val prlp = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        prlp.topMargin = dp(8)
        addView(pRow, prlp)

        val row = LinearLayout(context)
        row.orientation = HORIZONTAL
        row.gravity = Gravity.CENTER

        val prev = button("⏮")
        prev.setOnClickListener {
            val c = controller()
            if (c != null) c.transportControls.skipToPrevious() else sendKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }

        val circle = GradientDrawable()
        circle.shape = GradientDrawable.OVAL
        circle.setColor(Color.WHITE)
        playBtn.background = circle
        playBtn.text = "▶"
        playBtn.textSize = 22f
        playBtn.setTextColor(Color.BLACK)
        playBtn.gravity = Gravity.CENTER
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

        row.addView(prev, LayoutParams(dp(56), dp(56)))
        val plp = LayoutParams(dp(56), dp(56))
        plp.setMargins(dp(20), 0, dp(20), 0)
        row.addView(playBtn, plp)
        row.addView(next, LayoutParams(dp(56), dp(56)))
        val rlp = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        rlp.topMargin = dp(4)
        addView(row, rlp)

        val volRow = LinearLayout(context)
        volRow.orientation = HORIZONTAL
        volRow.gravity = Gravity.CENTER_VERTICAL

        val lo = TextView(context)
        lo.text = "🔈"
        lo.textSize = 14f
        val hi = TextView(context)
        hi.text = "🔊"
        hi.textSize = 14f

        seek.max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        seek.progress = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        tint(seek)
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) {
                if (fromUser) am.setStreamVolume(AudioManager.STREAM_MUSIC, p, 0)
            }
            override fun onStartTrackingTouch(s: SeekBar) {}
            override fun onStopTrackingTouch(s: SeekBar) {}
        })
        volRow.addView(lo)
        volRow.addView(seek, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        volRow.addView(hi)
        val vlp = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        vlp.topMargin = dp(4)
        addView(volRow, vlp)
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
            artistView.text = ""
            return
        }
        if (!MediaListener.connected) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastRebind > 5000) {
                lastRebind = now
                try {
                    NotificationListenerService.requestRebind(comp)
                } catch (e: Exception) {
                }
            }
        }
        val c = controller()
        if (c == null) {
            title.text = "لا توجد موسيقى"
            artistView.text = ""
            playBtn.text = "▶"
            art.setImageDrawable(null)
            progress.progress = 0
            timeNow.text = "0:00"
            timeEnd.text = "0:00"
            return
        }
        val md = c.metadata
        val name = md?.getString(MediaMetadata.METADATA_KEY_TITLE)
        val artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST)
        title.text = name ?: "موسيقى"
        artistView.text = artist ?: ""
        val bmp = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        art.setImageBitmap(bmp)

        val st = c.playbackState
        val playing = st?.state == PlaybackState.STATE_PLAYING
        playBtn.text = if (playing) "⏸" else "▶"

        val dur = md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        if (st != null && dur > 0 && !dragging) {
            var pos = st.position
            if (playing) {
                val d = SystemClock.elapsedRealtime() - st.lastPositionUpdateTime
                pos += (d * st.playbackSpeed).toLong()
            }
            pos = pos.coerceIn(0L, dur)
            progress.max = dur.toInt()
            progress.progress = pos.toInt()
            timeNow.text = fmt(pos)
            timeEnd.text = fmt(dur)
        }
    }
}
