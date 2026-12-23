package com.mochipets.app

import android.content.Context

/** The "lite" edition: no Accessibility Service and no status bar feature. */
object Edition {
    fun displayMode(p: android.content.SharedPreferences): Int = DisplayMode.BOTH

    fun setDisplayMode(p: android.content.SharedPreferences, mode: Int) {}

    const val STATUS_BAR = false

    @Suppress("UNUSED_PARAMETER")
    fun openStatusBar(context: Context) {
        // Not available in the lite edition.
    }
}
