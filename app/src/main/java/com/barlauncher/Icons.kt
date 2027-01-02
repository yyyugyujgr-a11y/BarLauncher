package com.barlauncher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

object Ico {
    private fun poly(vararg p: Float): Path {
        val path = Path()
        path.moveTo(p[0], p[1])
        var i = 2
        while (i < p.size) {
            path.lineTo(p[i], p[i + 1])
            i += 2
        }
        path.close()
        return path
    }

    private fun brackets(): Path {
        val p = Path()
        p.moveTo(3f, 8f); p.lineTo(3f, 3f); p.lineTo(8f, 3f)
        p.moveTo(16f, 3f); p.lineTo(21f, 3f); p.lineTo(21f, 8f)
        p.moveTo(21f, 16f); p.lineTo(21f, 21f); p.lineTo(16f, 21f)
        p.moveTo(8f, 21f); p.lineTo(3f, 21f); p.lineTo(3f, 16f)
        return p
    }

    private fun bell(): Path {
        val p = Path()
        p.moveTo(5f, 18f)
        p.lineTo(19f, 18f)
        p.lineTo(17.5f, 16f)
        p.lineTo(17.5f, 11f)
        p.cubicTo(17.5f, 7.5f, 15.5f, 5.5f, 12f, 5.5f)
        p.cubicTo(8.5f, 5.5f, 6.5f, 7.5f, 6.5f, 11f)
        p.lineTo(6.5f, 16f)
        p.close()
        return p
    }

