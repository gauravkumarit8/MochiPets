package com.mochipets.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import kotlin.math.min

/** A small pet face for the status bar badge. The expression follows the battery state. */
class FaceView(context: Context) : View(context) {

    var character: CharacterType = CharacterType.MOCHI
    var expression: PetState = PetState.IDLE
    var animTime: Float = 0f

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val rect = RectF()
    private val path = Path()

    private val outline = Color.parseColor("#B79AA8")
    private val ink = Color.parseColor("#3A2A33")
    private val pink = Color.parseColor("#FF8FB1")
    private val innerEar = Color.parseColor("#FFC2D1")
    private val cheek = Color.parseColor("#FFC9D8")

    private enum class Eyes { OPEN, CLOSED, HAPPY }

    private fun eyes(): Eyes = when {
        expression == PetState.SLEEP -> Eyes.CLOSED
        expression == PetState.REACT -> Eyes.HAPPY
        (animTime % 4.8f) < 0.12f -> Eyes.CLOSED
        else -> Eyes.OPEN
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val r = min(w, h) * 0.38f
        val cx = w / 2f
        val sw = (r * 0.09f).coerceAtLeast(1f)
        when (character) {
            CharacterType.MOCHI -> cat(canvas, cx, h / 2f + r * 0.15f, r, sw)
            CharacterType.BHOLU -> dog(canvas, cx, h / 2f, r, sw)
            CharacterType.JELLY -> jelly(canvas, cx, h / 2f + r * 0.1f, r, sw)
            CharacterType.GHOST -> ghost(canvas, cx, h / 2f, r, sw)
        }
    }

    // ---------- helpers ----------

    private fun oval(c: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int, stroke: Int = 0, sw: Float = 0f) {
        rect.set(l, t, r, b)
        fill.color = color
        c.drawOval(rect, fill)
        if (sw > 0f) {
            line.color = stroke
            line.strokeWidth = sw
            c.drawOval(rect, line)
        }
    }

    private fun triangle(
        c: Canvas, color: Int, stroke: Int, sw: Float,
        x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float
    ) {
        path.reset()
        path.moveTo(x1, y1)
        path.lineTo(x2, y2)
        path.lineTo(x3, y3)
        path.close()
        fill.color = color
        c.drawPath(path, fill)
        if (sw > 0f) {
            line.color = stroke
            line.strokeWidth = sw
            c.drawPath(path, line)
        }
    }

    private fun arc(c: Canvas, x: Float, y: Float, rr: Float, up: Boolean, color: Int, sw: Float) {
        path.reset()
        path.moveTo(x - rr, y)
        path.quadTo(x, if (up) y - rr * 1.6f else y + rr * 1.6f, x + rr, y)
        line.color = color
        line.strokeWidth = sw
        c.drawPath(path, line)
    }

    private fun eyePair(c: Canvas, lx: Float, rx: Float, y: Float, rr: Float, color: Int, sw: Float) {
        for (x in floatArrayOf(lx, rx)) singleEye(c, x, y, rr, color, sw)
    }

    private fun singleEye(c: Canvas, x: Float, y: Float, rr: Float, color: Int, sw: Float) {
        when (eyes()) {
            Eyes.OPEN -> {
                oval(c, x - rr * 0.8f, y - rr, x + rr * 0.8f, y + rr, color)
                oval(c, x + rr * 0.05f, y - rr * 0.65f, x + rr * 0.45f, y - rr * 0.2f, Color.WHITE)
            }
            Eyes.CLOSED -> arc(c, x, y, rr * 0.8f, false, color, sw)
            Eyes.HAPPY -> arc(c, x, y, rr * 0.8f, true, color, sw)
        }
    }

    // ---------- characters ----------

    private fun cat(c: Canvas, cx: Float, cy: Float, r: Float, sw: Float) {
        triangle(c, Color.WHITE, outline, sw, cx - r * 0.95f, cy - r * 0.10f, cx - r * 0.70f, cy - r * 1.35f, cx - r * 0.05f, cy - r * 0.80f)
        triangle(c, Color.WHITE, outline, sw, cx + r * 0.95f, cy - r * 0.10f, cx + r * 0.70f, cy - r * 1.35f, cx + r * 0.05f, cy - r * 0.80f)
        triangle(c, innerEar, 0, 0f, cx - r * 0.78f, cy - r * 0.35f, cx - r * 0.66f, cy - r * 1.02f, cx - r * 0.32f, cy - r * 0.72f)
        triangle(c, innerEar, 0, 0f, cx + r * 0.78f, cy - r * 0.35f, cx + r * 0.66f, cy - r * 1.02f, cx + r * 0.32f, cy - r * 0.72f)
        oval(c, cx - r, cy - r * 0.9f, cx + r, cy + r * 0.9f, Color.WHITE, outline, sw)
        eyePair(c, cx - r * 0.42f, cx + r * 0.42f, cy - r * 0.02f, r * 0.12f, ink, sw * 1.2f)
        oval(c, cx - r * 0.81f, cy + r * 0.22f, cx - r * 0.55f, cy + r * 0.42f, cheek)
        oval(c, cx + r * 0.55f, cy + r * 0.22f, cx + r * 0.81f, cy + r * 0.42f, cheek)
        oval(c, cx - r * 0.06f, cy + r * 0.18f, cx + r * 0.06f, cy + r * 0.28f, pink)
        line.color = ink
        line.strokeWidth = sw * 0.6f
        rect.set(cx - r * 0.18f, cy + r * 0.22f, cx, cy + r * 0.42f)
        c.drawArc(rect, 0f, 180f, false, line)
        rect.set(cx, cy + r * 0.22f, cx + r * 0.18f, cy + r * 0.42f)
        c.drawArc(rect, 0f, 180f, false, line)
        // scarf
        rect.set(cx - r * 0.75f, cy + r * 0.66f, cx + r * 0.75f, cy + r * 1.05f)
        fill.color = pink
        c.drawRoundRect(rect, r * 0.15f, r * 0.15f, fill)
        line.color = outline
        line.strokeWidth = sw
        c.drawRoundRect(rect, r * 0.15f, r * 0.15f, line)
    }

