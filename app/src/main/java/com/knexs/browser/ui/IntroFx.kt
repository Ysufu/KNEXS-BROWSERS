package com.knexs.browser.ui

import android.graphics.Canvas
import android.graphics.Paint
import kotlin.math.cos
import kotlin.math.sin

/** Efek pembuka intro, beda tiap tema. p = 0..1 */
fun introFx(c: Canvas, paint: Paint, theme: Int, color: Int, p: Float, cx: Float, cy: Float, reach: Float) {
    if (p >= 1f) return
    paint.color = color
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 5f
    val fade = ((1f - p) * 255).toInt()
    paint.alpha = fade
    fun polar(a: Float, r: Float, dot: Float) = c.drawCircle(cx + cos(a) * r, cy + sin(a) * r, dot, paint)
    when (theme) {
        1 -> for (i in 0..23) { // hujan kode
            val x = cx * 2f * i / 23f
            val y = cy * 2.5f * p * (1f + (i * 7 % 5) / 4f)
            for (k in 0..6) {
                paint.alpha = fade * (7 - k) / 7
                c.drawLine(x, y - k * 34f, x, y - k * 34f - 18f, paint)
            }
        }
        2 -> for (i in 0..15) { // jalur sirkuit menuju tengah
            val side = if (i % 2 == 0) -1f else 1f
            val y = cy + (i / 2 - 3.5f) * reach / 8f
            val x = cx + side * reach * (1f - p)
            c.drawLine(cx + side * reach, y, x, y, paint)
            c.drawCircle(x, y, 8f, paint)
        }
        3 -> for (i in 0..4) { // tebasan
            val q = ((p - i * 0.12f) * 3f).coerceIn(0f, 1f)
            val y = cy + (i - 2) * reach / 6f
            val d = if (i % 2 == 0) 1f else -1f
            if (q > 0f) c.drawLine(cx - d * reach / 2f, y - reach / 4f, cx - d * reach / 2f + d * reach * q, y - reach / 4f + reach / 2f * q, paint)
        }
        4 -> { // radar
            for (k in 1..4) c.drawCircle(cx, cy, reach * k / 6f, paint)
            for (k in 0..14) {
                paint.alpha = fade * (15 - k) / 15
                val a = p * 9f - k * 0.04f
                c.drawLine(cx, cy, cx + cos(a) * reach, cy + sin(a) * reach, paint)
            }
        }
        else -> for (s in 0..1) for (i in 0..30) { // dua ular melilit
            paint.alpha = fade * (31 - i) / 31
            polar(s * 3.14f + p * 7f - i * 0.09f, reach * (1f - p) + i * 7f, 14f - i * 0.4f)
        }
    }
}
