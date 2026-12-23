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
import android.widget.Toast

/**
 * Settings for the optional status bar battery pet.
 * Shows the required in-app disclosure and asks for consent before sending the user to Accessibility settings.
 */
class StatusBarSettingsActivity : Activity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var statusText: TextView
    private lateinit var turnOnButton: Button
    private lateinit var preview: StatusBadgeView
    private lateinit var wifiPreview: StatusIconView
    private lateinit var signalPreview: StatusIconView
    private val thumbs = HashMap<IconSlot, android.widget.ImageView>()
    private val removeButtons = HashMap<IconSlot, Button>()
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
            text = "Status bar icons"
            textSize = 26f
            setTextColor(ink)
        })
        root.addView(TextView(this).apply {
            text = "Replaces your phone's battery, wifi and signal icons with pet icons, or with pictures you choose. " +
                "Android only lets an accessibility service draw on top of the status bar, so this optional feature needs one."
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
        wifiPreview = StatusIconView(this).apply { kind = IconArt.Kind.WIFI }
        signalPreview = StatusIconView(this).apply { kind = IconArt.Kind.SIGNAL }
        val strip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#222222"))
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        strip.addView(signalPreview, LinearLayout.LayoutParams(dp(30), dp(24)).apply { rightMargin = dp(6) })
        strip.addView(wifiPreview, LinearLayout.LayoutParams(dp(32), dp(24)).apply { rightMargin = dp(8) })
        strip.addView(preview, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(TextView(this).apply {
            text = "Preview"
            setTextColor(ink)
            setPadding(0, dp(14), 0, dp(4))
        })
        root.addView(strip)

        root.addView(CheckBox(this).apply {
            text = "Replace the battery icon"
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
        root.addView(Button(this).apply {
            text = "Tap to place the battery icon"
            setOnClickListener { place("battery") }
        })
        addSlider(root, "Width", StatusBarPrefs.KEY_WIDTH, StatusBarPrefs.MIN_WIDTH, StatusBarPrefs.MAX_WIDTH, StatusBarPrefs.DEFAULT_WIDTH)
        addSlider(root, "Height", StatusBarPrefs.KEY_HEIGHT, StatusBarPrefs.MIN_HEIGHT, StatusBarPrefs.MAX_HEIGHT, StatusBarPrefs.DEFAULT_HEIGHT)
        addSlider(root, "Distance from the right edge", StatusBarPrefs.KEY_END, StatusBarPrefs.MIN_END, StatusBarPrefs.MAX_END, StatusBarPrefs.DEFAULT_END)
        addSlider(root, "Distance from the top", StatusBarPrefs.KEY_TOP, StatusBarPrefs.MIN_TOP, StatusBarPrefs.MAX_TOP, StatusBarPrefs.DEFAULT_TOP)

        addIconSections(root)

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
        val cfg = StatusBarPrefs.load(prefs)
        val character = Unlocks.selected(prefs)
        val slot = IconFiles.batterySlot(level, charging) { IconStore.has(this, it) }
        preview.apply(cfg, character, level, charging, IconStore.load(this, slot, cfg.iconRev))
        for ((v, s) in listOf(wifiPreview to IconSlot.WIFI, signalPreview to IconSlot.SIGNAL)) {
            v.character = character
            v.custom = IconStore.load(this, s, cfg.iconRev)
            v.invalidate()
        }
        val d = resources.displayMetrics.density
        preview.layoutParams = preview.layoutParams.also {
            it.width = (cfg.widthDp * d).toInt()
            it.height = (cfg.heightDp * d).toInt()
        }
    }

    private fun addIconSections(root: LinearLayout) {
        addTitle(root, "Wifi and signal icons")
        root.addView(TextView(this).apply {
            text = "These two are decorative: Android does not give apps the signal strength without extra permissions, " +
                "so they always look full."
            textSize = 13f
            setTextColor(Color.parseColor("#7A6A73"))
        })
        for ((name, on, end) in listOf(
            Triple("wifi", StatusBarPrefs.KEY_WIFI_ON, StatusBarPrefs.KEY_WIFI_END),
            Triple("signal", StatusBarPrefs.KEY_SIGNAL_ON, StatusBarPrefs.KEY_SIGNAL_END)
        )) {
            root.addView(CheckBox(this).apply {
                text = "Replace the $name icon"
                setTextColor(ink)
                isChecked = prefs.getBoolean(on, false)
                setOnCheckedChangeListener { _, checked ->
                    prefs.edit().putBoolean(on, checked).apply()
                }
            })
            root.addView(Button(this).apply {
                text = "Tap to place the $name icon"
                setOnClickListener { place(name) }
            })
            addSlider(
                root, "Distance from the right edge ($name)", end, 0, StatusBarPrefs.MAX_SLOT_END,
                if (name == "wifi") StatusBarPrefs.DEFAULT_WIFI_END else StatusBarPrefs.DEFAULT_SIGNAL_END
            )
        }

        addTitle(root, "Your own icon pictures")
        root.addView(TextView(this).apply {
            text = "Choose PNG, JPG or WebP pictures, ideally with a transparent background. They are copied into the app " +
                "and stay on your phone. If you do not choose one, the built-in pet icon is used."
            textSize = 13f
            setTextColor(Color.parseColor("#7A6A73"))
        })
        for (slot in IconSlot.values()) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(8), 0, 0)
            }
            val thumb = android.widget.ImageView(this).apply {
                setBackgroundColor(Color.parseColor("#222222"))
                setPadding(dp(4), dp(4), dp(4), dp(4))
            }
            thumbs[slot] = thumb
            row.addView(thumb, LinearLayout.LayoutParams(dp(44), dp(44)))
            row.addView(TextView(this).apply {
                text = slot.title
                setTextColor(ink)
                textSize = 14f
                setPadding(dp(10), 0, dp(6), 0)
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(Button(this).apply {
                text = "Choose"
                setOnClickListener {
                    val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("image/*")
                    startActivityForResult(i, REQ_PICK + slot.ordinal)
                }
            })
            val remove = Button(this).apply {
                text = "Remove"
                setOnClickListener {
                    IconStore.clear(this@StatusBarSettingsActivity, slot)
                    bumpIconRev()
                    refreshThumbs()
                    refreshPreview()
                }
            }
            removeButtons[slot] = remove
            row.addView(remove)
            root.addView(row)
        }
        root.addView(CheckBox(this).apply {
            text = "Fill my battery picture with the charge level"
            setTextColor(ink)
            isChecked = prefs.getBoolean(StatusBarPrefs.KEY_FILL, true)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean(StatusBarPrefs.KEY_FILL, checked).apply()
                refreshPreview()
            }
        })
        refreshThumbs()
    }

    private fun refreshThumbs() {
        val rev = prefs.getInt(StatusBarPrefs.KEY_ICON_REV, 0)
        for (slot in IconSlot.values()) {
            val bmp = IconStore.load(this, slot, rev)
            thumbs[slot]?.setImageBitmap(bmp)
            removeButtons[slot]?.visibility = if (bmp != null) View.VISIBLE else View.GONE
        }
    }

    private fun bumpIconRev() {
        prefs.edit().putInt(StatusBarPrefs.KEY_ICON_REV, prefs.getInt(StatusBarPrefs.KEY_ICON_REV, 0) + 1).apply()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val index = requestCode - REQ_PICK
        val uri = data?.data
        if (resultCode != RESULT_OK || uri == null || index !in IconSlot.values().indices) return
        val error = IconStore.import(this, uri, IconSlot.values()[index])
        if (error != null) {
            Toast.makeText(this, error, Toast.LENGTH_LONG).show()
        } else {
            bumpIconRev()
            refreshThumbs()
            refreshPreview()
        }
    }

    private fun place(name: String) {
        val svc = StatusBarAccessibilityService.instance
        if (svc == null) {
            Toast.makeText(this, "Turn the status bar service on first (button at the top).", Toast.LENGTH_LONG).show()
            return
        }
        svc.pickPosition(name)
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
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

    companion object {
        private const val REQ_PICK = 100
    }
}
