package com.mochipets.app

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws the status bar buddy (front view: head, body, arms, legs, tail) on a [Sketch].
 * Local units: the icon row is 36 units tall, y = 0 is the top edge of the icons, x = 0 is the
 * middle of the spot. [u] converts units to pixels.
 */
object BuddyArt {
    private const val INK = 0xFF3A2A33.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val CHEEK = 0x73FF8FB1
    private const val PINK = 0xFFFF8FB1.toInt()

    private class Look(val fill: Int, val ears: Int, val legs: Boolean, val tail: Int)

    private fun look(t: CharacterType) = when (t) {
        CharacterType.MOCHI -> Look(WHITE, 0, true, 0)
        CharacterType.BHOLU -> Look(0xFFE0A96D.toInt(), 1, true, 1)
        CharacterType.JELLY -> Look(0xFF8FD9B6.toInt(), 2, false, 2)
        else -> Look(0xFFF1ECFF.toInt(), 2, false, 2)
    }

    private fun limb(s: Sketch, x1: Float, y1: Float, x2: Float, y2: Float, w: Float, fill: Int) {
        s.line(x1, y1, x2, y2, INK, w + 3.4f)
        s.line(x1, y1, x2, y2, fill, w)
    }

    fun draw(
        s: Sketch, p: BuddyAnimator.Pose, t: Float, character: CharacterType, costume: Costume,
        u: Float, ox: Float, oy: Float
    ) {
        val type = character.artType
        val v = p.v
        val l = look(type)
        val fill = l.fill
        val bounce = if (p.bounce) -abs(sin(t * 6f)) * 5f else 0f
        val hx = v[BuddyAnimator.HX]
        val hy = v[BuddyAnimator.HY]
        val bx = v[BuddyAnimator.BX]
        val by = v[BuddyAnimator.BY]
        val prx = v[BuddyAnimator.PRX] + if (p.wave) sin(t * 12f) * 4f else 0f
        val walkSwing = if (p.walk) sin(t * 12f) * 3f else 0f
        val sway = sin(t * 2.2f) * v[BuddyAnimator.SWAY]
        val k = if (costume == Costume.VIKING && hy < 0f) 1f - .16f * minOf(1f, -hy / 25f) else 1f

        s.save()
        s.translate(ox, oy + bounce * u)
        s.scale(u * k)
        s.rotate(sway, 0f, 38f)

        // cape (behind everything)
        if (costume == Costume.CAPTAIN) {
            val f = sin(t * 6f) * 4f
            s.poly(
                floatArrayOf(
                    bx - 6f, by - 10f, bx - 24f, by - 14f + f, bx - 31f, by - 2f + f,
                    bx - 22f, by + 10f + f, bx - 6f, by + 4f
                ),
                0xFF7C4DFF.toInt(), 0xFF4A2DB8.toInt(), 2f
            )
        }

        // tail
        if (l.tail != 2) {
            val tx = bx + 13f
            val ty = by + 8f
            val swing = sin(t * (if (l.tail == 1) 9f else 3f)) * (if (l.tail == 1) 5f else 7f)
            val len = if (l.tail == 1) 9f else 14f
            s.quad(tx, ty, tx + 16f, ty + swing, tx + 14f, ty - len + swing, INK, 6.4f)
            s.quad(tx, ty, tx + 16f, ty + swing, tx + 14f, ty - len + swing, fill, 3f)
        }

        // ghost hem bumps
        if (type == CharacterType.GHOST) {
            for (dx in floatArrayOf(-8f, 0f, 8f)) s.oval(bx + dx - 5f, by + 9f, bx + dx + 5f, by + 19f, fill, INK, 2.2f)
        }
        // legs
        if (l.legs) {
            limb(s, bx - 5f, by + 10f, v[BuddyAnimator.FLX], v[BuddyAnimator.FLY] + walkSwing + (if (v[BuddyAnimator.SWAY] != 0f) sin(t * 4f) * 3f else 0f), 5f, fill)
            limb(s, bx + 5f, by + 10f, v[BuddyAnimator.FRX], v[BuddyAnimator.FRY] - walkSwing + (if (v[BuddyAnimator.SWAY] != 0f) cos(t * 4f) * 3f else 0f), 5f, fill)
        }
        // body
        s.oval(bx - 12f, by - 14f, bx + 12f, by + 14f, fill, INK, 2.4f)
        // arms and paws
        limb(s, bx - 8f, by - 7f, v[BuddyAnimator.PLX], v[BuddyAnimator.PLY], 4.5f, fill)
        limb(s, bx + 8f, by - 7f, prx, v[BuddyAnimator.PRY], 4.5f, fill)
        s.oval(v[BuddyAnimator.PLX] - 4.4f, v[BuddyAnimator.PLY] - 4.4f, v[BuddyAnimator.PLX] + 4.4f, v[BuddyAnimator.PLY] + 4.4f, fill, INK, 2f)
        s.oval(prx - 4.4f, v[BuddyAnimator.PRY] - 4.4f, prx + 4.4f, v[BuddyAnimator.PRY] + 4.4f, fill, INK, 2f)

        // ears
        val r = 14f
        if (l.ears == 0) {
            val tw = if (sin(t * 5f) > .96f) 2f else 0f
            s.poly(floatArrayOf(hx - r * .9f, hy - r * .2f, hx - r * .7f, hy - r * 1.5f + tw, hx - r * .05f, hy - r * .85f), fill, INK, 2.4f)
            s.poly(floatArrayOf(hx + r * .9f, hy - r * .2f, hx + r * .7f, hy - r * 1.5f, hx + r * .05f, hy - r * .85f), fill, INK, 2.4f)
        } else if (l.ears == 1) {
            val ear = 0xFFB9793A.toInt()
            s.oval(hx - r * 1.35f, hy - r * .55f, hx - r * .65f, hy + r * .75f, ear, INK, 2.2f)
            s.oval(hx + r * .65f, hy - r * .55f, hx + r * 1.35f, hy + r * .75f, ear, INK, 2.2f)
        }
        // head
        s.oval(hx - r, hy - r, hx + r, hy + r, fill, INK, 2.4f)
        if (type == CharacterType.JELLY) s.oval(hx - 10f, hy - 10f, hx - 3f, hy - 5f, 0x99FFFFFF.toInt(), 0, 0f)

        // captain's mask sits under the eyes
        if (costume == Costume.CAPTAIN) s.oval(hx - 10.5f, hy - 6.5f, hx + 10.5f, hy + 4.5f, 0xFFFFC107.toInt(), 0xFFB38600.toInt(), 1.6f)

        // eyes
        val look = sin(t * 1.1f) * v[BuddyAnimator.LOOK]
        val ey = hy - 1f
        val blink = (t % 3.6f) < .12f
        for (ex in floatArrayOf(hx - 5f + look, hx + 5f + look)) {
            when {
                p.eye == BuddyAnimator.EYE_HAPPY -> s.quad(ex - 2.6f, ey + 1f, ex, ey - 3f, ex + 2.6f, ey + 1f, INK, 1.8f)
                p.eye == BuddyAnimator.EYE_CLOSED || blink -> s.quad(ex - 2.6f, ey, ex, ey + 3f, ex + 2.6f, ey, INK, 1.8f)
                p.eye == BuddyAnimator.EYE_HALF -> s.line(ex - 2.6f, ey, ex + 2.6f, ey, INK, 2f)
                else -> s.oval(ex - 2.1f, ey - 2.1f, ex + 2.1f, ey + 2.1f, INK, 0, 0f)
            }
        }
        if (type == CharacterType.BHOLU) s.oval(hx + look * .5f - 2.6f, hy + 2f, hx + look * .5f + 2.6f, hy + 6f, INK, 0, 0f)
        else s.oval(hx + look * .5f - 1.8f, hy + 3f, hx + look * .5f + 1.8f, hy + 5.4f, PINK, 0, 0f)
        s.oval(hx - 11.6f, hy + 1.4f, hx - 6.4f, hy + 6.6f, CHEEK, 0, 0f)
        s.oval(hx + 6.4f, hy + 1.4f, hx + 11.6f, hy + 6.6f, CHEEK, 0, 0f)

        // costumes on the head
        if (costume == Costume.VIKING) {
            val cy = hy - r * .72f
            val rx = r * .95f
            for (side in intArrayOf(-1, 1)) {
                val x0 = hx + side * rx
                s.quad(x0, cy, x0 + side * 8f, cy - 4f, x0 + side * 6f, cy - 20f, 0xFF8A7A55.toInt(), 6f)
                s.quad(x0, cy, x0 + side * 8f, cy - 4f, x0 + side * 6f, cy - 20f, 0xFFFFF3D6.toInt(), 3.4f)
            }
            val n = 12
            val pts = FloatArray((n + 1) * 2)
            for (i in 0..n) {
                val a = Math.PI.toFloat() * i / n
                pts[i * 2] = hx + rx * cos(a)
                pts[i * 2 + 1] = cy - rx * .85f * sin(a)
            }
            s.poly(pts, 0xFFB0BEC5.toInt(), 0xFF546E7A.toInt(), 2f)
            s.poly(floatArrayOf(hx - rx - 1f, cy - 3f, hx + rx + 1f, cy - 3f, hx + rx + 1f, cy + 3f, hx - rx - 1f, cy + 3f), 0xFFFFC107.toInt(), 0xFFB38600.toInt(), 1.4f)
        }
        if (costume == Costume.NINJA) {
            val by2 = hy - r * .45f
            val f = sin(t * 7f) * 3.5f
            val navy = 0xFF263859.toInt()
            val dark = 0xFF101A2E.toInt()
            s.quad(hx - r * .85f, by2, hx - r * 1.5f, by2 + 1.5f + f, hx - r * 2.0f, by2 + 7f + f * 1.4f, dark, 5f)
            s.quad(hx - r * .85f, by2, hx - r * 1.5f, by2 - 2f + f, hx - r * 1.9f, by2 - 3f + f * 1.2f, navy, 4f)
            s.poly(floatArrayOf(hx - r * .9f, by2 - 2.4f, hx + r * .9f, by2 - 2.4f, hx + r * .9f, by2 + 2.4f, hx - r * .9f, by2 + 2.4f), navy, dark, 1.6f)
            s.poly(floatArrayOf(hx - 4f, by2 - 2f, hx + 4f, by2 - 2f, hx + 4f, by2 + 2f, hx - 4f, by2 + 2f), 0xFFB0BEC5.toInt(), 0xFF546E7A.toInt(), 1f)
        }
        s.restore()

        // effects, drawn upright next to the pet
        s.save()
        s.translate(ox, oy + bounce * u)
        s.scale(u)
        when (p.fx) {
            BuddyAnimator.FX_BOLT -> {
                val a = (0x99 + (0x66 * abs(sin(t * 5f))).toInt()) shl 24
                s.poly(floatArrayOf(30f, -44f, 22f, -26f, 29f, -26f, 25f, -10f, 38f, -31f, 31f, -31f, 36f, -44f), a or 0xFFD43B, 0xB38600 or (a), 1.4f)
            }
            BuddyAnimator.FX_HEART -> for (h in 0 until 3) {
                val ph = (t * .6f + h / 3f) % 1f
                s.text("\u2665", 24f + h * 7f, -12f - ph * 30f, 13f, (((1f - ph) * 255).toInt() shl 24) or 0xFF5C8A)
            }
            BuddyAnimator.FX_ZZZ -> for (z in 0 until 3) {
                val q = (t * .4f + z / 3f) % 1f
                s.text("z", 22f + z * 6f, -22f - q * 22f, 10f + z * 2f, (((1f - q) * 255).toInt() shl 24) or 0xD9D0FF)
            }
            BuddyAnimator.FX_SWEAT -> {
                val dy = hy - 8f + ((t * .8f) % 1f) * 10f
                s.oval(18f, dy + 3f, 22f, dy + 9f, 0xFF8FD3FF.toInt(), 0xFF2F7FB5.toInt(), 1f)
                s.poly(floatArrayOf(20f, dy - 1f, 18.4f, dy + 4f, 21.6f, dy + 4f), 0xFF8FD3FF.toInt(), 0, 0f)
            }
        }
        s.restore()
    }
}
