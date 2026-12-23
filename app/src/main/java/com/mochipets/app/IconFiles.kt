package com.mochipets.app

import kotlin.math.max

/** The pictures a user can supply for the status bar icons, and how big they are kept. */
enum class IconSlot(val key: String, val title: String) {
    BATTERY("battery", "Battery"),
    BATTERY_LOW("battery_low", "Battery when low (15% or less)"),
    BATTERY_CHARGING("battery_charging", "Battery while charging"),
    WIFI("wifi", "Wifi"),
    SIGNAL("signal", "Signal")
}

object IconFiles {
    /** Pictures are shrunk to this many pixels on the long side before they are saved. */
    const val MAX_SIDE = 256

    /** Refuse pictures larger than this many pixels in total (about 100 megapixels is a bomb, not an icon). */
    const val MAX_PIXELS = 50_000_000L

    fun fileName(slot: IconSlot) = "icon_${slot.key}.png"

    /** Power-of-two sample size so the decoded picture is at most about twice [maxSide]. */
    fun sampleSize(w: Int, h: Int, maxSide: Int): Int {
        var s = 1
        while (max(w, h) / (s * 2) >= maxSide) s *= 2
        return s
    }

    /** Size after scaling so that the long side is at most [maxSide]; never enlarges. */
    fun scaledSize(w: Int, h: Int, maxSide: Int): Pair<Int, Int> {
        val longSide = max(w, h)
        if (longSide <= maxSide) return Pair(w, h)
        val k = maxSide.toFloat() / longSide
        return Pair(max(1, (w * k).toInt()), max(1, (h * k).toInt()))
    }

    /** Which picture to show for the battery: the low or charging one if the user supplied it. */
    fun batterySlot(level: Int, charging: Boolean, has: (IconSlot) -> Boolean): IconSlot = when {
        charging && has(IconSlot.BATTERY_CHARGING) -> IconSlot.BATTERY_CHARGING
        !charging && level <= 15 && has(IconSlot.BATTERY_LOW) -> IconSlot.BATTERY_LOW
        else -> IconSlot.BATTERY
    }
}
