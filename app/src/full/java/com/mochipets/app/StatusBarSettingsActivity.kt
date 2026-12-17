package com.mochipets.app

import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Color
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.Button
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView

/**
 * Settings for the optional status bar battery pet.
 * Shows the required in-app disclosure and asks for consent before sending the user to Accessibility settings.
 */
class StatusBarSettingsActivity : Activity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var statusText: TextView
    private lateinit var turnOnButton: Button
    private lateinit var preview: StatusBadgeView
    private val ink = Color.parseColor("#3A2A33")
    private var level = 100
    private var charging = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences(Prefs.NAME, MODE_PRIVATE)
        readBattery()

        val pad = dp(20)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
            setBackgroundColor(Color.parseColor("#FFF7FA"))
        }

        root.addView(TextView(this).apply {
            text = "Status bar battery pet"
            textSize = 26f
            setTextColor(ink)
        })
        root.addView(TextView(this).apply {
            text = "Shows your pet and battery level on top of your phone's status bar. " +
                "Android only lets an accessibility service draw there, so this optional feature needs one."
            textSize = 14f
            setTextColor(Color.parseColor("#7A6A73"))
            setPadding(0, dp(6), 0, dp(12))
        })

        statusText = TextView(this).apply {
            textSize = 16f
            setTextColor(ink)
        }
        root.addView(statusText)

        turnOnButton = Button(this).apply {
            setOnClickListener { onTurnOnClicked() }
        }
        root.addView(turnOnButton)

        // live preview on a dark strip, like the real status bar
        preview = StatusBadgeView(this)
        val strip = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#222222")) }
        strip.addView(
            preview,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.END or Gravity.CENTER_VERTICAL
                setMargins(dp(12), dp(10), dp(12), dp(10))
            }
        )
        root.addView(TextView(this).apply {
            text = "Preview"
            setTextColor(ink)
            setPadding(0, dp(14), 0, dp(4))
        })
        root.addView(strip)

        root.addView(CheckBox(this).apply {
            text = "Show the badge"
            setTextColor(ink)
            isChecked = prefs.getBoolean(StatusBarPrefs.KEY_ENABLED, true)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean(StatusBarPrefs.KEY_ENABLED, checked).apply()
            }
        })

        addTitle(root, "Style")
        root.addView(
            radioGroup(
                listOf("Pet and percent", "Pet only", "Percent only"),
                prefs.getInt(StatusBarPrefs.KEY_STYLE, StatusBarPrefs.STYLE_PET_PERCENT)
            ) { prefs.edit().putInt(StatusBarPrefs.KEY_STYLE, it).apply(); refreshPreview() }
        )

        addTitle(root, "Background (it covers your phone's own battery icon)")
        root.addView(
            radioGroup(
                listOf("Black", "White", "Dark gray", "None (do not cover)"),
                prefs.getInt(StatusBarPrefs.KEY_BG, StatusBarPrefs.BG_BLACK)
            ) { prefs.edit().putInt(StatusBarPrefs.KEY_BG, it).apply(); refreshPreview() }
        )

        addTitle(root, "Move and resize until it covers your battery icon")
        addSlider(root, "Width", StatusBarPrefs.KEY_WIDTH, StatusBarPrefs.MIN_WIDTH, StatusBarPrefs.MAX_WIDTH, StatusBarPrefs.DEFAULT_WIDTH)
        addSlider(root, "Height", StatusBarPrefs.KEY_HEIGHT, StatusBarPrefs.MIN_HEIGHT, StatusBarPrefs.MAX_HEIGHT, StatusBarPrefs.DEFAULT_HEIGHT)
        addSlider(root, "Distance from the right edge", StatusBarPrefs.KEY_END, StatusBarPrefs.MIN_END, StatusBarPrefs.MAX_END, StatusBarPrefs.DEFAULT_END)
        addSlider(root, "Distance from the top", StatusBarPrefs.KEY_TOP, StatusBarPrefs.MIN_TOP, StatusBarPrefs.MAX_TOP, StatusBarPrefs.DEFAULT_TOP)

        root.addView(CheckBox(this).apply {
            text = "Hide in full-screen apps (experimental)"
            setTextColor(ink)
            isChecked = prefs.getBoolean(StatusBarPrefs.KEY_HIDE_FULLSCREEN, false)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean(StatusBarPrefs.KEY_HIDE_FULLSCREEN, checked).apply()
            }
        })

        root.addView(TextView(this).apply {
            text = "Tip: the badge is drawn above the status bar, so the position differs between phones. " +
                "If your phone's battery icon is on the left or in the middle, use the sliders. " +
                "To turn the feature off, switch it off in Android Settings, Accessibility."
            textSize = 13f
            setTextColor(Color.parseColor("#7A6A73"))
            setPadding(0, dp(16), 0, 0)
        })

        val scroll = ScrollView(this).apply {
            clipToPadding = false
            addView(root)
        }
        scroll.setOnApplyWindowInsetsListener { _, insets ->
            val bars = systemBarInsets(insets)
            root.setPadding(pad, bars.first + dp(16), pad, bars.second + pad)
            insets
        }
        setContentView(scroll)
        refreshPreview()
    }

    override fun onResume() {
        super.onResume()
        readBattery()
        refreshStatus()
        refreshPreview()
    }

    @Suppress("DEPRECATION")
    private fun systemBarInsets(insets: WindowInsets): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= 30) {
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            Pair(bars.top, bars.bottom)
        } else {
            Pair(insets.systemWindowInsetTop, insets.systemWindowInsetBottom)
        }
    }

    // ---------- Accessibility: disclosure, consent, status ----------

    private fun isServiceEnabled(): Boolean {
        if (StatusBarAccessibilityService.isRunning) return true
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        val me = ComponentName(this, StatusBarAccessibilityService::class.java)
        val full = me.flattenToString()
        val short = me.flattenToShortString()
        return enabled.split(':').any { it.equals(full, ignoreCase = true) || it.equals(short, ignoreCase = true) }
    }

    private fun refreshStatus() {
        val on = isServiceEnabled()
        statusText.text = if (on) {
            "Status: ON. The badge is drawn on your status bar."
        } else {
            "Status: OFF. Turn it on to see the badge."
        }
        turnOnButton.text = if (on) "Open Accessibility settings" else "Turn on"
    }

    private fun onTurnOnClicked() {
        if (StatusBarPrefs.hasConsent(prefs)) {
            openAccessibilitySettings()
        } else {
            showDisclosure()
        }
    }

    /** The in-app disclosure that Google Play requires before sending a user to Accessibility settings. */
    private fun showDisclosure() {
        AlertDialog.Builder(this)
            .setTitle("Allow the Accessibility Service?")
            .setMessage(
                "Mochi Pets will use Android's Accessibility Service for one thing only: to draw your pet and " +
                    "battery level on top of the status bar. Android only lets accessibility services draw there.\n\n" +
                    "What it does NOT do: it does not read your screen, other apps, messages, passwords or anything " +
                    "you type. It does not see which apps you open, and it does not collect, store or share any data.\n\n" +
                    "You can turn it off at any time in Android Settings, Accessibility. " +
                    "The rest of Mochi Pets works without it."
            )
            .setPositiveButton("I agree") { _, _ ->
                prefs.edit().putBoolean(StatusBarPrefs.KEY_CONSENT, true).apply()
                openAccessibilitySettings()
            }
            .setNegativeButton("No thanks", null)
            .show()
    }

    private fun openAccessibilitySettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    // ---------- preview and controls ----------

    private fun readBattery() {
        val i = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return
        val l = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (l >= 0 && scale > 0) level = l * 100 / scale
        charging = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1) == BatteryManager.BATTERY_STATUS_CHARGING
    }

    private fun refreshPreview() {
        preview.apply(StatusBarPrefs.load(prefs), Unlocks.selected(prefs), level, charging)
        val cfg = StatusBarPrefs.load(prefs)
        val d = resources.displayMetrics.density
        preview.layoutParams = preview.layoutParams.also {
            it.width = (cfg.widthDp * d).toInt()
            it.height = (cfg.heightDp * d).toInt()
        }
    }

    private fun addTitle(root: LinearLayout, text: String) {
        root.addView(TextView(this).apply {
            this.text = text
            textSize = 16f
            setTextColor(ink)
            setPadding(0, dp(18), 0, dp(4))
        })
    }

    private fun radioGroup(labels: List<String>, current: Int, onPick: (Int) -> Unit): RadioGroup {
        val group = RadioGroup(this)
        val ids = ArrayList<Int>()
        for (label in labels) {
            val rb = RadioButton(this).apply {
                id = View.generateViewId()
                text = label
                setTextColor(ink)
            }
            ids.add(rb.id)
            group.addView(rb)
        }
        group.check(ids[current.coerceIn(0, ids.size - 1)])
        group.setOnCheckedChangeListener { _, checkedId ->
            val index = ids.indexOf(checkedId)
            if (index >= 0) onPick(index)
        }
        return group
    }

    private fun addSlider(root: LinearLayout, title: String, key: String, lo: Int, hi: Int, def: Int) {
        val value = prefs.getInt(key, def).coerceIn(lo, hi)
        val label = TextView(this).apply {
            text = title + ": " + value + " dp"
            setTextColor(ink)
            setPadding(0, dp(10), 0, 0)
        }
        val bar = SeekBar(this).apply {
            max = hi - lo
            progress = value - lo
        }
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val v = lo + progress
                label.text = title + ": " + v + " dp"
                if (fromUser) {
                    prefs.edit().putInt(key, v).apply()
                    refreshPreview()
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}

            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
        root.addView(label)
        root.addView(bar)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
