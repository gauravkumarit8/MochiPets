package com.mochipets.app

/** The places along the status bar the buddy visits, saved as "0.15,0.82,0.9" (fractions of the screen width). */
object BuddySpots {
    const val MAX = 5
    private const val MIN_GAP = 0.04f

    fun parse(s: String?): FloatArray {
        if (s.isNullOrBlank()) return floatArrayOf()
        return s.split(",").mapNotNull { it.trim().toFloatOrNull() }
            .filter { it in 0.02f..0.98f }.take(MAX).toFloatArray()
    }

    /** What the pet uses: the saved spots, or one spot at the right edge (usually the battery). */
    fun effective(s: String?): FloatArray {
        val p = parse(s)
        return if (p.isEmpty()) floatArrayOf(0.9f) else p
    }

    fun format(a: FloatArray): String = a.joinToString(",") { String.format(java.util.Locale.US, "%.3f", it) }

    /** Adds a spot, or returns null if it is too close to an existing one or the list is full. */
    fun add(s: String?, x: Float): String? {
        val list = parse(s)
        if (list.size >= MAX) return null
        val v = x.coerceIn(0.03f, 0.97f)
        if (list.any { kotlin.math.abs(it - v) < MIN_GAP }) return null
        return format((list.toList() + v).sorted().toFloatArray())
    }
}
