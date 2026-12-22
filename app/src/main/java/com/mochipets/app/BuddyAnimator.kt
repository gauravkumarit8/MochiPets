package com.mochipets.app

import kotlin.math.pow

/**
 * The brain of the status bar buddy: a pet that visits "spots" along the status bar (under the
 * clock, the signal, the battery...) and peeks, sits and hangs at each one. Pure logic, no
 * Android classes, so it can be tested. Coordinates are in "preview units": the icon row is
 * 36 units tall, its top edge is y = 0, and x = 0 is the middle of the spot.
 */
class BuddyAnimator {

    companion object {
        const val MODE_AUTO = 0
        const val MODE_PEEK = 1
        const val MODE_SIT = 2
        const val MODE_HANG = 3

        const val FX_NONE = 0
        const val FX_BOLT = 1
        const val FX_HEART = 2
        const val FX_ZZZ = 3
        const val FX_SWEAT = 4

        const val EYE_OPEN = 0
        const val EYE_HAPPY = 1
        const val EYE_CLOSED = 2
        const val EYE_HALF = 3

        const val HX = 0; const val HY = 1; const val BX = 2; const val BY = 3
        const val PLX = 4; const val PLY = 5; const val PRX = 6; const val PRY = 7
        const val FLX = 8; const val FLY = 9; const val FRX = 10; const val FRY = 11
        const val SWAY = 12; const val LOOK = 13
        const val N = 14

        fun pose(
            hx: Float, hy: Float, bx: Float, by: Float,
            plx: Float, ply: Float, prx: Float, pry: Float,
            flx: Float, fly: Float, frx: Float, fry: Float,
            sway: Float = 0f, look: Float = 0f,
            eye: Int = EYE_OPEN, wave: Boolean = false, bounce: Boolean = false, fx: Int = FX_NONE
        ) = Pose(floatArrayOf(hx, hy, bx, by, plx, ply, prx, pry, flx, fly, frx, fry, sway, look), eye, wave, bounce, false, fx)

        val HIDDEN = pose(0f, 18f, 0f, 22f, -9f, 10f, 9f, 10f, -5f, 30f, 5f, 30f)
        val PEEK = pose(0f, -7f, 0f, 20f, -11f, -1f, 11f, -1f, -5f, 30f, 5f, 30f, look = 4f)
        val SIT = pose(0f, -28f, 0f, -12f, -9f, -12f, 9f, -12f, -6f, 0f, 6f, 0f)
        val WAVE = pose(0f, -28f, 0f, -12f, -9f, -12f, 17f, -30f, -6f, 0f, 6f, 0f, eye = EYE_HAPPY, wave = true)
        val SIDE = pose(44f, 8f, 44f, 24f, 36f, 2f, 36f, 10f, 40f, 42f, 48f, 42f, sway = 2f)
        val HANG = pose(0f, 51f, 0f, 66f, -10f, 39f, 10f, 39f, -5f, 84f, 5f, 84f, sway = 7f)
        val TIRED = pose(0f, 55f, 0f, 71f, -10f, 39f, 10f, 39f, -5f, 90f, 5f, 90f, sway = 3f, eye = EYE_HALF, fx = FX_SWEAT)
        val CHEER = pose(0f, -28f, 0f, -12f, -17f, -32f, 17f, -32f, -6f, 0f, 6f, 0f, eye = EYE_HAPPY, bounce = true, fx = FX_BOLT)
        val LOVE = pose(0f, -28f, 0f, -12f, -17f, -32f, 17f, -32f, -6f, 0f, 6f, 0f, eye = EYE_HAPPY, bounce = true, fx = FX_HEART)
        val SLEEP = pose(3f, -22f, 0f, -12f, -8f, -8f, 8f, -8f, -6f, 0f, 6f, 0f, eye = EYE_CLOSED, fx = FX_ZZZ)
    }

    enum class Mood { NORMAL, TIRED, CHARGING, FULL, NIGHT }

    class Pose(
        val v: FloatArray, val eye: Int, val wave: Boolean, val bounce: Boolean,
        val walk: Boolean, val fx: Int
    ) {
        fun walking() = Pose(v, eye, wave, bounce, true, fx)
        fun copy() = Pose(v.copyOf(), eye, wave, bounce, walk, fx)
    }

