package com.example.sacheck

import android.content.Context
import android.graphics.*
import android.view.View

class StackBar(context: Context, private val colors: IntArray) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var values = LongArray(3)

    fun set(v: LongArray) {
        values = v
        invalidate()
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        c.clipPath(Path().apply { addRoundRect(0f, 0f, w, h, h / 2, h / 2, Path.Direction.CW) })
        c.drawColor(0xFFE6EDEF.toInt())
        val sum = values[0] + values[1] + values[2]
        if (sum == 0L) return
        var x = 0f
        for (i in 0..2) {
            val part = w * values[i] / sum
            paint.color = colors[i]
            c.drawRect(x, 0f, x + part, h, paint)
            x += part
        }
    }
}
