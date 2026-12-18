package com.mochipets.app

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Detects a deliberate shake from accelerometer samples (m/s^2). Pure logic, no Android classes.
 *
 * A shake is [REQUIRED_JOLTS] samples that differ from gravity by more than [JOLT_THRESHOLD]
 * within [WINDOW_MS]. After one shake, [COOLDOWN_MS] must pass before the next, so walking,
 * a bumpy bus or putting the phone down do not trigger it.
 */
class ShakeDetector {
    private var joltCount = 0
    private var windowStart = 0L
    private var lastShake = -COOLDOWN_MS

    /** Returns true when this sample completes a shake. [nowMs] is any monotonic clock in ms. */
    fun onSample(x: Float, y: Float, z: Float, nowMs: Long): Boolean {
        val g = sqrt(x * x + y * y + z * z)
        if (abs(g - GRAVITY) < JOLT_THRESHOLD) return false
        if (nowMs - lastShake < COOLDOWN_MS) return false
        if (joltCount == 0 || nowMs - windowStart > WINDOW_MS) {
            joltCount = 0
            windowStart = nowMs
        }
        joltCount++
        if (joltCount >= REQUIRED_JOLTS) {
            joltCount = 0
            lastShake = nowMs
            return true
        }
        return false
    }

    companion object {
        const val GRAVITY = 9.81f
        const val JOLT_THRESHOLD = 11f
        const val REQUIRED_JOLTS = 4
        const val WINDOW_MS = 800L
        const val COOLDOWN_MS = 3000L
    }
}