    fun draw(c: Canvas, name: String, s: Float, color: Int) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).also {
            it.color = color
            it.style = Paint.Style.FILL
        }
        val st = Paint(Paint.ANTI_ALIAS_FLAG).also {
            it.color = color
            it.style = Paint.Style.STROKE
            it.strokeWidth = 1.9f
            it.strokeCap = Paint.Cap.ROUND
            it.strokeJoin = Paint.Join.ROUND
        }
        c.save()
        c.scale(s / 24f, s / 24f)
        when (name) {
            "airplane" -> c.drawPath(
                poly(12f, 2f, 14f, 3.5f, 14f, 9f, 22f, 14f, 22f, 16f, 14f, 13.5f, 14f, 19f,
                    16.5f, 20.5f, 16.5f, 22f, 12f, 21f, 7.5f, 22f, 7.5f, 20.5f, 10f, 19f,
                    10f, 13.5f, 2f, 16f, 2f, 14f, 10f, 9f, 10f, 3.5f), fill
            )
            "hotspot" -> {
                c.drawCircle(12f, 13f, 2.2f, fill)
                for (r in floatArrayOf(5.5f, 9f)) {
                    val rect = RectF(12f - r, 13f - r, 12f + r, 13f + r)
                    c.drawArc(rect, -50f, 100f, false, st)
                    c.drawArc(rect, 130f, 100f, false, st)
                }
            }
            "wifi" -> {
                c.drawCircle(12f, 19f, 1.7f, fill)
                for (r in floatArrayOf(5f, 9f, 13f)) {
                    c.drawArc(RectF(12f - r, 19f - r, 12f + r, 19f + r), 225f, 90f, false, st)
                }
            }
            "bluetooth" -> {
                val p = Path()
                p.moveTo(7f, 8f); p.lineTo(17f, 16f); p.lineTo(12f, 21f)
                p.lineTo(12f, 3f); p.lineTo(17f, 8f); p.lineTo(7f, 16f)
                c.drawPath(p, st)
            }
            "rotate" -> {
                c.drawArc(RectF(5f, 5f, 19f, 19f), 40f, 270f, false, st)
                c.drawPath(poly(18.8f, 8.6f, 15.1f, 8.3f, 17.9f, 4.95f), fill)
            }
            "bell" -> {
                c.drawPath(bell(), fill)
                c.drawCircle(12f, 20.4f, 1.7f, fill)
                c.drawCircle(12f, 4.3f, 1.2f, fill)
            }
            "bell_off" -> {
                c.drawPath(bell(), st)
                c.drawCircle(12f, 20.4f, 1.5f, fill)
                c.drawLine(4f, 4f, 20f, 20f, st)
            }
            "vibrate" -> {
                c.drawRoundRect(RectF(8f, 4f, 16f, 20f), 2f, 2f, st)
                c.drawLine(4.5f, 9f, 4.5f, 15f, st)
                c.drawLine(19.5f, 9f, 19.5f, 15f, st)
                c.drawLine(2f, 10.5f, 2f, 13.5f, st)
                c.drawLine(22f, 10.5f, 22f, 13.5f, st)
            }
            "moon" -> {
                val a = Path()
                a.addCircle(12f, 12f, 8.5f, Path.Direction.CW)
                val b = Path()
                b.addCircle(17f, 8f, 7f, Path.Direction.CW)
                a.op(b, Path.Op.DIFFERENCE)
                c.drawPath(a, fill)
            }
            "torch" -> c.drawPath(
                poly(8f, 2f, 16f, 2f, 16f, 6f, 14f, 9f, 14f, 20f, 13f, 22f, 11f, 22f, 10f, 20f, 10f, 9f, 8f, 6f),
                fill
            )
            "timer" -> {
                c.drawCircle(12f, 13.5f, 8f, st)
                c.drawLine(12f, 13.5f, 12f, 9f, st)
                c.drawLine(10f, 2.5f, 14f, 2.5f, st)
                c.drawLine(12f, 2.5f, 12f, 5.5f, st)
            }
            "calc" -> {
                c.drawRoundRect(RectF(5f, 2.5f, 19f, 21.5f), 2.5f, 2.5f, st)
                c.drawRoundRect(RectF(8f, 5.5f, 16f, 9f), 1f, 1f, fill)
                for (y in floatArrayOf(13f, 16f, 19f)) {
                    for (x in floatArrayOf(8.8f, 12f, 15.2f)) c.drawCircle(x, y, 1f, fill)
                }
            }
            "camera" -> {
                c.drawRoundRect(RectF(3f, 7f, 21f, 20f), 3f, 3f, st)
                c.drawCircle(12f, 13.5f, 3.6f, st)
                val p = Path()
                p.moveTo(8f, 7f); p.lineTo(9.6f, 4.5f); p.lineTo(14.4f, 4.5f); p.lineTo(16f, 7f)
                c.drawPath(p, st)
            }
            "shot" -> {
                c.drawPath(brackets(), st)
                c.drawRoundRect(RectF(8f, 8f, 16f, 16f), 1.5f, 1.5f, st)
            }
            "qr" -> {
                c.drawPath(brackets(), st)
                c.drawLine(7f, 12f, 17f, 12f, st)
            }
            "lock" -> {
                c.drawRoundRect(RectF(5.5f, 11f, 18.5f, 21.5f), 2.5f, 2.5f, fill)
                c.drawArc(RectF(8f, 4f, 16f, 13f), 180f, 180f, false, st)
                c.drawLine(8f, 8.5f, 8f, 11f, st)
                c.drawLine(16f, 8.5f, 16f, 11f, st)
            }
            "alarm" -> {
                c.drawCircle(12f, 13f, 7.5f, st)
                c.drawLine(12f, 13f, 12f, 9f, st)
                c.drawLine(12f, 13f, 15f, 14.5f, st)
                c.drawLine(4f, 6.5f, 7f, 3.5f, st)
                c.drawLine(20f, 6.5f, 17f, 3.5f, st)
            }
            "pin" -> {
                val a = Path()
                a.addCircle(12f, 9.5f, 6.5f, Path.Direction.CW)
                a.op(poly(6.2f, 12f, 17.8f, 12f, 12f, 22f), Path.Op.UNION)
                val h = Path()
                h.addCircle(12f, 9.5f, 2.6f, Path.Direction.CW)
                a.op(h, Path.Op.DIFFERENCE)
                c.drawPath(a, fill)
            }
            "globe" -> {
                c.drawCircle(12f, 12f, 9f, st)
                c.drawOval(RectF(8f, 3f, 16f, 21f), st)
                c.drawLine(3f, 12f, 21f, 12f, st)
            }
            "battery" -> {
                c.drawRoundRect(RectF(7f, 4.5f, 17f, 22f), 2f, 2f, st)
                c.drawRoundRect(RectF(10f, 2f, 14f, 4.5f), 1f, 1f, fill)
                c.drawRect(RectF(9.2f, 12f, 14.8f, 19.8f), fill)
            }
            "contrast" -> {
                c.drawCircle(12f, 12f, 8.5f, st)
                c.drawArc(RectF(3.5f, 3.5f, 20.5f, 20.5f), 270f, 180f, true, fill)
            }
            "font" -> {
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).also {
                    it.color = color
                    it.textSize = 13f
                    it.isFakeBoldText = true
                    it.textAlign = Paint.Align.CENTER
                }
                c.drawText("Aa", 12f, 16.5f, tp)
            }
            "phone" -> {
                c.drawRoundRect(RectF(7f, 3f, 17f, 21f), 2.5f, 2.5f, st)
                c.drawLine(10.5f, 18f, 13.5f, 18f, st)
            }
            "chat" -> {
                c.drawRoundRect(RectF(3f, 4.5f, 21f, 16.5f), 3.5f, 3.5f, st)
                val p = Path()
                p.moveTo(8f, 16.5f); p.lineTo(7f, 21f); p.lineTo(12.5f, 16.5f)
                c.drawPath(p, st)
                c.drawCircle(8f, 10.5f, 1f, fill)
                c.drawCircle(12f, 10.5f, 1f, fill)
                c.drawCircle(16f, 10.5f, 1f, fill)
            }
            "gear" -> {
                c.drawCircle(12f, 12f, 5.5f, st)
                c.drawCircle(12f, 12f, 2f, fill)
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).also {
                    it.color = color
                    it.style = Paint.Style.STROKE
                    it.strokeWidth = 3.2f
                }
                for (i in 0..7) {
                    val a = i * Math.PI / 4
                    c.drawLine(
                        12f + (Math.cos(a) * 7.8).toFloat(), 12f + (Math.sin(a) * 7.8).toFloat(),
                        12f + (Math.cos(a) * 10.2).toFloat(), 12f + (Math.sin(a) * 10.2).toFloat(), tp
                    )
                }
            }
            "prev" -> {
                c.drawPath(poly(18f, 5f, 18f, 19f, 8f, 12f), fill)
                c.drawRect(RectF(5.5f, 5f, 7.5f, 19f), fill)
            }
            "next" -> {
                c.drawPath(poly(6f, 5f, 6f, 19f, 16f, 12f), fill)
                c.drawRect(RectF(16.5f, 5f, 18.5f, 19f), fill)
            }
            "play" -> c.drawPath(poly(7f, 4.5f, 7f, 19.5f, 19f, 12f), fill)
            "pause" -> {
                c.drawRoundRect(RectF(6.5f, 5f, 10.5f, 19f), 1f, 1f, fill)
                c.drawRoundRect(RectF(13.5f, 5f, 17.5f, 19f), 1f, 1f, fill)
            }
            "sun" -> {
                c.drawCircle(12f, 12f, 4.2f, fill)
                for (i in 0..7) {
                    val a = i * Math.PI / 4
                    c.drawLine(
                        12f + (Math.cos(a) * 6.8).toFloat(), 12f + (Math.sin(a) * 6.8).toFloat(),
                        12f + (Math.cos(a) * 9.5).toFloat(), 12f + (Math.sin(a) * 9.5).toFloat(), st
                    )
                }
            }
            "speaker" -> {
                c.drawPath(poly(4f, 9.5f, 8f, 9.5f, 13f, 5f, 13f, 19f, 8f, 14.5f, 4f, 14.5f), fill)
                c.drawArc(RectF(8.5f, 7.5f, 17.5f, 16.5f), -40f, 80f, false, st)
                c.drawArc(RectF(5f, 4f, 21f, 20f), -45f, 90f, false, st)
            }
            else -> c.drawCircle(12f, 12f, 6f, st)
        }
        c.restore()
    }
}

class IconView(context: Context, private var name: String, private val color: Int = Color.WHITE) : View(context) {
    fun setName(n: String) {
        if (n != name) {
            name = n
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val s = Math.min(width, height).toFloat()
        canvas.save()
        canvas.translate((width - s) / 2f, (height - s) / 2f)
        Ico.draw(canvas, name, s, color)
        canvas.restore()
    }
}
