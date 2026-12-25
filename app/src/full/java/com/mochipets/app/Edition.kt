package com.mochipets.app

import android.content.Context
import android.content.Intent

/** The "full" edition: adds the optional status bar battery pet (uses an Accessibility Service). */
object Edition {

    const val STATUS_BAR = true

    fun openStatusBar(context: Context) {
        context.startActivity(Intent(context, StatusBarSettingsActivity::class.java))
    }
}
