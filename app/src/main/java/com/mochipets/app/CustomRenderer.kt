package com.mochipets.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws a custom pet: the user's picture, animated with simple movements (breathing, hopping while
 * it walks, a nap tilt, a bounce when it reacts). The picture is drawn standing on the floor and
 * facing right, as PetView expects.
 */
class CustomRenderer(private val context: Context) : PetRenderer {

    var type: CharacterType = CharacterType.CUSTOM_1

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(45, 0, 0, 0) }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val rect = RectF()
    private val prefs by lazy { context.getSharedPreferences(Prefs.NAME, Context.MODE_PRIVATE) }

    override fun draw(c: Canvas, w: Float, h: Float, state: PetState, t: Float) {
        val floorY = h * 0.9f
        rect.set(w * 0.2f, floorY - h * 0.03f, w * 0.8f, floorY + h * 0.03f)
        c.drawOval(rect, shadow)

        val bmp = CustomPets.load(context, type)
        if (bmp == null) {
            paint.color = Color.argb(160, 200, 200, 220)
            c.drawCircle(w / 2f, floorY - h * 0.25f, h * 0.22f, paint)
            return
        }
        val k = min(w * 0.86f / bmp.width, h * 0.8f / bmp.height)
        val bw = bmp.width * k
        val bh = bmp.height * k

        var lift = 0f
        var rot = 0f
        var sx = 1f
        var sy = 1f
        when (state) {
            PetState.WALK -> {
                val a = abs(sin(t * 9f))
                lift = -a * h * 0.05f
                rot = sin(t * 9f) * 3f
                sy = 1f + 0.04f * (1f - a)
                sx = 1f - 0.03f * (1f - a)
            }
            PetState.SLEEP -> {
                rot = 8f
                sy = 1f + 0.02f * sin(t * 1.5f)
            }
            PetState.REACT -> {
                lift = -abs(sin(t * 10f)) * h * 0.08f
                sx = 1.06f
                sy = 1.06f
            }
            PetState.DRAGGED, PetState.FALL, PetState.HANG -> rot = sin(t * 8f) * 6f
            PetState.CLIMB -> rot = sin(t * 7f) * 3f
            else -> {
                sy = 1f + 0.03f * sin(t * 2.2f)
                sx = 1f - 0.015f * sin(t * 2.2f)
            }
        }
        val flip = if (CustomPets.facesLeft(prefs, type)) -1f else 1f
        c.save()
        c.translate(w / 2f, floorY + lift)
        c.rotate(rot)
        c.scale(sx * flip, sy)
        rect.set(-bw / 2f, -bh, bw / 2f, 0f)
        paint.alpha = if (state == PetState.SLEEP) 215 else 255
        c.drawBitmap(bmp, null, rect, paint)
        paint.alpha = 255
        c.restore()
    }

    override fun drawEffects(c: Canvas, w: Float, h: Float, state: PetState, t: Float, facingRight: Boolean) {
        if (state == PetState.SLEEP) {
            for (i in 0 until 3) {
                val q = (t * 0.4f + i / 3f) % 1f
                text.color = Color.argb(((1f - q) * 220).toInt(), 120, 110, 190)
                text.textSize = h * (0.07f + 0.02f * i)
                c.drawText("z", w * (0.66f + 0.07f * i), h * 0.30f - q * h * 0.14f, text)
            }
        }
        if (state == PetState.REACT) {
            for (i in 0 until 3) {
                val q = (t * 0.9f + i / 3f) % 1f
                text.color = Color.argb(((1f - q) * 230).toInt(), 255, 92, 138)
                text.textSize = h * 0.08f
                c.drawText("\u2665", w * (0.30f + 0.2f * i), h * 0.28f - q * h * 0.12f, text)
            }
        }
    }
}
