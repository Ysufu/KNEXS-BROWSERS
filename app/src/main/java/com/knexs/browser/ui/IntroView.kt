package com.knexs.browser.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Intro: partikel tersedot, garis neon, logo tersusun, mata menyala + gelombang, nama terketik. Ketuk untuk lewati. */
class IntroView(context: Context, private val accent: Int, private val done: (View) -> Unit) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val measure = PathMeasure()
    private val piece = Path()
    private val arc = RectF()
    private val dots = List(70) { Triple(Random.nextFloat() * 6.283f, 0.35f + Random.nextFloat(), Random.nextFloat()) }
    private var t = 0f
    private var finished = false
    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 3200
        interpolator = LinearInterpolator()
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

    private fun phase(from: Float, length: Float): Float = ((t - from) / length).coerceIn(0f, 1f)

    private fun easeOut(x: Float): Float = 1f - (1f - x) * (1f - x) * (1f - x)

    private fun shade(s: Float): Int = Color.rgb(
        (Color.red(accent) * s).toInt(),
        (Color.green(accent) * s).toInt(),
        (Color.blue(accent) * s).toInt()
    )

    private fun ink(color: Int, alpha: Float, stroke: Float = 0f) {
        paint.color = color
        paint.alpha = (alpha.coerceIn(0f, 1f) * 255).toInt()
        paint.style = if (stroke > 0f) Paint.Style.STROKE else Paint.Style.FILL
        paint.strokeWidth = stroke
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(0xFF101419.toInt())
        val side = min(width, height) * 0.7f
        val cx = width / 2f
        val cy = height * 0.4f
        val reach = hypot(width.toFloat(), height.toFloat()) / 2f
        paint.strokeCap = Paint.Cap.ROUND

        // partikel berputar lalu tersedot ke logo
        val pull = phase(0f, 0.4f)
        dots.forEach { (angle, dist, seed) ->
            val p = ((pull - seed * 0.35f) / 0.65f).coerceIn(0f, 1f)
            if (p < 1f) {
                val a = angle + p * 1.8f
                val r = dist * reach * (1f - p * p)
                val tail = r + 10f + 90f * p
                ink(accent, 0.15f + 0.7f * p, 2f + seed * 3f)
                canvas.drawLine(cx + cos(a) * r, cy + sin(a) * r, cx + cos(a) * tail, cy + sin(a) * tail, paint)
            }
        }

        // cincin HUD yang berputar
        val ring = phase(0.15f, 0.25f)
        for (i in 0..1) {
            val r = side * (0.62f + i * 0.07f)
            arc.set(cx - r, cy - r, cx + r, cy + r)
            ink(accent, ring * (0.5f - i * 0.25f), 3f)
            val spin = t * (if (i == 0) 360f else -240f)
            for (k in 0..2) canvas.drawArc(arc, spin + k * 120f, 70f * ring, false, paint)
        }

        // gelombang kejut saat mata menyala
        val wave = phase(0.62f, 0.25f)
        if (wave > 0f && wave < 1f) {
            ink(accent, 1f - wave, 2f + 10f * (1f - wave))
            canvas.drawCircle(cx, cy, side * 0.2f + reach * easeOut(wave), paint)
        }

        val trace = easeOut(phase(0.18f, 0.32f))
        val fill = phase(0.44f, 0.18f)
        val glow = sin(phase(0.6f, 0.28f) * PI).toFloat()

        canvas.save()
        canvas.translate(cx, cy)
        val zoom = side / 340f * (1f + 0.07f * glow)
        canvas.scale(zoom, zoom)
        canvas.translate(-270f, -293f)

        // garis neon menelusuri semua kontur
        if (fill < 1f && trace > 0f) {
            ink(accent, 1f - fill, 3f)
            paint.setShadowLayer(16f, 0f, 0f, accent)
            Viper.parts.forEach {
                measure.setPath(it.path, false)
                do {
                    piece.reset()
                    measure.getSegment(0f, measure.length * trace, piece, true)
                    canvas.drawPath(piece, paint)
                } while (measure.nextContour())
            }
            paint.clearShadowLayer()
        }

        // tiap bagian meluncur masuk dari arah berbeda
        Viper.parts.forEachIndexed { i, part ->
            val p = easeOut(phase(0.42f + i * 0.06f, 0.18f))
            if (p > 0f) {
                canvas.save()
                canvas.translate((if (i == 2) 70f else -70f) * (1f - p), (i - 1) * 40f * (1f - p))
                ink(shade(part.shade), p)
                canvas.drawPath(part.path, paint)
                canvas.restore()
            }
        }

        if (glow > 0.01f) {
            ink(Color.WHITE, glow)
            paint.setShadowLayer(40f * glow, 0f, 0f, accent)
            canvas.drawPath(Viper.eye, paint)
            paint.clearShadowLayer()
        }
        canvas.restore()

        // nama terketik
        val name = "KNEXS BROWSER"
        val typed = (phase(0.6f, 0.22f) * name.length).toInt()
        paint.textAlign = Paint.Align.LEFT
        paint.letterSpacing = 0.25f
        paint.textSize = side / 11f
        ink(Color.WHITE, 1f)
        val left = cx - paint.measureText(name) / 2f
        val baseline = cy + side * 0.82f
        canvas.drawText(name, 0, typed, left, baseline, paint)
        if (typed in 1 until name.length) {
            val x = left + paint.measureText(name, 0, typed)
            ink(accent, 1f)
            canvas.drawRect(x, baseline - side / 13f, x + side / 40f, baseline, paint)
        }

        paint.textAlign = Paint.Align.CENTER
        paint.letterSpacing = 0.1f
        paint.textSize = side / 24f
        ink(accent, phase(0.76f, 0.12f))
        canvas.drawText("BROWSE BEYOND BOUNDARIES.", cx, baseline + side * 0.11f, paint)

        // bar loading
        val barW = side * 0.6f
        val y = baseline + side * 0.22f
        ink(accent, 0.18f, 6f)
        canvas.drawLine(cx - barW / 2, y, cx + barW / 2, y, paint)
        ink(accent, 1f, 6f)
        canvas.drawLine(cx - barW / 2, y, cx - barW / 2 + barW * phase(0.05f, 0.9f), y, paint)
    }
}
