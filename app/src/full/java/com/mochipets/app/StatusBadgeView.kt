package com.mochipets.app

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/** The battery drawn on top of the status bar: the pet's face (or the user's own picture) and the percentage. */
class StatusBadgeView(context: Context) : LinearLayout(context) {

    private val face = StatusIconView(context)
    private val label = TextView(context)

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER
        label.includeFontPadding = false
        label.typeface = Typeface.DEFAULT_BOLD
        label.setSingleLine(true)
        addView(face)
        addView(label)
    }

    fun apply(cfg: StatusBarPrefs.Config, character: CharacterType, level: Int, charging: Boolean, custom: android.graphics.Bitmap?) {
        val d = resources.displayMetrics.density
        val heightPx = (cfg.heightDp * d).toInt()
        val pad = (2 * d).toInt()

        background = if (cfg.bg == StatusBarPrefs.BG_NONE) {
            null
        } else {
            GradientDrawable().apply {
                setColor(StatusBarPrefs.backgroundColor(cfg.bg))
                cornerRadius = 3 * d
            }
        }
        setPadding(pad, 0, pad, 0)

        val faceSize = (heightPx - 2 * pad).coerceAtLeast(1)
        face.layoutParams = LayoutParams(faceSize, faceSize)
        face.visibility = if (cfg.style == StatusBarPrefs.STYLE_PERCENT_ONLY) View.GONE else View.VISIBLE
        label.visibility = if (cfg.style == StatusBarPrefs.STYLE_PET_ONLY) View.GONE else View.VISIBLE
        val labelParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
        labelParams.leftMargin = if (face.visibility == View.VISIBLE) (2 * d).toInt() else 0
        label.layoutParams = labelParams
        label.setTextSize(TypedValue.COMPLEX_UNIT_PX, heightPx * 0.5f)
        label.setTextColor(StatusBarPrefs.textColor(cfg.bg, level))
        label.text = level.toString() + "%"

        face.kind = IconArt.Kind.BATTERY
        face.character = character
        face.level = level
        face.charging = charging
        face.custom = custom
        face.fillLevel = cfg.fillLevel
        face.invalidate()
    }

    fun tick(animTime: Float) {
        face.animTime = animTime
        face.invalidate()
    }
}
