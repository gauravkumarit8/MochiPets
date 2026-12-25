package com.mochipets.app

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Minimal drawing surface, so costume shapes can be drawn on an Android canvas or recorded in tests. */
interface Sketch {
    /** Closed polygon. [stroke] 0 means no outline. */
    fun poly(pts: FloatArray, fill: Int, stroke: Int, sw: Float)
    fun oval(l: Float, t: Float, r: Float, b: Float, fill: Int, stroke: Int, sw: Float)
    fun quad(x0: Float, y0: Float, cx: Float, cy: Float, x1: Float, y1: Float, color: Int, sw: Float)
    fun line(x0: Float, y0: Float, x1: Float, y1: Float, color: Int, sw: Float)
    fun text(s: String, x: Float, y: Float, size: Float, color: Int)
    fun save()
    fun restore()
    fun translate(x: Float, y: Float)
    fun scale(k: Float)
    fun rotate(deg: Float, px: Float, py: Float)
}

/**
 * Draws costumes in the same space a pet is drawn in (standing on the floor, facing right).
 * [back] is drawn before the body (cape, carried hammer), [front] after the face (mask, helmet, headband).
 */
object CostumeArt {
    private const val INK = 0xFF3A2A33.toInt()
    private const val CAPE = 0xFF7C4DFF.toInt()
    private const val CAPE_EDGE = 0xFF4A2DB8.toInt()
    private const val GOLD = 0xFFFFC107.toInt()
    private const val GOLD_EDGE = 0xFFB38600.toInt()
    private const val STEEL = 0xFFB0BEC5.toInt()
    private const val STEEL_EDGE = 0xFF546E7A.toInt()
    private const val HORN = 0xFFFFF3D6.toInt()
    private const val HORN_EDGE = 0xFF8A7A55.toInt()
    private const val WOOD = 0xFF8D5A2B.toInt()
    private const val NAVY = 0xFF263859.toInt()
    private const val NAVY_EDGE = 0xFF101A2E.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()

    /** Where things are on one pet in one state. Everything is in pixels of the pet's square. */
    class Anchor(
        val hx: Float, val hy: Float, val hr: Float,
        val capX: Float, val capY: Float, val capW: Float,
        val maskCx: Float, val maskY: Float, val maskHalfW: Float, val maskH: Float, val eyes: FloatArray,
        val bandY: Float, val bandCx: Float, val bandHalfW: Float, val bandH: Float,
        val neckX: Float, val neckY: Float, val capeLen: Float,
        val hammer: FloatArray // base x, base y, tip x, tip y
    )

