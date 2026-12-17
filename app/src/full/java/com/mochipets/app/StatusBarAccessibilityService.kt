package com.mochipets.app

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat

/**
 * Optional Accessibility Service. It has exactly one job: draw the battery badge on top of the
 * status bar (Android only lets accessibility services draw there).
 *
 * It declares no event types and cannot retrieve window content, so it never sees what is on screen.
 */
class StatusBarAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var isRunning = false
    }

    private lateinit var wm: WindowManager
    private lateinit var prefs: SharedPreferences
    private var badge: StatusBadgeView? = null
    private var params: WindowManager.LayoutParams? = null
    private var level = 100
    private var charging = false
    private var animTime = 0f
    private var screenOn = true
    private val handler = Handler(Looper.getMainLooper())

    private val ticker = object : Runnable {
        override fun run() {
            animTime += 0.25f
            badge?.tick(animTime)
            handler.postDelayed(this, 250L)
        }
    }

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key != null && (key.startsWith("sb_") || key == Prefs.KEY_CHARACTER)) {
            handler.post { refresh() }
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    readBattery(intent)
                    refresh()
                }
                Intent.ACTION_SCREEN_OFF -> {
                    screenOn = false
                    handler.removeCallbacks(ticker)
                }
                Intent.ACTION_SCREEN_ON -> {
                    screenOn = true
                    startTicker()
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        prefs = getSharedPreferences(Prefs.NAME, MODE_PRIVATE)
        prefs.registerOnSharedPreferenceChangeListener(prefListener)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        val sticky = ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        if (sticky != null) readBattery(sticky)

        isRunning = true
        refresh()
        startTicker()
    }

    // This service listens to no events.
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        cleanup()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }

    private fun cleanup() {
        isRunning = false
        handler.removeCallbacks(ticker)
        try {
            prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
        } catch (e: Exception) {
            // not registered
        }
        try {
            unregisterReceiver(receiver)
        } catch (e: Exception) {
            // not registered
        }
        removeBadge()
    }

    private fun startTicker() {
        handler.removeCallbacks(ticker)
        if (screenOn && badge != null) handler.postDelayed(ticker, 250L)
    }

    private fun readBattery(intent: Intent) {
        val l = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (l >= 0 && scale > 0) level = l * 100 / scale
        charging = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1) == BatteryManager.BATTERY_STATUS_CHARGING
    }

    private fun removeBadge() {
        badge?.let {
            try {
                wm.removeView(it)
            } catch (e: Exception) {
                // already gone
            }
        }
        badge = null
        params = null
    }

    /** Creates, updates or removes the badge from the saved settings. */
    private fun refresh() {
        val cfg = StatusBarPrefs.load(prefs)
        if (!cfg.enabled) {
            removeBadge()
            return
        }
        val d = resources.displayMetrics.density
        var view = badge
        var lp = params
        if (view == null || lp == null) {
            view = StatusBadgeView(this)
            lp = WindowManager.LayoutParams(
                (cfg.widthDp * d).toInt(),
                (cfg.heightDp * d).toInt(),
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            )
            lp.gravity = Gravity.TOP or Gravity.END
            if (Build.VERSION.SDK_INT >= 30) {
                lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= 28) {
                lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            lp.x = (cfg.endDp * d).toInt()
            lp.y = (cfg.topDp * d).toInt()
            try {
                wm.addView(view, lp)
            } catch (e: Exception) {
                return
            }
            badge = view
            params = lp
            startTicker()
        } else {
            lp.width = (cfg.widthDp * d).toInt()
            lp.height = (cfg.heightDp * d).toInt()
            lp.x = (cfg.endDp * d).toInt()
            lp.y = (cfg.topDp * d).toInt()
            try {
                wm.updateViewLayout(view, lp)
            } catch (e: Exception) {
                // view already removed
            }
        }

        // Experimental, off by default: hide the badge while the status bar itself is hidden (full-screen apps).
        if (cfg.hideInFullscreen && Build.VERSION.SDK_INT >= 30) {
            view.setOnApplyWindowInsetsListener { v, insets ->
                v.visibility = if (insets.isVisible(WindowInsets.Type.statusBars())) View.VISIBLE else View.INVISIBLE
                insets
            }
            view.requestApplyInsets()
        } else {
            view.setOnApplyWindowInsetsListener(null)
            view.visibility = View.VISIBLE
        }

        view.apply(cfg, Unlocks.selected(prefs), level, charging)
    }
}
