package com.barlauncher

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlin.math.sqrt

class MusicPulse(
    context: Context,
    private val onLevel: (Float) -> Unit,
    private val onError: (String) -> Unit
) {

    private val appContext = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())

    private var visualizer: Visualizer? = null
    private var waveform = ByteArray(0)
    private var running = false
    private var smoothedLevel = 0f

    private val reader = object : Runnable {
        override fun run() {
            if (!running) return

            val current = visualizer ?: return

            try {
                val status = current.getWaveForm(waveform)

                if (status != Visualizer.SUCCESS) {
                    fail("تعذّرت قراءة بيانات الصوت: $status")
                    return
                }

                var sum = 0.0

                for (sample in waveform) {
                    val centered = (sample.toInt() and 0xFF) - 128
                    val normalized = centered / 128.0
                    sum += normalized * normalized
                }

                val rms = sqrt(
                    sum / waveform.size.coerceAtLeast(1)
                ).toFloat()

                val target = ((rms - 0.015f) * 3.5f)
                    .coerceIn(0f, 1f)

                val speed = if (target > smoothedLevel) {
                    0.55f
                } else {
                    0.18f
                }

                smoothedLevel +=
                    (target - smoothedLevel) * speed

                onLevel(smoothedLevel)

                if (running) {
                    handler.postDelayed(this, 40L)
                }
            } catch (e: Exception) {
                fail(
                    "توقف تحليل الصوت: " +
                        (e.message ?: "خطأ غير معروف")
                )
            }
        }
    }

    fun start() {
        if (running) return

        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            appContext.checkSelfPermission(
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            onError("إذن الصوت غير ممنوح")
            return
        }

        try {
            val current = Visualizer(0)
            visualizer = current

            current.enabled = false

            val sizes = Visualizer.getCaptureSizeRange()
            val captureSize = 256.coerceIn(sizes[0], sizes[1])

            current.captureSize = captureSize
            waveform = ByteArray(current.captureSize)

            current.scalingMode = Visualizer.SCALING_MODE_AS_PLAYED
            current.enabled = true

            smoothedLevel = 0f
            running = true
            handler.post(reader)
        } catch (e: Exception) {
            fail(
                "لم نتمكن من تشغيل محلّل الصوت: " +
                    (e.message ?: "غير متاح على الجهاز")
            )
        }
    }

    fun stop() {
        running = false
        handler.removeCallbacks(reader)

        val current = visualizer
        visualizer = null

        try {
            current?.release()
        } catch (ignored: Exception) {
        }

        smoothedLevel = 0f
        onLevel(0f)
    }

    private fun fail(message: String) {
        stop()
        onError(message)
    }
}