    fun anchor(pet: CharacterType, state: PetState, w: Float, h: Float): Anchor {
        val type = pet.artType
        val asleep = state == PetState.SLEEP
        val sitting = state == PetState.SIT
        return when (type) {
            CharacterType.MOCHI -> {
                val hx = if (asleep) w * 0.64f else if (sitting) w * 0.52f else w * 0.66f
                val hy = if (asleep) h * 0.66f else if (sitting) h * 0.32f else h * 0.38f
                val hr = w * 0.21f
                val ey = hy + hr * 0.05f
                val nx = hx - hr * 0.45f
                val ny = hy + hr * 0.85f
                Anchor(
                    hx, hy, hr,
                    hx, hy - hr * 0.72f, hr * 1.0f,
                    hx, ey, hr * 0.8f, hr * 0.55f, floatArrayOf(hx - hr * 0.42f, ey, hx + hr * 0.42f, ey),
                    hy - hr * 0.5f, hx, hr * 0.8f, hr * 0.3f,
                    nx, ny, w * 0.5f,
                    floatArrayOf(nx, ny + hr * 0.3f, nx - hr * 1.2f, ny - hr * 2.1f)
                )
            }
            CharacterType.BHOLU -> {
                val hx = if (asleep) w * 0.70f else if (sitting) w * 0.56f else w * 0.74f
                val hy = if (asleep) h * 0.72f else if (sitting) h * 0.30f else h * 0.38f
                val hr = w * 0.19f
                val ey = hy - hr * 0.12f
                val nx = hx - hr * 0.5f
                val ny = hy + hr * 0.8f
                Anchor(
                    hx, hy, hr,
                    hx - hr * 0.05f, hy - hr * 0.8f, hr * 0.95f,
                    hx + hr * 0.1f, ey, hr * 0.62f, hr * 0.5f, floatArrayOf(hx + hr * 0.45f, ey),
                    hy - hr * 0.55f, hx - hr * 0.05f, hr * 0.72f, hr * 0.3f,
                    nx, ny, w * 0.55f,
                    floatArrayOf(nx, ny + hr * 0.3f, nx - hr * 1.2f, ny - hr * 2.1f)
                )
            }
            CharacterType.JELLY -> Anchor(
                w * 0.5f, h * 0.45f, w * 0.3f,
                w * 0.5f, h * 0.335f, w * 0.17f,
                w * 0.5f, h * 0.60f, w * 0.26f, h * 0.13f, floatArrayOf(w * 0.37f, h * 0.60f, w * 0.63f, h * 0.60f),
                h * 0.45f, w * 0.5f, w * 0.28f, h * 0.07f,
                w * 0.32f, h * 0.46f, w * 0.3f,
                floatArrayOf(w * 0.30f, h * 0.58f, w * 0.15f, h * 0.24f)
            )
            else -> Anchor(
                w * 0.5f, h * 0.45f, w * 0.3f,
                w * 0.5f, h * 0.25f, w * 0.17f,
                w * 0.5f, h * 0.50f, w * 0.24f, h * 0.12f, floatArrayOf(w * 0.39f, h * 0.50f, w * 0.61f, h * 0.50f),
                h * 0.36f, w * 0.5f, w * 0.27f, h * 0.07f,
                w * 0.34f, h * 0.40f, w * 0.3f,
                floatArrayOf(w * 0.30f, h * 0.55f, w * 0.15f, h * 0.22f)
            )
        }
    }

    fun back(s: Sketch, type: CharacterType, state: PetState, w: Float, h: Float, t: Float, costume: Costume) {
        val a = anchor(type, state, w, h)
        val sw = w * 0.022f
        when (costume) {
            Costume.CAPTAIN -> {
                val flutter = if (state == PetState.SLEEP) 0f else sin(t * 6f) * h * 0.03f
                val nx = a.neckX
                val ny = a.neckY
                s.poly(
                    floatArrayOf(
                        nx, ny - h * 0.07f,
                        nx - a.capeLen * 0.45f, ny - h * 0.15f + flutter * 0.5f,
                        nx - a.capeLen, ny - h * 0.07f + flutter,
                        nx - a.capeLen * 0.92f, ny + h * 0.14f + flutter * 1.2f,
                        nx - a.capeLen * 0.40f, ny + h * 0.10f + flutter * 0.5f,
                        nx + w * 0.02f, ny + h * 0.06f
                    ),
                    CAPE, CAPE_EDGE, sw
                )
            }
            Costume.VIKING -> {
                val hm = a.hammer
                s.line(hm[0], hm[1], hm[2], hm[3], WOOD, sw * 1.9f)
                // hammer head: a rectangle across the top of the handle
                val dx = hm[2] - hm[0]
                val dy = hm[3] - hm[1]
                val len = kotlin.math.sqrt(dx * dx + dy * dy)
                val ux = dx / len
                val uy = dy / len
                val px = -uy
                val py = ux
                val half = minOf(a.hr * 0.7f, w * 0.14f)
                val thick = minOf(a.hr * 0.38f, w * 0.075f)
                val cx = hm[2] + ux * thick * 0.2f
                val cy = hm[3] + uy * thick * 0.2f
                s.poly(
                    floatArrayOf(
                        cx + px * half - ux * thick, cy + py * half - uy * thick,
                        cx + px * half + ux * thick, cy + py * half + uy * thick,
                        cx - px * half + ux * thick, cy - py * half + uy * thick,
                        cx - px * half - ux * thick, cy - py * half - uy * thick
                    ),
                    STEEL, STEEL_EDGE, sw
                )
            }
            else -> Unit
        }
    }

