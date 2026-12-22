package com.mochipets.app

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.os.BatteryManager
import android.view.View
import java.util.Calendar

/**
 * The status bar buddy: a pet that visits spots along the status bar and peeks, sits and hangs
 * near the icons. Drawn in a normal overlay window, so it sits behind the system icons. The
 * movement comes from [BuddyAnimator] and the drawing from [BuddyArt].
 */
class StatusBuddyView(context: Context) : View(context) {

    private val anim = BuddyAnimator()
    private var sketch: AndroidSketch? = null
    private var t = 0f
    private var clock = 0f
    private var battery = -1
    private var charging = false

    private var character = CharacterType.MOCHI
    private var costume = Costume.NONE
    private var spots = floatArrayOf(0.9f)
    private var mode = BuddyAnimator.MODE_AUTO
    private var iconTopPx = 0f

    var widthPx = 0
        private set
    var heightPx = 0
        private set

    /** [statusBarPx] is the real status bar height; [dyDp] lets the user nudge the pet up or down. */
    fun configure(
        type: CharacterType, costume: Costume, spots: FloatArray, mode: Int,
        statusBarPx: Int, dyDp: Int
    ) {
        val density = resources.displayMetrics.density
        character = type
        this.costume = costume
        this.spots = spots
        this.mode = mode
        widthPx = resources.displayMetrics.widthPixels
        val u = widthPx / 1080f
        iconTopPx = statusBarPx * 0.42f + dyDp * density
        heightPx = (iconTopPx + 98f * u).toInt()
        readBattery()
        applyMood()
    }

    private fun readBattery() {
        val i = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        battery = if (level >= 0 && scale > 0) level * 100 / scale else -1
        val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    }

    private fun applyMood() {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val mood = when {
            hour >= 22 || hour < 6 -> BuddyAnimator.Mood.NIGHT
            charging -> BuddyAnimator.Mood.CHARGING
            battery in 0..15 -> BuddyAnimator.Mood.TIRED
            battery >= 100 -> BuddyAnimator.Mood.FULL
            else -> BuddyAnimator.Mood.NORMAL
        }
        anim.configure(spots, mode, mood)
    }

    /** Advance by [dt] seconds. Called once per frame by the service. */
    fun tick(dt: Float) {
        t += dt
        clock += dt
        if (clock > 15f) {
            clock = 0f
            readBattery()
            applyMood()
        }
        anim.update(dt)
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(widthPx, heightPx)
    }

    override fun onDraw(canvas: Canvas) {
        val sk = sketch?.also { it.c = canvas } ?: AndroidSketch(canvas).also { sketch = it }
        val u = width / 1080f
        BuddyArt.draw(sk, anim.pose, t, character, costume, u, anim.x * width, iconTopPx)
    }
}
