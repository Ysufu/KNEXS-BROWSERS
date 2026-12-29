package com.knexs.browser.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import kotlin.random.Random

/** Intro: partikel, logo K neon, garis scan, judul. Ketuk untuk lewati. */
class IntroView(context: Context, private val accent: Int, private val done: (View) -> Unit) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dots = List(40) { Random.nextFloat() to Random.nextFloat() }
    private var t = 0f
    private var finished = false
    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1800
        addUpdateListener {
            t = it.animatedValue as Float
            invalidate()
        }
        addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                finish()
            }
        })
    }

    init {
        setOnClickListener {
            anim.cancel()
            finish()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        anim.start()
    }

    private fun finish() {
        if (finished) return
        finished = true
        post { done(this) }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(0xFF05070A.toInt())
        val cx = width / 2f
        val cy = height / 2.5f
        val s = width / 8f
        val p = (t * 1.8f).coerceAtMost(1f)
        paint.color = accent
        paint.alpha = 80
        dots.forEach { (x, y) -> canvas.drawCircle(x * width, (y - t * 0.08f) * height, 3f, paint) }
        paint.alpha = 255
        paint.strokeWidth = s / 7
        paint.setShadowLayer(24f, 0f, 0f, accent)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            canvas.drawLine(x1, y1, x1 + (x2 - x1) * p, y1 + (y2 - y1) * p, paint)
        line(cx - s, cy - s, cx - s, cy + s)
        line(cx + s, cy - s, cx - s, cy)
        line(cx - s, cy, cx + s, cy + s)
        paint.strokeWidth = 3f
        val scan = cy - s + 2 * s * ((t * 2) % 1)
        canvas.drawLine(cx - 1.6f * s, scan, cx + 1.6f * s, scan, paint)
        paint.textAlign = Paint.Align.CENTER
        paint.alpha = (((t - 0.45f) * 4).coerceIn(0f, 1f) * 255).toInt()
        paint.textSize = width / 14f
        canvas.drawText("KNEXS BROWSER", cx, cy + 2.2f * s, paint)
        paint.textSize = width / 32f
        canvas.drawText("BROWSE BEYOND BOUNDARIES.", cx, cy + 2.8f * s, paint)
        paint.clearShadowLayer()
    }
}