    fun front(s: Sketch, type: CharacterType, state: PetState, w: Float, h: Float, t: Float, costume: Costume) {
        val a = anchor(type, state, w, h)
        val sw = w * 0.022f
        val asleep = state == PetState.SLEEP
        when (costume) {
            Costume.CAPTAIN -> {
                // mask over the eyes, with eye holes
                s.oval(a.maskCx - a.maskHalfW, a.maskY - a.maskH / 2f, a.maskCx + a.maskHalfW, a.maskY + a.maskH / 2f, GOLD, GOLD_EDGE, sw)
                var i = 0
                while (i < a.eyes.size) {
                    val ex = a.eyes[i]
                    val ey = a.eyes[i + 1]
                    if (asleep) {
                        s.quad(ex - a.maskH * 0.28f, ey, ex, ey + a.maskH * 0.2f, ex + a.maskH * 0.28f, ey, INK, sw * 0.8f)
                    } else {
                        s.oval(ex - a.maskH * 0.3f, ey - a.maskH * 0.3f, ex + a.maskH * 0.3f, ey + a.maskH * 0.3f, WHITE, 0, 0f)
                        s.oval(ex - a.maskH * 0.14f, ey - a.maskH * 0.14f, ex + a.maskH * 0.14f, ey + a.maskH * 0.14f, INK, 0, 0f)
                    }
                    i += 2
                }
                // cape clasp
                s.oval(a.neckX - w * 0.025f, a.neckY - w * 0.025f, a.neckX + w * 0.025f, a.neckY + w * 0.025f, GOLD, GOLD_EDGE, sw * 0.6f)
            }
            Costume.VIKING -> {
                val rx = a.capW * 0.92f
                val ry = a.capW * 0.85f
                // horns first, so the helmet overlaps their roots
                for (side in intArrayOf(-1, 1)) {
                    val x0 = a.capX + side * rx * 0.88f
                    val y0 = a.capY - ry * 0.25f
                    val cx = a.capX + side * rx * 1.7f
                    val cy = a.capY - ry * 0.05f
                    val x1 = a.capX + side * rx * 1.45f
                    val y1 = a.capY - ry * 1.0f
                    s.quad(x0, y0, cx, cy, x1, y1, HORN_EDGE, rx * 0.42f)
                    s.quad(x0, y0, cx, cy, x1, y1, HORN, rx * 0.28f)
                }
                // dome (top half of an ellipse)
                val n = 14
                val pts = FloatArray((n + 1) * 2)
                for (k in 0..n) {
                    val ang = PI.toFloat() * k / n
                    pts[k * 2] = a.capX + rx * cos(ang)
                    pts[k * 2 + 1] = a.capY - ry * sin(ang)
                }
                s.poly(pts, STEEL, STEEL_EDGE, sw)
                // gold rim
                s.poly(
                    floatArrayOf(
                        a.capX - rx * 1.04f, a.capY - rx * 0.13f,
                        a.capX + rx * 1.04f, a.capY - rx * 0.13f,
                        a.capX + rx * 1.04f, a.capY + rx * 0.13f,
                        a.capX - rx * 1.04f, a.capY + rx * 0.13f
                    ),
                    GOLD, GOLD_EDGE, sw * 0.8f
                )
            }
            Costume.NINJA -> {
                val flutter = if (asleep) 0f else sin(t * 7f) * a.hr * 0.25f
                val back = a.bandCx - a.bandHalfW
                // ribbon tails
                s.quad(back, a.bandY, back - a.hr * 0.7f, a.bandY + a.hr * 0.1f + flutter, back - a.hr * 1.3f, a.bandY + a.hr * 0.5f + flutter * 1.4f, NAVY_EDGE, a.bandH * 1.05f)
                s.quad(back, a.bandY, back - a.hr * 0.7f, a.bandY - a.hr * 0.15f + flutter, back - a.hr * 1.2f, a.bandY - a.hr * 0.2f + flutter * 1.2f, NAVY, a.bandH * 0.8f)
                // band
                s.poly(
                    floatArrayOf(
                        a.bandCx - a.bandHalfW, a.bandY - a.bandH / 2f,
                        a.bandCx + a.bandHalfW, a.bandY - a.bandH / 2f,
                        a.bandCx + a.bandHalfW, a.bandY + a.bandH / 2f,
                        a.bandCx - a.bandHalfW, a.bandY + a.bandH / 2f
                    ),
                    NAVY, NAVY_EDGE, sw * 0.8f
                )
                // metal plate
                val pw = a.bandH * 1.1f
                s.poly(
                    floatArrayOf(
                        a.bandCx - pw, a.bandY - a.bandH * 0.45f,
                        a.bandCx + pw, a.bandY - a.bandH * 0.45f,
                        a.bandCx + pw, a.bandY + a.bandH * 0.45f,
                        a.bandCx - pw, a.bandY + a.bandH * 0.45f
                    ),
                    STEEL, STEEL_EDGE, sw * 0.6f
                )
            }
            else -> Unit
        }
    }
}

