package com.ca.pad

import android.content.Context
import android.graphics.*
import android.view.KeyEvent.*
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot

class PadView(c: Context, val pick: (Int) -> Unit) : View(c) {
    private class B(val code: Int, val x: Float, val y: Float, val t: String)
    private val buttons = listOf(
        B(KEYCODE_BUTTON_L2, 18f, 6f, "L2"), B(KEYCODE_BUTTON_R2, 82f, 6f, "R2"),
        B(KEYCODE_BUTTON_L1, 18f, 15f, "L1"), B(KEYCODE_BUTTON_R1, 82f, 15f, "R1"),
        B(KEYCODE_BUTTON_SELECT, 41f, 22f, "SEL"), B(KEYCODE_BUTTON_START, 59f, 22f, "START"),
        B(KEYCODE_BUTTON_MODE, 50f, 13f, "HOME"),
        B(KEYCODE_DPAD_UP, 17f, 25f, "↑"), B(KEYCODE_DPAD_DOWN, 17f, 39f, "↓"),
        B(KEYCODE_DPAD_LEFT, 10f, 32f, "←"), B(KEYCODE_DPAD_RIGHT, 24f, 32f, "→"),
        B(KEYCODE_BUTTON_Y, 82f, 25f, "Y"), B(KEYCODE_BUTTON_A, 82f, 39f, "A"),
        B(KEYCODE_BUTTON_X, 75f, 32f, "X"), B(KEYCODE_BUTTON_B, 89f, 32f, "B"),
        B(KEYCODE_BUTTON_THUMBL, 33f, 59f, "L3"), B(KEYCODE_BUTTON_THUMBR, 67f, 59f, "R3"))
    var pressed: Collection<Int> = emptyList()
    val raw = FloatArray(4)
    val out = FloatArray(4)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val cyan = Color.rgb(0, 220, 240)

    override fun onMeasure(w: Int, h: Int) {
        val width = MeasureSpec.getSize(w)
        setMeasuredDimension(width, (width * .65f).toInt())
    }
    private fun dot(c: Canvas, x: Float, y: Float, r: Float, color: Int) {
        paint.color = color; c.drawCircle(x, y, r, paint)
    }
    override fun onDraw(c: Canvas) {
        c.scale(width / 100f, width / 100f)
        paint.textSize = 2.6f
        for (b in buttons) {
            val on = b.code in pressed
            dot(c, b.x, b.y, 4f, if (on) cyan else Color.rgb(32, 42, 54))
            paint.color = if (on) Color.BLACK else Color.WHITE
            c.drawText(b.t, b.x, b.y + 1f, paint)
        }
        for (i in 0..1) {
            val x = if (i == 0) 33f else 67f
            dot(c, x, 46f, 9f, Color.rgb(32, 42, 54))
            dot(c, x + raw[i * 2] * 8, 46f + raw[i * 2 + 1] * 8, 2.5f, Color.GRAY)
            dot(c, x + out[i * 2] * 8, 46f + out[i * 2 + 1] * 8, 1.8f, cyan)
        }
    }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action == MotionEvent.ACTION_UP) {
            val s = width / 100f
            buttons.firstOrNull { hypot(e.x / s - it.x, e.y / s - it.y) < 4.5f }?.let { pick(it.code) }
        }
        return true
    }
}
