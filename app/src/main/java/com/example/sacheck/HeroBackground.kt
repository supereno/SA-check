package com.example.sacheck

import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.view.Choreographer
import kotlin.math.cos
import kotlin.math.sin


class HeroBackground(private val density: Float) : Drawable(), Choreographer.FrameCallback {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clip = Path()
    private var gradient: Shader? = null
    private var phase = 0f
    private var lastFrame = 0L

    var frame = 33L
    private val choreographer = Choreographer.getInstance()

    var accent = 0xFF72F2CB.toInt()
        set(value) {
            if (field != value) {
                field = value
                invalidateSelf()
            }
        }

    var period = 0L
        set(value) {
            if (field == value) return
            field = value
            invalidateSelf()
            choreographer.removeFrameCallback(this)
            lastFrame = SystemClock.uptimeMillis()
            if (value > 0) choreographer.postFrameCallback(this)
        }

    override fun doFrame(frameTimeNanos: Long) {
        if (period == 0L) return
        choreographer.postFrameCallback(this)
        val now = frameTimeNanos / 1_000_000
        val elapsed = now - lastFrame
        if (elapsed < frame - 4) return
        phase = (phase + elapsed.toFloat() / period) % 1f
        lastFrame = now
        invalidateSelf()
    }

    override fun onBoundsChange(b: Rect) {
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        gradient = LinearGradient(0f, 0f, w, h, 0xFF0F222C.toInt(), 0xFF17464A.toInt(), Shader.TileMode.CLAMP)
        clip.rewind()
        clip.addRoundRect(0f, 0f, w, h, 24 * density, 24 * density, Path.Direction.CW)
    }

    override fun draw(c: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        val x = w * 0.855f
        val y = h * 0.46f
        val step = w * 0.043f

        paint.style = Paint.Style.FILL
        paint.color = 0xFF000000.toInt()
        paint.shader = gradient
        c.drawRoundRect(0f, 0f, w, h, 24 * density, 24 * density, paint)
        paint.shader = null

        if (period == 0L) return
        c.save()
        c.clipPath(clip)
        circle(c, x, y, step, 55)
        circle(c, x, y, step * 0.38f, 255)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = density
        val shift = phase * 4 % 1f
        for (i in 1..9) {
            val p = i + shift
            circle(c, x, y, step * p, (80 * (10 - p) / 9 * minOf(1f, p - 1)).toInt())
        }

        paint.style = Paint.Style.FILL
        for (n in 0..1) {
            val r = step * (3 + n * 2)
            val turn = if (n == 0) phase else -phase
            val angle = Math.toRadians((turn * 360 + n * 130).toDouble())
            circle(c, x + r * cos(angle).toFloat(), y + r * sin(angle).toFloat(), step * 0.16f, 255)
        }
        c.restore()
    }

    private fun circle(c: Canvas, x: Float, y: Float, radius: Float, alpha: Int) {
        paint.color = accent
        paint.alpha = alpha
        c.drawCircle(x, y, radius, paint)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(filter: ColorFilter?) {}
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
