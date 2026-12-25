package com.mochipets.app

import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Built-in pet-style status bar icons, drawn on a [Sketch]: a battery that is the pet's face and
 * fills with the charge, wifi arcs and signal bars topped with the pet's ears.
 * Each icon is drawn in its own small coordinate box, see [bounds].
 */
object IconArt {
    enum class Kind { BATTERY, WIFI, SIGNAL }

    private const val INK = 0xFF3A2A33.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val EMPTY = 0xFFA9B1CF.toInt()

    /** Left, top, right, bottom of the drawing, so a view can scale and centre it. */
    fun bounds(k: Kind): FloatArray = when (k) {
        Kind.BATTERY -> floatArrayOf(-16f, -16f, 16f, 12.5f)
        Kind.WIFI -> floatArrayOf(-16f, -17f, 16f, 4f)
        Kind.SIGNAL -> floatArrayOf(-1f, -25f, 25f, 1f)
    }

    private fun fill(t: CharacterType) = when (t) {
        CharacterType.MOCHI -> WHITE
        CharacterType.BHOLU -> 0xFFE0A96D.toInt()
        CharacterType.JELLY -> 0xFF8FD9B6.toInt()
        else -> 0xFFF1ECFF.toInt()
    }

    private fun levelColor(p: Int) = when {
        p <= 15 -> 0xFFE53935.toInt()
        p <= 30 -> 0xFFFFB300.toInt()
        else -> 0xFF43A047.toInt()
    }

    private fun catEars(s: Sketch, cx: Float, cy: Float, r: Float, f: Int) {
        s.poly(floatArrayOf(cx - r * .9f, cy - r * .3f, cx - r * .7f, cy - r * 1.35f, cx - r * .1f, cy - r * .85f), f, INK, 1.2f)
        s.poly(floatArrayOf(cx + r * .9f, cy - r * .3f, cx + r * .7f, cy - r * 1.35f, cx + r * .1f, cy - r * .85f), f, INK, 1.2f)
    }

    private fun dogEars(s: Sketch, cx: Float, cy: Float, r: Float) {
        val ear = 0xFFB9793A.toInt()
        s.oval(cx - r * 1.35f, cy - r * .7f, cx - r * .65f, cy + r * .5f, ear, INK, 1.2f)
        s.oval(cx + r * .65f, cy - r * .7f, cx + r * 1.35f, cy + r * .5f, ear, INK, 1.2f)
    }

    /** The pet's face as a battery. [time] only animates the charging bolt. */
    fun battery(s: Sketch, pet: CharacterType, pct: Int, charging: Boolean, time: Float) {
        val t = pet.artType
        val r = 11f
        val f = fill(t)
        val p = pct.coerceIn(0, 100)
        when (t) {
            CharacterType.MOCHI -> catEars(s, 0f, 0f, r, f)
            CharacterType.BHOLU -> dogEars(s, 0f, 0f, r)
            else -> Unit
        }
        s.oval(-r, -r, r, r, EMPTY, INK, 1.6f)
        // the charge: the part of the circle below the level line
        val lvl = maxOf(.06f, p / 100f)
        val top = r - 2f * r * lvl
        val c = (top / r).coerceIn(-1f, 1f)
        val phi0 = acos(c)
        val n = 16
        val pts = FloatArray((n + 1) * 2)
        for (i in 0..n) {
            val a = -phi0 + 2f * phi0 * i / n
            pts[i * 2] = (r - .8f) * sin(a)
            pts[i * 2 + 1] = (r - .8f) * cos(a)
        }
        s.poly(pts, f, 0, 0f)
        val half = (r - .8f) * sin(phi0)
        s.line(-half, top, half, top, levelColor(p), 1.8f)
        s.oval(-r, -r, r, r, 0, INK, 1.6f)

        val happy = charging || p >= 100
        val sad = p <= 15 && !charging
        val ey = -r * .12f
        val ex = r * .36f
        if (happy) {
            s.quad(-ex - 2.4f, ey + 1f, -ex, ey - 2.6f, -ex + 2.4f, ey + 1f, INK, 1.5f)
            s.quad(ex - 2.4f, ey + 1f, ex, ey - 2.6f, ex + 2.4f, ey + 1f, INK, 1.5f)
            s.quad(-3f, r * .28f, 0f, r * .28f + 5f, 3f, r * .28f, INK, 1.4f)
        } else if (sad) {
            s.oval(-ex - 1.7f, ey - 1.7f, -ex + 1.7f, ey + 1.7f, INK, 0, 0f)
            s.oval(ex - 1.7f, ey - 1.7f, ex + 1.7f, ey + 1.7f, INK, 0, 0f)
            s.quad(-3f, r * .45f, 0f, r * .45f - 5f, 3f, r * .45f, INK, 1.4f)
        } else {
            s.oval(-ex - 1.7f, ey - 1.7f, -ex + 1.7f, ey + 1.7f, INK, 0, 0f)
            s.oval(ex - 1.7f, ey - 1.7f, ex + 1.7f, ey + 1.7f, INK, 0, 0f)
            s.quad(-2.6f, r * .3f, 0f, r * .3f + 4f, 2.6f, r * .3f, INK, 1.3f)
        }
        if (charging) {
            val a = (0x99 + (0x66 * abs(sin(time * 5f))).toInt()) shl 24
            s.poly(
                floatArrayOf(r * .55f, -r * 1.1f, r * .1f, -r * .1f, r * .5f, -r * .1f, r * .2f, r * .8f, r * 1.0f, -r * .35f, r * .55f, -r * .35f),
                a or 0xFFD43B, a or 0xB38600, .8f
            )
        }
    }

