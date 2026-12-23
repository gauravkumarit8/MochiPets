package com.mochipets.app

import android.content.Context
import android.content.Intent

/** The "full" edition: adds the optional status bar battery pet (uses an Accessibility Service). */
object Edition {
    /** Icons count as on if any status bar icon is replaced. */
    fun displayMode(p: android.content.SharedPreferences): Int {
        val icons = StatusBarPrefs.anyIconOn(p)
        val pet = p.getBoolean(Prefs.KEY_ROAM, true)
        return when {
            icons && !pet -> DisplayMode.ICONS_ONLY
            !icons && pet -> DisplayMode.PET_ONLY
            else -> DisplayMode.BOTH
        }
    }

    fun setDisplayMode(p: android.content.SharedPreferences, mode: Int) {
        val e = p.edit()
        when (mode) {
            DisplayMode.ICONS_ONLY -> {
                e.putBoolean(Prefs.KEY_ROAM, false)
                if (!StatusBarPrefs.anyIconOn(p)) e.putBoolean(StatusBarPrefs.KEY_ENABLED, true)
            }
            DisplayMode.PET_ONLY -> {
                e.putBoolean(Prefs.KEY_ROAM, true)
                e.putBoolean(StatusBarPrefs.KEY_ENABLED, false)
                e.putBoolean(StatusBarPrefs.KEY_WIFI_ON, false)
                e.putBoolean(StatusBarPrefs.KEY_SIGNAL_ON, false)
            }
            else -> {
                e.putBoolean(Prefs.KEY_ROAM, true)
                if (!StatusBarPrefs.anyIconOn(p)) e.putBoolean(StatusBarPrefs.KEY_ENABLED, true)
            }
        }
        e.apply()
    }

    const val STATUS_BAR = true

    fun openStatusBar(context: Context) {
        context.startActivity(Intent(context, StatusBarSettingsActivity::class.java))
    }
}
