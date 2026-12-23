package com.mochipets.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import kotlin.math.min

/**
 * One status bar icon (battery, wifi or signal). It shows either the user's own picture, or the
 * built-in pet-style art from [IconArt]. A custom battery picture can "fill" with the charge.
 * Wifi and signal are decorative: Android gives apps no signal strength without extra permissions.
 */
class StatusIconView(context: Context) : View(context) {

    var kind = IconArt.Kind.BATTERY
    var character = CharacterType.MOCHI
    var level = 100
    var charging = false
    var custom: Bitmap? = null
    var fillLevel = true
    var animTime = 0f

    private var sketch: AndroidSketch? = null
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
        alpha = 90
    }
    private val dst = RectF()

    override fun onDraw(canvas: Canvas) {
        val pad = 1.5f * resources.displayMetrics.density
        val aw = width - 2 * pad
        val ah = height - 2 * pad
        if (aw <= 0f || ah <= 0f) return
        val bmp = custom
        if (bmp != null) drawCustom(canvas, bmp, pad, aw, ah) else drawBuiltIn(canvas, pad, aw, ah)
    }

    private fun drawCustom(canvas: Canvas, bmp: Bitmap, pad: Float, aw: Float, ah: Float) {
        val k = min(aw / bmp.width, ah / bmp.height)
        val w = bmp.width * k
        val h = bmp.height * k
        val l = pad + (aw - w) / 2f
        val t = pad + (ah - h) / 2f
        dst.set(l, t, l + w, t + h)
        val fills = kind == IconArt.Kind.BATTERY && fillLevel && level < 100 && !charging
        if (!fills) {
            canvas.drawBitmap(bmp, null, dst, bitmapPaint)
            return
        }
        canvas.drawBitmap(bmp, null, dst, dimPaint)
        val top = dst.bottom - dst.height() * level.coerceIn(0, 100) / 100f
        canvas.save()
        canvas.clipRect(dst.left, top, dst.right, dst.bottom)
        canvas.drawBitmap(bmp, null, dst, bitmapPaint)
        canvas.restore()
    }

    private fun drawBuiltIn(canvas: Canvas, pad: Float, aw: Float, ah: Float) {
        val sk = sketch?.also { it.c = canvas } ?: AndroidSketch(canvas).also { sketch = it }
        val b = IconArt.bounds(kind)
        val bw = b[2] - b[0]
        val bh = b[3] - b[1]
        val k = min(aw / bw, ah / bh)
        sk.save()
        sk.translate(pad + (aw - bw * k) / 2f - b[0] * k, pad + (ah - bh * k) / 2f - b[1] * k)
        sk.scale(k)
        when (kind) {
            IconArt.Kind.BATTERY -> IconArt.battery(sk, character, level, charging, animTime)
            IconArt.Kind.WIFI -> IconArt.wifi(sk, character, 3)
            IconArt.Kind.SIGNAL -> IconArt.signal(sk, character, 4)
        }
        sk.restore()
    }
}
