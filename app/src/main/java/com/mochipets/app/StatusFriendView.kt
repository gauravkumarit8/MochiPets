package com.mochipets.app

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.BatteryManager
import android.view.View
import kotlin.math.sin

/**
 * A pet that hangs just below the phone's status bar, next to the battery and wifi icons.
 * It is drawn in a normal overlay window (no accessibility service), so it never covers the
 * status bar icons themselves.
 *
 * Styles: [STYLE_HANG] (the pet dangles from a thread) and [STYLE_SWING] (the pet sits on a
 * swing next to a battery sign that shows the real battery level).
 */
class StatusFriendView(context: Context) : View(context) {

    companion object {
        const val STYLE_HANG = 0
        const val STYLE_SWING = 1

        /** Battery colour: red at 15% or less, amber up to 30%, green above. */
        fun batteryColor(percent: Int): Int = when {
            percent < 0 -> Color.parseColor("#9E9E9E")
            percent <= 15 -> Color.parseColor("#E53935")
            percent <= 30 -> Color.parseColor("#FFB300")
            else -> Color.parseColor("#43A047")
        }
    }

    private val density = resources.displayMetrics.density
    private val petPx = (44 * density).toInt()
    private val pet = PetView(context).apply { showShadow = false }

    var style: Int = STYLE_HANG
        private set
    var widthPx: Int = petPx
        private set
    var heightPx: Int = petPx
        private set

    private var t = 0f
    private var batteryReadAt = -100f
    private var battery = -1
    private var charging = false

    private val thread = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 1.6f * density
        color = Color.parseColor("#8D7480")
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
        color = Color.parseColor("#3A2A33")
    }
    private val rect = RectF()

    fun configure(type: CharacterType, style: Int) {
        this.style = style
        pet.character = type
        if (style == STYLE_SWING) {
            pet.surface = 0
            pet.state = PetState.SIT
            widthPx = (petPx * 1.8f).toInt()
            heightPx = (petPx * 0.92f + 8 * density).toInt()
        } else {
            pet.surface = 3
            pet.state = PetState.HANG
            widthPx = (petPx * 1.15f).toInt()
            heightPx = (12 * density).toInt() + petPx
        }
        pet.layout(0, 0, petPx, petPx)
    }

    /** Advance the animation by [dt] seconds. Call once per frame. */
    fun tick(dt: Float) {
        t += dt
        pet.animTime = t
        if (t - batteryReadAt > 15f) {
            batteryReadAt = t
            readBattery()
        }
        invalidate()
    }

    private fun readBattery() {
        val i = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        battery = if (level >= 0 && scale > 0) level * 100 / scale else -1
        val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(widthPx, heightPx)
    }

    override fun onDraw(canvas: Canvas) {
        if (style == STYLE_SWING) drawSwing(canvas) else drawHang(canvas)
    }

    private fun drawPet(canvas: Canvas) {
        pet.draw(canvas)
    }

    private fun drawHang(canvas: Canvas) {
        val p = petPx.toFloat()
        val cx = width / 2f
        val threadLen = 12 * density
        canvas.save()
        canvas.rotate(6f * sin(t * 1.5f), cx, 0f)
        canvas.drawLine(cx, 0f, cx, threadLen + p * 0.12f, thread)
        canvas.translate(cx - p / 2f, threadLen)
        drawPet(canvas)
        canvas.restore()
    }

    private fun drawSwing(canvas: Canvas) {
        val p = petPx.toFloat()
        val boardY = p * 0.92f
        val boardH = 5 * density
        val petCx = p * 0.55f
        canvas.save()
        canvas.rotate(3.5f * sin(t * 1.3f), width / 2f, 0f)

        // ropes
        canvas.drawLine(p * 0.12f, 0f, p * 0.12f, boardY, thread)
        canvas.drawLine(p * 1.66f, 0f, p * 1.66f, boardY, thread)

        // board
        rect.set(p * 0.02f, boardY, p * 1.74f, boardY + boardH)
        fill.color = Color.parseColor("#D9A66B")
        canvas.drawRoundRect(rect, boardH / 2f, boardH / 2f, fill)
        stroke.color = Color.parseColor("#8A5A2B")
        stroke.strokeWidth = 1.2f * density
        canvas.drawRoundRect(rect, boardH / 2f, boardH / 2f, stroke)

        // pet sitting on the board
        canvas.save()
        canvas.translate(petCx - p / 2f, boardY - p * 0.9f)
        drawPet(canvas)
        canvas.restore()

        // battery sign on a pole
        val bw = p * 0.70f
        val bh = p * 0.34f
        val bl = p * 1.05f
        val bt = p * 0.12f
        stroke.color = Color.parseColor("#8D7480")
        stroke.strokeWidth = 1.6f * density
        canvas.drawLine(bl + bw / 2f, bt + bh, bl + bw / 2f, boardY, stroke)
        drawBattery(canvas, bl, bt, bw, bh)
        canvas.restore()
    }

    private fun drawBattery(canvas: Canvas, l: Float, t0: Float, w: Float, h: Float) {
        val line = 1.6f * density
        // body
        rect.set(l, t0, l + w, t0 + h)
        fill.color = Color.WHITE
        canvas.drawRoundRect(rect, h * 0.25f, h * 0.25f, fill)
        // level
        val pct = if (battery < 0) 100 else battery.coerceIn(0, 100)
        val inset = line * 1.1f
        rect.set(l + inset, t0 + inset, l + inset + (w - 2 * inset) * pct / 100f, t0 + h - inset)
        fill.color = batteryColor(battery)
        fill.alpha = 200
        canvas.drawRoundRect(rect, h * 0.18f, h * 0.18f, fill)
        fill.alpha = 255
        // outline and terminal
        rect.set(l, t0, l + w, t0 + h)
        stroke.color = Color.parseColor("#3A2A33")
        stroke.strokeWidth = line
        canvas.drawRoundRect(rect, h * 0.25f, h * 0.25f, stroke)
        rect.set(l + w, t0 + h * 0.3f, l + w + line * 1.6f, t0 + h * 0.7f)
        fill.color = Color.parseColor("#3A2A33")
        canvas.drawRoundRect(rect, line, line, fill)
        // text
        label.textSize = h * 0.62f
        val text = if (battery < 0) "--" else if (charging) "$battery+" else "$battery"
        canvas.drawText(text, l + w / 2f, t0 + h / 2f + label.textSize * 0.35f, label)
    }
}