    /** Wifi arcs, [strength] 1..3, with the pet's ears on the outer arc. */
    fun wifi(s: Sketch, pet: CharacterType, strength: Int) {
        val t = pet.artType
        val radii = floatArrayOf(5f, 9f, 13f)
        for (i in 0 until 3) {
            val r = radii[i]
            val a = PI.toFloat() / 4f
            val x = sin(a) * r
            val y = -cos(a) * r
            val col = if (i < strength) WHITE else 0x52FFFFFF
            // the arc as a curve through its middle
            // a quadratic whose peak (at its middle) is -r: control point is 2 * (-r) - y
            s.quad(-x, y, 0f, -2f * r - y, x, y, col, 2.4f)
        }
        s.oval(-1.8f, -.8f, 1.8f, 2.8f, WHITE, 0, 0f)
        when (t) {
            CharacterType.MOCHI -> {
                s.poly(floatArrayOf(-14f, -8f, -12f, -16f, -7f, -11f), WHITE, INK, 1f)
                s.poly(floatArrayOf(14f, -8f, 12f, -16f, 7f, -11f), WHITE, INK, 1f)
            }
            CharacterType.BHOLU -> {
                s.oval(-16.4f, -10.4f, -11.6f, -1.6f, 0xFFB9793A.toInt(), INK, 1f)
                s.oval(11.6f, -10.4f, 16.4f, -1.6f, 0xFFB9793A.toInt(), INK, 1f)
            }
            else -> Unit
        }
    }

    /** Four signal bars, [strength] 1..4, with the pet's ears on the tallest bar. */
    fun signal(s: Sketch, pet: CharacterType, strength: Int) {
        val t = pet.artType
        val h = floatArrayOf(5f, 9f, 13f, 17f)
        for (i in 0 until 4) {
            val col = if (i < strength) WHITE else 0x52FFFFFF
            s.poly(floatArrayOf(i * 6f, -h[i], i * 6f + 4f, -h[i], i * 6f + 4f, 0f, i * 6f, 0f), col, 0, 0f)
        }
        when (t) {
            CharacterType.MOCHI -> {
                s.poly(floatArrayOf(17.5f, -17f, 17.5f, -24f, 21f, -19f), WHITE, INK, .9f)
                s.poly(floatArrayOf(24.5f, -17f, 24.5f, -24f, 21f, -19f), WHITE, INK, .9f)
            }
            CharacterType.BHOLU -> {
                s.oval(14.2f, -22.6f, 18.2f, -15.4f, 0xFFB9793A.toInt(), INK, .9f)
                s.oval(23.8f, -22.6f, 27.8f, -15.4f, 0xFFB9793A.toInt(), INK, .9f)
            }
            else -> Unit
        }
    }
}