    private class Step(val pose: Pose, val move: Float, val hold: Float, val spot: Int)

    /** Where the pet is, as a fraction of the screen width, and how it looks right now. */
    var x: Float = 0.9f
        private set
    var pose: Pose = HIDDEN.copy()
        private set

    private var spots = floatArrayOf(0.9f)
    private var mode = MODE_AUTO
    private var mood = Mood.NORMAL
    private var steps: List<Step> = emptyList()
    private var index = 0
    private var time = 0f
    private var from: Pose = HIDDEN.copy()
    private var fromX = 0.9f

    fun configure(spots: FloatArray, mode: Int, mood: Mood) {
        val s = if (spots.isEmpty()) floatArrayOf(0.9f) else spots
        if (s.contentEquals(this.spots) && mode == this.mode && mood == this.mood && steps.isNotEmpty()) return
        this.spots = s
        this.mode = mode
        this.mood = mood
        steps = build()
        index = 0
        time = 0f
        from = pose.copy()
        fromX = x
    }

    private fun rightmost(): Int {
        var best = 0
        for (i in spots.indices) if (spots[i] > spots[best]) best = i
        return best
    }

    private fun build(): List<Step> {
        val r = rightmost()
        when (mood) {
            Mood.NIGHT -> return listOf(Step(SLEEP, 1f, 999f, r))
            Mood.CHARGING -> return listOf(Step(PEEK, .7f, 1.2f, r), Step(CHEER, .8f, 999f, r))
            Mood.TIRED -> return listOf(Step(TIRED, 1f, 999f, r))
            Mood.FULL -> return listOf(Step(LOVE, .8f, 999f, r))
            Mood.NORMAL -> Unit
        }
        val n = spots.size
        val out = ArrayList<Step>()
        for (i in 0 until n) {
            val next = (i + 1) % n
            when (mode) {
                MODE_PEEK -> {
                    out += Step(HIDDEN, .5f, .3f, i)
                    out += Step(PEEK, .7f, 2.4f, i)
                    if (n > 1) out += Step(HIDDEN, 1f, 0f, next)
                }
                MODE_SIT -> {
                    out += Step(SIT, .9f, 2.4f, i)
                    out += Step(WAVE, .3f, 1.4f, i)
                    if (n > 1) out += Step(SIT.walking(), 1.6f, .1f, next)
                }
                MODE_HANG -> {
                    out += Step(HANG, .8f, 2.8f, i)
                    if (n > 1) out += Step(HANG.walking(), 1.6f, .1f, next)
                }
                else -> {
                    out += Step(HIDDEN, .6f, .3f, i)
                    out += Step(PEEK, .7f, 2f, i)
                    out += Step(SIT, .9f, 1.6f, i)
                    out += Step(WAVE, .3f, 1.3f, i)
                    out += Step(SIDE, .7f, .15f, i)
                    out += Step(HANG, .8f, 2.4f, i)
                    if (n > 1) {
                        out += Step(HANG.walking(), 1.6f, 0f, next)
                        out += Step(SIDE, .7f, .15f, next)
                    } else {
                        out += Step(SIDE, .7f, .15f, i)
                    }
                }
            }
        }
        return out
    }

    private fun easeBack(t: Float): Float {
        val c = 1.4f
        val c3 = c + 1f
        return 1f + c3 * (t - 1f).pow(3) + c * (t - 1f).pow(2)
    }

    private fun easeQuad(t: Float): Float = if (t < .5f) 2f * t * t else 1f - (-2f * t + 2f).pow(2) / 2f

    fun update(dt: Float) {
        if (steps.isEmpty()) return
        time += dt
        val step = steps[index]
        val target = step.pose
        if (time < step.move) {
            val f = (time / step.move).coerceIn(0f, 1f)
            val e = easeBack(f)
            val v = FloatArray(N)
            for (i in 0 until N) v[i] = from.v[i] + (target.v[i] - from.v[i]) * e
            pose = Pose(v, if (f > .5f) target.eye else from.eye, target.wave, target.bounce, target.walk, target.fx)
            x = fromX + (spots[step.spot] - fromX) * easeQuad(f)
        } else {
            pose = target.copy()
            x = spots[step.spot]
            if (time > step.move + step.hold) {
                from = pose.copy()
                fromX = x
                index = (index + 1) % steps.size
                time = 0f
            }
        }
    }
}
