package com.mochipets.app

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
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
import android.widget.Toast
import androidx.core.content.ContextCompat

/**
 * Optional Accessibility Service. It has exactly one job: draw the user's chosen battery, wifi and
 * signal icons on top of the status bar (Android only lets accessibility services draw there).
 *
 * It declares no event types and cannot retrieve window content, so it never sees what is on screen.
 */
class StatusBarAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var isRunning = false

        /** Lets the settings screen ask this service to show the "touch where it goes" helper. */
        @Volatile
        var instance: StatusBarAccessibilityService? = null
    }

    private class Win(val view: View, val lp: WindowManager.LayoutParams)

    private lateinit var wm: WindowManager
    private lateinit var prefs: SharedPreferences
    private var battery: Win? = null
    private var wifi: Win? = null
    private var signal: Win? = null
    private var picker: SpotPicker? = null
    private var level = 100
    private var charging = false
    private var animTime = 0f
    private var screenOn = true
    private val handler = Handler(Looper.getMainLooper())

    private val ticker = object : Runnable {
        override fun run() {
            animTime += 0.25f
            (battery?.view as? StatusBadgeView)?.tick(animTime)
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
        instance = this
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
        instance = null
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
        endPicker()
        battery = remove(battery)
        wifi = remove(wifi)
        signal = remove(signal)
    }

    private fun startTicker() {
        handler.removeCallbacks(ticker)
        if (screenOn && battery != null) handler.postDelayed(ticker, 250L)
    }

    private fun readBattery(intent: Intent) {
        val l = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (l >= 0 && scale > 0) level = l * 100 / scale
        charging = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1) == BatteryManager.BATTERY_STATUS_CHARGING
    }

    private fun remove(w: Win?): Win? {
        w?.let {
            try {
                wm.removeView(it.view)
            } catch (e: Exception) {
                // already gone
            }
        }
        return null
    }

    /** Creates, resizes or removes one icon window. Returns the window that should be kept, or null. */
    private fun sync(
        existing: Win?, on: Boolean, make: () -> View,
        widthDp: Int, heightDp: Int, endDp: Int, topDp: Int, hideInFullscreen: Boolean
    ): Win? {
        if (!on) return remove(existing)
        val d = resources.displayMetrics.density
        var win = existing
        if (win == null) {
            val lp = WindowManager.LayoutParams(
                (widthDp * d).toInt(),
                (heightDp * d).toInt(),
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
            lp.x = (endDp * d).toInt()
            lp.y = (topDp * d).toInt()
            val v = make()
            try {
                wm.addView(v, lp)
            } catch (e: Exception) {
                return null
            }
            win = Win(v, lp)
        } else {
            win.lp.width = (widthDp * d).toInt()
            win.lp.height = (heightDp * d).toInt()
            win.lp.x = (endDp * d).toInt()
            win.lp.y = (topDp * d).toInt()
            try {
                wm.updateViewLayout(win.view, win.lp)
            } catch (e: Exception) {
                // view already removed
            }
        }
        // Experimental, off by default: hide while the status bar itself is hidden (full-screen apps).
        val view = win.view
        if (hideInFullscreen && Build.VERSION.SDK_INT >= 30) {
            view.setOnApplyWindowInsetsListener { v, insets ->
                v.visibility = if (insets.isVisible(WindowInsets.Type.statusBars())) View.VISIBLE else View.INVISIBLE
                insets
            }
            view.requestApplyInsets()
        } else {
            view.setOnApplyWindowInsetsListener(null)
            view.visibility = View.VISIBLE
        }
        return win
    }

    /** Creates, updates or removes the icons from the saved settings. */
    private fun refresh() {
        val cfg = StatusBarPrefs.load(prefs)
        val character = Unlocks.selected(prefs)

        battery = sync(
            battery, cfg.enabled, { StatusBadgeView(this) },
            cfg.widthDp, cfg.heightDp, cfg.endDp, cfg.topDp, cfg.hideInFullscreen
        )
        (battery?.view as? StatusBadgeView)?.let {
            val slot = IconFiles.batterySlot(level, charging) { s -> IconStore.has(this, s) }
            it.apply(cfg, character, level, charging, IconStore.load(this, slot, cfg.iconRev))
        }

        wifi = sync(
            wifi, cfg.wifiOn, { StatusIconView(this) },
            StatusBarPrefs.wifiWidthDp(cfg.heightDp), cfg.heightDp, cfg.wifiEndDp, cfg.topDp, cfg.hideInFullscreen
        )
        configureIcon(wifi, cfg, IconArt.Kind.WIFI, IconSlot.WIFI, character)

        signal = sync(
            signal, cfg.signalOn, { StatusIconView(this) },
            StatusBarPrefs.signalWidthDp(cfg.heightDp), cfg.heightDp, cfg.signalEndDp, cfg.topDp, cfg.hideInFullscreen
        )
        configureIcon(signal, cfg, IconArt.Kind.SIGNAL, IconSlot.SIGNAL, character)

        startTicker()
    }

    private fun configureIcon(w: Win?, cfg: StatusBarPrefs.Config, kind: IconArt.Kind, slot: IconSlot, character: CharacterType) {
        val v = w?.view as? StatusIconView ?: return
        v.kind = kind
        v.character = character
        v.custom = IconStore.load(this, slot, cfg.iconRev)
        v.background = if (cfg.bg == StatusBarPrefs.BG_NONE) null else
            android.graphics.drawable.GradientDrawable().apply {
                setColor(StatusBarPrefs.backgroundColor(cfg.bg))
                cornerRadius = 3 * resources.displayMetrics.density
            }
        v.invalidate()
    }

    // ---------- choosing where an icon goes ----------

    /** Shows a see-through layer; the user touches straight below the system icon to be covered. */
    fun pickPosition(slotName: String) {
        endPicker()
        val cfg = StatusBarPrefs.load(prefs)
        val (widthDp, key, label) = when (slotName) {
            "wifi" -> Triple(StatusBarPrefs.wifiWidthDp(cfg.heightDp), StatusBarPrefs.KEY_WIFI_END, "wifi")
            "signal" -> Triple(StatusBarPrefs.signalWidthDp(cfg.heightDp), StatusBarPrefs.KEY_SIGNAL_END, "signal")
            else -> Triple(cfg.widthDp, StatusBarPrefs.KEY_END, "battery")
        }
        val d = resources.displayMetrics.density
        val p = SpotPicker(
            this,
            onPick = { x ->
                val end = StatusBarPrefs.endDpForTouch(x, resources.displayMetrics.widthPixels / d, widthDp)
                prefs.edit().putInt(key, end).apply()
                endPicker()
                Toast.makeText(this, "Placed. Fine-tune it with the sliders if needed.", Toast.LENGTH_LONG).show()
            },
            onCancel = { endPicker() },
            title = "Touch the screen straight below your phone's $label icon",
            hint = "A dotted line follows your finger. Line it up with the icon, then lift."
        )
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        try {
            wm.addView(p, params)
            picker = p
            handler.postDelayed({ endPicker() }, 90_000L)
        } catch (e: Exception) {
            picker = null
        }
    }

    private fun endPicker() {
        picker?.let {
            try {
                wm.removeView(it)
            } catch (e: Exception) {
                // already gone
            }
        }
        picker = null
    }
}
