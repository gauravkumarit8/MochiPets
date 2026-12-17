package com.mochipets.app

import android.content.SharedPreferences

/** Settings and small rules for the status bar battery badge. Pure logic, easy to test. */
object StatusBarPrefs {
    const val KEY_CONSENT = "sb_consent"
    const val KEY_ENABLED = "sb_enabled"
    const val KEY_STYLE = "sb_style"
    const val KEY_BG = "sb_bg"
    const val KEY_WIDTH = "sb_width_dp"
    const val KEY_HEIGHT = "sb_height_dp"
    const val KEY_END = "sb_end_dp"
    const val KEY_TOP = "sb_top_dp"
    const val KEY_HIDE_FULLSCREEN = "sb_hide_fs"

    const val STYLE_PET_PERCENT = 0
    const val STYLE_PET_ONLY = 1
    const val STYLE_PERCENT_ONLY = 2

    const val BG_BLACK = 0
    const val BG_WHITE = 1
    const val BG_GRAY = 2
    const val BG_NONE = 3

    const val DEFAULT_WIDTH = 46
    const val MIN_WIDTH = 20
    const val MAX_WIDTH = 100
    const val DEFAULT_HEIGHT = 24
    const val MIN_HEIGHT = 14
    const val MAX_HEIGHT = 48
    const val DEFAULT_END = 8
    const val MIN_END = 0
    const val MAX_END = 120
    const val DEFAULT_TOP = 0
    const val MIN_TOP = 0
    const val MAX_TOP = 24

    const val LOW_BATTERY = 15

    class Config(
        val enabled: Boolean,
        val style: Int,
        val bg: Int,
        val widthDp: Int,
        val heightDp: Int,
        val endDp: Int,
        val topDp: Int,
        val hideInFullscreen: Boolean
    )

    fun load(p: SharedPreferences): Config = Config(
        enabled = p.getBoolean(KEY_ENABLED, true),
        style = p.getInt(KEY_STYLE, STYLE_PET_PERCENT).coerceIn(STYLE_PET_PERCENT, STYLE_PERCENT_ONLY),
        bg = p.getInt(KEY_BG, BG_BLACK).coerceIn(BG_BLACK, BG_NONE),
        widthDp = p.getInt(KEY_WIDTH, DEFAULT_WIDTH).coerceIn(MIN_WIDTH, MAX_WIDTH),
        heightDp = p.getInt(KEY_HEIGHT, DEFAULT_HEIGHT).coerceIn(MIN_HEIGHT, MAX_HEIGHT),
        endDp = p.getInt(KEY_END, DEFAULT_END).coerceIn(MIN_END, MAX_END),
        topDp = p.getInt(KEY_TOP, DEFAULT_TOP).coerceIn(MIN_TOP, MAX_TOP),
        hideInFullscreen = p.getBoolean(KEY_HIDE_FULLSCREEN, false)
    )

    fun hasConsent(p: SharedPreferences): Boolean = p.getBoolean(KEY_CONSENT, false)

    /** Face shown for a battery state: happy while charging, sleepy when low, otherwise normal. */
    fun petStateFor(level: Int, charging: Boolean): PetState = when {
        charging -> PetState.REACT
        level <= LOW_BATTERY -> PetState.SLEEP
        else -> PetState.IDLE
    }

    fun backgroundColor(bg: Int): Int = when (bg) {
        BG_BLACK -> 0xFF000000.toInt()
        BG_WHITE -> 0xFFFFFFFF.toInt()
        BG_GRAY -> 0xFF3A3A3A.toInt()
        else -> 0
    }

    fun textColor(bg: Int, level: Int): Int = when {
        level <= LOW_BATTERY -> 0xFFFF5C5C.toInt()
        bg == BG_WHITE -> 0xFF1B1B1B.toInt()
        else -> 0xFFFFFFFF.toInt()
    }
}