/** Draws a [Sketch] onto a real Android canvas. */
class AndroidSketch(var c: android.graphics.Canvas) : Sketch {
    private val fillPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.FILL
    }
    private val strokePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.STROKE
        strokeCap = android.graphics.Paint.Cap.ROUND
        strokeJoin = android.graphics.Paint.Join.ROUND
    }
    private val path = android.graphics.Path()
    private val rect = android.graphics.RectF()

    override fun poly(pts: FloatArray, fill: Int, stroke: Int, sw: Float) {
        path.reset()
        path.moveTo(pts[0], pts[1])
        var i = 2
        while (i < pts.size) {
            path.lineTo(pts[i], pts[i + 1])
            i += 2
        }
        path.close()
        fillPaint.color = fill
        c.drawPath(path, fillPaint)
        if (stroke != 0) {
            strokePaint.color = stroke
            strokePaint.strokeWidth = sw
            c.drawPath(path, strokePaint)
        }
    }

    override fun oval(l: Float, t: Float, r: Float, b: Float, fill: Int, stroke: Int, sw: Float) {
        rect.set(l, t, r, b)
        fillPaint.color = fill
        c.drawOval(rect, fillPaint)
        if (stroke != 0) {
            strokePaint.color = stroke
            strokePaint.strokeWidth = sw
            c.drawOval(rect, strokePaint)
        }
    }

    override fun quad(x0: Float, y0: Float, cx: Float, cy: Float, x1: Float, y1: Float, color: Int, sw: Float) {
        path.reset()
        path.moveTo(x0, y0)
        path.quadTo(cx, cy, x1, y1)
        strokePaint.color = color
        strokePaint.strokeWidth = sw
        c.drawPath(path, strokePaint)
    }

    override fun line(x0: Float, y0: Float, x1: Float, y1: Float, color: Int, sw: Float) {
        strokePaint.color = color
        strokePaint.strokeWidth = sw
        c.drawLine(x0, y0, x1, y1, strokePaint)
    }

    private val textPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = android.graphics.Paint.Align.CENTER
        isFakeBoldText = true
    }

    override fun text(s: String, x: Float, y: Float, size: Float, color: Int) {
        textPaint.textSize = size
        textPaint.color = color
        c.drawText(s, x, y, textPaint)
    }

    override fun save() {
        c.save()
    }

    override fun restore() {
        c.restore()
    }

    override fun translate(x: Float, y: Float) {
        c.translate(x, y)
    }

    override fun scale(k: Float) {
        c.scale(k, k)
    }

    override fun rotate(deg: Float, px: Float, py: Float) {
        c.rotate(deg, px, py)
    }
}