    private fun dog(c: Canvas, cx: Float, cy: Float, r: Float, sw: Float) {
        val fur = Color.parseColor("#C98B52")
        val dark = Color.parseColor("#9A6439")
        val snout = Color.parseColor("#F3D9B1")
        val edge = Color.parseColor("#5B3A21")
        val eyeInk = Color.parseColor("#2B1B12")
        oval(c, cx + r * 0.35f, cy - r * 1.0f, cx + r * 1.0f, cy + r * 0.1f, dark, edge, sw)
        oval(c, cx - r, cy - r, cx + r, cy + r, fur, edge, sw)
        oval(c, cx - r * 0.2f, cy - r * 0.15f, cx + r * 1.0f, cy + r * 0.8f, snout, edge, sw)
        oval(c, cx + r * 0.62f, cy - r * 0.02f, cx + r * 0.86f, cy + r * 0.2f, eyeInk)
        singleEye(c, cx - r * 0.165f, cy - r * 0.265f, r * 0.19f, eyeInk, sw * 1.2f)
        oval(c, cx - r * 1.0f, cy - r * 0.95f, cx - r * 0.2f, cy + r * 0.4f, dark, edge, sw)
        oval(c, cx - r * 0.82f, cy - r * 0.72f, cx - r * 0.38f, cy - r * 0.28f, Color.WHITE)
    }

    private fun jelly(c: Canvas, cx: Float, cy: Float, r: Float, sw: Float) {
        val body = Color.parseColor("#8EE3C8")
        val edge = Color.parseColor("#3FAF93")
        val eyeInk = Color.parseColor("#1F3B33")
        rect.set(cx - r, cy - r * 0.95f, cx + r, cy + r * 0.75f)
        fill.color = body
        c.drawRoundRect(rect, r * 0.85f, r * 0.85f, fill)
        line.color = edge
        line.strokeWidth = sw
        c.drawRoundRect(rect, r * 0.85f, r * 0.85f, line)
        oval(c, cx - r * 0.6f, cy - r * 0.7f, cx - r * 0.22f, cy - r * 0.38f, Color.argb(160, 255, 255, 255))
        eyePair(c, cx - r * 0.38f, cx + r * 0.38f, cy + r * 0.07f, r * 0.18f, eyeInk, sw * 1.2f)
        oval(c, cx - r * 0.8f, cy + r * 0.28f, cx - r * 0.56f, cy + r * 0.46f, cheek)
        oval(c, cx + r * 0.56f, cy + r * 0.28f, cx + r * 0.8f, cy + r * 0.46f, cheek)
        line.color = eyeInk
        line.strokeWidth = sw * 0.6f
        rect.set(cx - r * 0.17f, cy + r * 0.18f, cx + r * 0.17f, cy + r * 0.46f)
        c.drawArc(rect, 20f, 140f, false, line)
    }

    private fun ghost(c: Canvas, cx: Float, cy: Float, r: Float, sw: Float) {
        val body = Color.parseColor("#F6F2FF")
        val edge = Color.parseColor("#B8A9D9")
        val eyeInk = Color.parseColor("#3B2F55")
        val k = 2.5f * r
        fun gx(u: Float): Float = cx + (u - 0.5f) * k
        fun gy(v: Float): Float = cy + (v - 0.575f) * k
        path.reset()
        path.moveTo(gx(0.18f), gy(0.88f))
        path.cubicTo(gx(0.10f), gy(0.50f), gx(0.28f), gy(0.18f), gx(0.50f), gy(0.18f))
        path.cubicTo(gx(0.72f), gy(0.18f), gx(0.90f), gy(0.50f), gx(0.82f), gy(0.88f))
        var x = 0.82f
        for (i in 0 until 4) {
            path.quadTo(gx(x - 0.08f), gy(0.97f), gx(x - 0.16f), gy(0.88f))
            x -= 0.16f
        }
        path.close()
        fill.color = body
        c.drawPath(path, fill)
        line.color = edge
        line.strokeWidth = sw
        c.drawPath(path, line)
        eyePair(c, gx(0.39f), gx(0.61f), gy(0.50f), r * 0.15f, eyeInk, sw * 1.2f)
        oval(c, gx(0.31f) - r * 0.09f, gy(0.60f) - r * 0.09f, gx(0.31f) + r * 0.09f, gy(0.60f) + r * 0.09f, cheek)
        oval(c, gx(0.69f) - r * 0.09f, gy(0.60f) - r * 0.09f, gx(0.69f) + r * 0.09f, gy(0.60f) + r * 0.09f, cheek)
        val mouth = if (expression == PetState.REACT) r * 0.075f else r * 0.045f
        oval(c, gx(0.5f) - mouth, gy(0.62f) - mouth, gx(0.5f) + mouth, gy(0.62f) + mouth, eyeInk)
    }
}
